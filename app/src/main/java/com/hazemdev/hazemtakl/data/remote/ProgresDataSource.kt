package com.hazemdev.hazemtakl.data.remote

import com.hazemdev.hazemtakl.core.constants.ApiConstants
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.network.NetworkClientFactory
import com.hazemdev.hazemtakl.core.network.RetryExecutor
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.BookingLocationsFetchResult
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.OnouSessionResult
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.data.model.StudentProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MealBookingAttemptResult(
    val accepted: Boolean,
    val message: String
)

interface ProgresDataSource {
    suspend fun login(
        matricule: String,
        password: String,
        wilayaCode: String? = null,
        residenceId: Int = 0
    ): AuthSession

    suspend fun exchangeOnouSession(
        progresToken: String,
        uuid: String,
        wilayaCode: String,
        residenceId: Int = 0
    ): OnouSessionResult

    suspend fun fetchStudentProfile(
        progresToken: String,
        uuid: String,
        matricule: String
    ): StudentProfile

    suspend fun fetchExistingReservations(
        onouToken: String
    ): List<MealReservation>

    suspend fun submitMealReservation(
        onouToken: String,
        uuid: String,
        dateReserve: String,
        mealType: MealType,
        wilayaCode: String,
        depotId: Int,
        residenceId: Int = 0
    ): MealBookingAttemptResult

    /**
     * Queries verified PROGRES/ONOU session and reservation history endpoints for eligible locations.
     * Note: PROGRES/ONOU do not expose a documented public depot/residence directory endpoint.
     */
    suspend fun fetchAvailableBookingLocations(
        progresToken: String,
        onouToken: String?,
        uuid: String,
        wilayaCode: String?,
        residenceId: Int = 0
    ): BookingLocationsFetchResult
}

class ProgresApiDataSource(
    private val client: OkHttpClient = NetworkClientFactory.createOkHttpClient()
) : ProgresDataSource {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun computeOnouSignature(ts: String, nonce: String, bodyStr: String): String {
        val payload = "$ts|$nonce|$bodyStr"
        val mac = Mac.getInstance("HmacSHA256")
        val secretKey = SecretKeySpec(
            ApiConstants.ONOU_SIGNING_KEY.toByteArray(Charsets.UTF_8),
            "HmacSHA256"
        )
        mac.init(secretKey)
        val rawBytes = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return rawBytes.joinToString("") { "%02x".format(it) }
    }

    private fun Request.Builder.applyOnouHeaders(
        bearerToken: String? = null,
        rawToken: String? = null,
        bodyStr: String = ""
    ): Request.Builder {
        val ts = (System.currentTimeMillis() / 1000L).toString()
        val nonce = UUID.randomUUID().toString()
        val sig = computeOnouSignature(ts, nonce, bodyStr)

        header("X-Timestamp", ts)
        header("X-Nonce", nonce)
        header("X-Signature", sig)
        header("Accept", "application/json, text/plain, */*")
        header("User-Agent", ApiConstants.ONOU_USER_AGENT)

        if (!bearerToken.isNullOrBlank()) {
            header("authorization", "Bearer $bearerToken")
        } else if (!rawToken.isNullOrBlank()) {
            header("authorization", rawToken)
        }

        if (bodyStr.isNotEmpty()) {
            header("Content-Type", "application/json")
        }
        return this
    }

    private fun throwIfErrorStatus(statusCode: Int, retryAfter: String? = null) {
        when {
            statusCode == 401 -> throw AppException.AuthException()
            statusCode == 403 -> throw AppException.ForbiddenException()
            statusCode == 429 -> throw RetryExecutor.mapStatusCode(429, retryAfter)
            statusCode >= 500 -> throw AppException.ServerException(statusCode = statusCode)
        }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.boolVal(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private data class ParsedAccommodationMetadata(
        val status: AccommodationStatus,
        val residenceId: Int?,
        val residenceName: String?,
        val locations: List<BookingLocation>
    )

    private fun parseOptionalMetadata(
        obj: JsonObject?,
        wilayaCode: String?,
        sourceTag: String
    ): ParsedAccommodationMetadata {
        if (obj == null) {
            return ParsedAccommodationMetadata(
                status = AccommodationStatus.UNSPECIFIED,
                residenceId = null,
                residenceName = null,
                locations = emptyList()
            )
        }

        val explicitBool = obj.boolVal("hebergement")
            ?: obj.boolVal("isHeberge")
            ?: obj.boolVal("hasResidence")
            ?: obj.boolVal("heberge")

        val resId = (obj.intVal("id_residence")
            ?: obj.intVal("residenceId")
            ?: obj.intVal("residence"))
            ?.takeIf { it > 0 }

        val resName = (obj.str("residence_ar")
            ?: obj.str("residenceAr")
            ?: obj.str("residenceName")
            ?: obj.str("nomResidence"))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val status = when {
            explicitBool == true || resId != null || resName != null -> AccommodationStatus.RESIDENT
            explicitBool == false -> AccommodationStatus.NON_RESIDENT
            else -> AccommodationStatus.UNSPECIFIED
        }

        val locations = mutableListOf<BookingLocation>()
        val fallbackWilaya = wilayaCode.orEmpty()

        val singleDepotId = obj.intVal("idDepot") ?: obj.intVal("depot_id") ?: obj.intVal("id_depot")
        val singleDepotName = (obj.str("depot_ar") ?: obj.str("depotName") ?: obj.str("ll_depot_ar"))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (singleDepotId != null && singleDepotId > 0 && fallbackWilaya.isNotBlank()) {
            val singleApproved = obj.boolVal("isApproved")
                ?: obj.boolVal("is_approved")
                ?: obj.boolVal("approved")
                ?: (resId != null)
            locations.add(
                BookingLocation(
                    depotId = singleDepotId,
                    name = singleDepotName ?: "#$singleDepotId",
                    wilayaCode = fallbackWilaya,
                    isResidence = resId != null,
                    residenceId = resId,
                    isApproved = singleApproved,
                    source = sourceTag
                )
            )
        }

        val arrayCandidate = (obj["depots"] as? JsonArray)
            ?: (obj["restaurants"] as? JsonArray)
            ?: (obj["locations"] as? JsonArray)
            ?: (obj["data"] as? JsonArray)

        arrayCandidate?.forEach { element ->
            val item = element as? JsonObject ?: return@forEach
            val dId = item.intVal("idDepot")
                ?: item.intVal("depot_id")
                ?: item.intVal("id_depot")
                ?: item.intVal("id")
                ?: return@forEach
            if (dId <= 0) return@forEach

            val dWilaya = (item.str("wilaya") ?: item.str("wilaya_code") ?: fallbackWilaya).trim()
            if (dWilaya.isBlank()) return@forEach

            val dResId = (item.intVal("id_residence") ?: item.intVal("residence") ?: resId)
                ?.takeIf { it > 0 }
            val dExplicitIsResidence = item.boolVal("isResidence") ?: item.boolVal("is_residence")
            val dIsResidence = dExplicitIsResidence ?: (dResId != null)
            val dIsApproved = item.boolVal("isApproved")
                ?: item.boolVal("is_approved")
                ?: item.boolVal("approved")
                ?: item.boolVal("isDefault")
                ?: (dIsResidence && dResId != null && resId != null && dResId == resId)

            val dName = (item.str("ll_depot_ar")
                ?: item.str("depot_ar")
                ?: item.str("name")
                ?: item.str("nom"))
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "#$dId"

            locations.add(
                BookingLocation(
                    depotId = dId,
                    name = dName,
                    wilayaCode = dWilaya,
                    isResidence = dIsResidence,
                    residenceId = if (dIsResidence) dResId else null,
                    isApproved = dIsApproved,
                    source = sourceTag
                )
            )
        }

        return ParsedAccommodationMetadata(
            status = status,
            residenceId = resId,
            residenceName = resName,
            locations = locations.distinctBy { it.depotId to it.wilayaCode }
        )
    }

    override suspend fun login(
        matricule: String,
        password: String,
        wilayaCode: String?,
        residenceId: Int
    ): AuthSession = RetryExecutor.executeWithRetry {
        withContext(Dispatchers.IO) {
            val bodyStr = buildJsonObject {
                put("username", matricule.trim())
                put("password", password)
            }.toString()

            val request = Request.Builder()
                .url("${ApiConstants.PROGRES_BASE_URL}${ApiConstants.AUTH_ENDPOINT}")
                .post(bodyStr.toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
                .header("User-Agent", ApiConstants.PROGRES_USER_AGENT)
                .header("Accept", "application/json, text/plain, */*")
                .build()

            client.newCall(request).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status != 200 && status != 201) {
                    throw AppException.NetworkException(statusCode = status)
                }

                val raw = resp.body?.string().orEmpty()
                val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    ?: throw AppException.AuthException()

                val progresToken = obj.str("token").orEmpty()
                val uuid = obj.str("uuid").orEmpty()
                if (progresToken.isBlank() || uuid.isBlank()) {
                    throw AppException.AuthException(
                        messageAr = "لم يتم العثور على رمز الجلسة في استجابة الخادم.",
                        messageEn = "Missing token or uuid in authentication response."
                    )
                }

                val serverWilaya = obj.str("wilaya")?.trim()?.takeIf { it.isNotEmpty() }
                val effectiveWilaya = serverWilaya ?: wilayaCode?.trim()?.takeIf { it.isNotEmpty() }
                val authMeta = parseOptionalMetadata(obj, effectiveWilaya, sourceTag = "progres_auth")

                val effectiveResidence = authMeta.residenceId ?: residenceId
                val onouResult = if (!effectiveWilaya.isNullOrBlank()) {
                    exchangeOnouSession(
                        progresToken = progresToken,
                        uuid = uuid,
                        wilayaCode = effectiveWilaya,
                        residenceId = effectiveResidence
                    )
                } else {
                    null
                }

                val finalStatus = when {
                    onouResult != null && onouResult.accommodationStatus != AccommodationStatus.UNSPECIFIED ->
                        onouResult.accommodationStatus
                    else -> authMeta.status
                }
                val finalResidenceId = onouResult?.residenceId ?: authMeta.residenceId
                val finalResidenceName = onouResult?.residenceName ?: authMeta.residenceName
                val allLocations = (authMeta.locations + onouResult?.discoveredLocations.orEmpty())
                    .distinctBy { it.depotId to it.wilayaCode }

                AuthSession(
                    matricule = matricule.trim(),
                    uuid = uuid,
                    progresToken = progresToken,
                    onouToken = onouResult?.token,
                    expirationIso = obj.str("expirationDate"),
                    establishmentId = obj.str("etablissementId"),
                    wilayaCode = effectiveWilaya,
                    accommodationStatus = finalStatus,
                    residenceId = finalResidenceId,
                    residenceName = finalResidenceName,
                    discoveredLocations = allLocations
                )
            }
        }
    }

    override suspend fun exchangeOnouSession(
        progresToken: String,
        uuid: String,
        wilayaCode: String,
        residenceId: Int
    ): OnouSessionResult = RetryExecutor.executeWithRetry {
        withContext(Dispatchers.IO) {
            val bodyStr = buildJsonObject {
                put("uuid", uuid)
                put("token", progresToken)
                put("wilaya", wilayaCode)
                put("residence", residenceId)
            }.toString()

            val request = Request.Builder()
                .url("${ApiConstants.ONOU_BASE_URL}${ApiConstants.ONOU_LOGIN_ENDPOINT}")
                .post(bodyStr.toRequestBody(jsonMediaType))
                .applyOnouHeaders(rawToken = progresToken, bodyStr = bodyStr)
                .build()

            client.newCall(request).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status != 200) {
                    throw AppException.NetworkException(statusCode = status)
                }

                val raw = resp.body?.string().orEmpty()
                val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                val token = obj?.str("token").orEmpty().ifBlank { progresToken }
                val onouMeta = parseOptionalMetadata(obj, wilayaCode, sourceTag = "onou_login")

                OnouSessionResult(
                    token = token,
                    accommodationStatus = onouMeta.status,
                    residenceId = onouMeta.residenceId,
                    residenceName = onouMeta.residenceName,
                    discoveredLocations = onouMeta.locations
                )
            }
        }
    }

    override suspend fun fetchStudentProfile(
        progresToken: String,
        uuid: String,
        matricule: String
    ): StudentProfile = RetryExecutor.executeWithRetry {
        withContext(Dispatchers.IO) {
            val individuPath = ApiConstants.STUDENT_INDIVIDU_ENDPOINT.replace("{uuid}", uuid)
            val individuReq = Request.Builder()
                .url("${ApiConstants.PROGRES_BASE_URL}$individuPath")
                .get()
                .header("Authorization", progresToken)
                .header("User-Agent", ApiConstants.PROGRES_USER_AGENT)
                .header("Accept", "application/json")
                .build()

            var fullName = matricule
            client.newCall(individuReq).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status == 200) {
                    val raw = resp.body?.string().orEmpty()
                    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    if (obj != null) {
                        val arName = "${obj.str("prenomArabe").orEmpty()} ${obj.str("nomArabe").orEmpty()}".trim()
                        val ltName = "${obj.str("prenomLatin").orEmpty()} ${obj.str("nomLatin").orEmpty()}".trim()
                        if (arName.isNotEmpty()) {
                            fullName = arName
                        } else if (ltName.isNotEmpty()) {
                            fullName = ltName
                        }
                    }
                }
            }

            var establishmentId: String? = null
            var establishmentName: String? = null
            var academicYear: String? = null

            val diasPath = ApiConstants.STUDENT_DIAS_ENDPOINT.replace("{uuid}", uuid)
            val diasReq = Request.Builder()
                .url("${ApiConstants.PROGRES_BASE_URL}$diasPath")
                .get()
                .header("Authorization", progresToken)
                .header("User-Agent", ApiConstants.PROGRES_USER_AGENT)
                .header("Accept", "application/json")
                .build()

            client.newCall(diasReq).execute().use { resp ->
                if (resp.code == 200) {
                    val raw = resp.body?.string().orEmpty()
                    val arr = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull()
                    val first = arr?.firstOrNull() as? JsonObject
                    if (first != null) {
                        establishmentId = first.str("etablissementId")
                        establishmentName = first.str("llEtablissementArabe")
                            ?: first.str("llEtablissementLatin")
                        academicYear = first.str("anneeAcademiqueCode")
                    }
                }
            }

            StudentProfile(
                uuid = uuid,
                matricule = matricule,
                fullName = fullName,
                establishmentId = establishmentId,
                establishmentName = establishmentName,
                academicYear = academicYear
            )
        }
    }

    override suspend fun fetchExistingReservations(
        onouToken: String
    ): List<MealReservation> = RetryExecutor.executeWithRetry {
        withContext(Dispatchers.IO) {
            val url = "${ApiConstants.ONOU_BASE_URL}${ApiConstants.ONOU_RESERVATIONS_ENDPOINT}"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("token", onouToken)
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .applyOnouHeaders(bearerToken = onouToken)
                .build()

            client.newCall(request).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status != 200) {
                    throw AppException.NetworkException(statusCode = status)
                }

                val raw = resp.body?.string().orEmpty()
                val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    ?: return@withContext emptyList()
                val items = (root["data"] as? JsonArray) ?: return@withContext emptyList()
                val verifiedAt = DateUtilsDz.nowInAlgiersIso()

                items.mapNotNull { element ->
                    val item = element as? JsonObject ?: return@mapNotNull null
                    val mealAr = item.str("mealtype_ar").orEmpty()
                    val mealType = MealType.fromServer(
                        menuType = item.intVal("menu_type"),
                        mealTypeAr = mealAr
                    )
                    MealReservation(
                        serverId = item.intVal("id"),
                        dateReserve = item.str("date_reserve").orEmpty(),
                        mealType = mealType,
                        mealNameAr = mealAr.ifEmpty { mealType.labelAr },
                        mealNameFr = item.str("mealtype_fr"),
                        depotId = item.intVal("id_depot")
                            ?: item.intVal("depot_id")
                            ?: item.intVal("idDepot"),
                        depotName = item.str("depot_ar"),
                        status = ReservationStatus.CONFIRMED,
                        verifiedAt = verifiedAt
                    )
                }
            }
        }
    }

    override suspend fun submitMealReservation(
        onouToken: String,
        uuid: String,
        dateReserve: String,
        mealType: MealType,
        wilayaCode: String,
        depotId: Int,
        residenceId: Int
    ): MealBookingAttemptResult = RetryExecutor.executeWithRetry {
        withContext(Dispatchers.IO) {
            val detailStr = buildJsonObject {
                put("date_reserve", dateReserve)
                put("menu_type", mealType.id)
                put("idDepot", depotId)
            }.toString()

            val bodyStr = buildJsonObject {
                put("uuid", uuid)
                put("wilaya", wilayaCode)
                put("residence", residenceId)
                put("token", onouToken)
                put("details", buildJsonArray { add(JsonPrimitive(detailStr)) })
            }.toString()

            val request = Request.Builder()
                .url("${ApiConstants.ONOU_BASE_URL}${ApiConstants.ONOU_RESERVE_MEAL_ENDPOINT}")
                .post(bodyStr.toRequestBody(jsonMediaType))
                .applyOnouHeaders(bearerToken = onouToken, bodyStr = bodyStr)
                .build()

            client.newCall(request).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status != 200) {
                    throw AppException.NetworkException(statusCode = status)
                }

                val raw = resp.body?.string().orEmpty()
                val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                val items = root?.get("data") as? JsonArray
                val first = items?.firstOrNull() as? JsonObject
                if (first != null) {
                    val msg = first.str("message").orEmpty()
                    val ok = first.boolVal("status") == true || msg.contains("بنجاح")
                    return@withContext MealBookingAttemptResult(
                        accepted = ok,
                        message = msg.ifEmpty { if (ok) "تم الحجز بنجاح" else "تعذر الحجز" }
                    )
                }

                MealBookingAttemptResult(
                    accepted = false,
                    message = "استجابة غير متوقعة من خادم الإطعام"
                )
            }
        }
    }

    override suspend fun fetchAvailableBookingLocations(
        progresToken: String,
        onouToken: String?,
        uuid: String,
        wilayaCode: String?,
        residenceId: Int
    ): BookingLocationsFetchResult {
        val discovered = mutableListOf<BookingLocation>()
        var status = AccommodationStatus.UNSPECIFIED
        var resId: Int? = null
        var resName: String? = null
        var activeOnouToken = onouToken?.takeIf { it.isNotBlank() }

        val cleanWilaya = wilayaCode?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanWilaya != null && progresToken.isNotBlank() && uuid.isNotBlank()) {
            val sessionResult = exchangeOnouSession(
                progresToken = progresToken,
                uuid = uuid,
                wilayaCode = cleanWilaya,
                residenceId = residenceId
            )
            activeOnouToken = sessionResult.token
            if (sessionResult.accommodationStatus != AccommodationStatus.UNSPECIFIED) {
                status = sessionResult.accommodationStatus
            }
            resId = sessionResult.residenceId
            resName = sessionResult.residenceName
            discovered.addAll(sessionResult.discoveredLocations)
        }

        if (!activeOnouToken.isNullOrBlank() && cleanWilaya != null) {
            val reservations = fetchExistingReservations(activeOnouToken)
            reservations.forEach { item ->
                val dId = item.depotId?.takeIf { it > 0 } ?: return@forEach
                val dName = item.depotName?.trim()?.takeIf { it.isNotEmpty() } ?: "#$dId"
                discovered.add(
                    BookingLocation(
                        depotId = dId,
                        name = dName,
                        wilayaCode = cleanWilaya,
                        isResidence = status == AccommodationStatus.RESIDENT,
                        residenceId = resId,
                        isApproved = false,
                        source = "server_history"
                    )
                )
            }
        }

        return BookingLocationsFetchResult(
            accommodationStatus = status,
            residenceId = resId,
            residenceName = resName,
            wilayaCode = cleanWilaya,
            locations = discovered.distinctBy { it.depotId to it.wilayaCode }
        )
    }
}
