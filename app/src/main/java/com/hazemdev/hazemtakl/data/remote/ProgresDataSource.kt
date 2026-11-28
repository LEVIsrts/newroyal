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

    suspend fun cancelMealReservation(
        onouToken: String,
        reservationId: Int
    ): MealBookingAttemptResult

    /**
     * Queries verified PROGRES/ONOU session, OpenAPI location endpoints, and reservation history
     * for eligible booking locations.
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

    private fun JsonObject.intVal(key: String): Int? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return prim.intOrNull ?: prim.contentOrNull?.trim()?.toIntOrNull()
    }

    private fun JsonObject.boolVal(key: String): Boolean? {
        val prim = this[key] as? JsonPrimitive ?: return null
        prim.booleanOrNull?.let { return it }
        return when (prim.contentOrNull?.trim()?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
    }

    private fun JsonObject.firstStr(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> str(key)?.trim()?.takeIf { it.isNotEmpty() } }

    private fun JsonObject.firstPositiveInt(vararg keys: String): Int? =
        keys.firstNotNullOfOrNull { key -> intVal(key)?.takeIf { it > 0 } }

    private fun mergeBookingLocations(items: List<BookingLocation>): List<BookingLocation> {
        val merged = linkedMapOf<Pair<Int, String>, BookingLocation>()
        for (loc in items) {
            val key = loc.depotId to loc.wilayaCode
            val prev = merged[key]
            if (prev == null) {
                merged[key] = loc
            } else {
                val prevIsFallback = prev.name.isBlank() || prev.name.startsWith("#")
                val nextIsReal = loc.name.isNotBlank() && !loc.name.startsWith("#")
                merged[key] = prev.copy(
                    name = if (prevIsFallback && nextIsReal) loc.name else prev.name,
                    nameFr = prev.nameFr ?: loc.nameFr,
                    isResidence = prev.isResidence || loc.isResidence,
                    residenceId = prev.residenceId ?: loc.residenceId,
                    isApproved = prev.isApproved || loc.isApproved,
                    eligibleForAccommodation = prev.eligibleForAccommodation ?: loc.eligibleForAccommodation,
                    bookingEligibility = prev.bookingEligibility && loc.bookingEligibility
                )
            }
        }
        return merged.values.toList()
    }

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

        val dataObj = obj["data"] as? JsonObject
        val inspectObjects = listOfNotNull(obj, dataObj)

        val explicitBool = inspectObjects.firstNotNullOfOrNull { target ->
            target.boolVal("hebergement")
                ?: target.boolVal("isHeberge")
                ?: target.boolVal("hasResidence")
                ?: target.boolVal("heberge")
        }

        val resId = inspectObjects.firstNotNullOfOrNull { target ->
            target.firstPositiveInt("id_residence", "residenceId", "residence_id", "residence")
        }

        val resName = inspectObjects.firstNotNullOfOrNull { target ->
            target.firstStr("residence_ar", "residenceAr", "residenceName", "nomResidence")
        }

        val status = when {
            explicitBool == true || resId != null || resName != null -> AccommodationStatus.RESIDENT
            explicitBool == false -> AccommodationStatus.NON_RESIDENT
            else -> AccommodationStatus.UNSPECIFIED
        }

        val locations = mutableListOf<BookingLocation>()
        val fallbackWilaya = inspectObjects.firstNotNullOfOrNull { target ->
            target.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
        } ?: wilayaCode?.trim().orEmpty()

        for (target in inspectObjects) {
            val singleDepotId = target.firstPositiveInt("idDepot", "depot_id", "id_depot", "depotId")
            val singleDepotName = target.firstStr("ll_depot_ar", "depot_ar", "depotName", "depot_name")
            if (singleDepotId != null && fallbackWilaya.isNotBlank()) {
                val singleApproved = target.boolVal("isApproved")
                    ?: target.boolVal("is_approved")
                    ?: target.boolVal("approved")
                    ?: (resId != null)
                locations.add(
                    BookingLocation(
                        depotId = singleDepotId,
                        name = singleDepotName ?: resName ?: "#$singleDepotId",
                        wilayaCode = fallbackWilaya,
                        isResidence = resId != null,
                        residenceId = resId,
                        isApproved = singleApproved,
                        source = sourceTag
                    )
                )
            }

            val typedArrays = listOf(
                "residences" to true,
                "restaurants" to false,
                "depots" to null,
                "locations" to null,
                "data" to null
            )

            for ((arrayKey, defaultIsResidence) in typedArrays) {
                val arr = target[arrayKey] as? JsonArray ?: continue
                arr.forEach { element ->
                    val item = element as? JsonObject ?: return@forEach
                    val dId = item.firstPositiveInt(
                        "idDepot",
                        "depot_id",
                        "id_depot",
                        "depotId",
                        "id"
                    ) ?: return@forEach

                    val dWilaya = item.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
                        ?: fallbackWilaya
                    if (dWilaya.isBlank()) return@forEach

                    val dResId = item.firstPositiveInt(
                        "id_residence",
                        "residenceId",
                        "residence_id",
                        "residence"
                    ) ?: resId?.takeIf { defaultIsResidence == true }

                    val dExplicitIsResidence = item.boolVal("isResidence") ?: item.boolVal("is_residence")
                    val dIsResidence = dExplicitIsResidence ?: defaultIsResidence ?: (dResId != null)
                    val dIsApproved = item.boolVal("isApproved")
                        ?: item.boolVal("is_approved")
                        ?: item.boolVal("approved")
                        ?: item.boolVal("isDefault")
                        ?: (dIsResidence && dResId != null && resId != null && dResId == resId)

                    val dName = item.firstStr(
                        "ll_depot_ar",
                        "depot_ar",
                        "depotName",
                        "depot_name",
                        "residence_ar",
                        "residenceAr",
                        "residenceName",
                        "nomResidence",
                        "name",
                        "nom",
                        "libelle",
                        "designation"
                    ) ?: "#$dId"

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
            }
        }

        return ParsedAccommodationMetadata(
            status = status,
            residenceId = resId,
            residenceName = resName,
            locations = mergeBookingLocations(locations)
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

                val serverWilaya = obj.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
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
                val allLocations = mergeBookingLocations(
                    onouResult?.discoveredLocations.orEmpty() + authMeta.locations
                )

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
            var nameFr: String? = null
            var wilaya: String? = null
            var eligibleForAccommodation: Boolean? = null
            var allowedDepotIds = emptyList<Int>()

            client.newCall(individuReq).execute().use { resp ->
                val status = resp.code
                throwIfErrorStatus(status, resp.header("retry-after"))
                if (status == 200) {
                    val raw = resp.body?.string().orEmpty()
                    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    if (obj != null) {
                        val arName = obj.firstStr("nameAr")
                            ?: "${obj.str("prenomArabe").orEmpty()} ${obj.str("nomArabe").orEmpty()}".trim()
                        val ltName = obj.firstStr("nameFr")
                            ?: "${obj.str("prenomLatin").orEmpty()} ${obj.str("nomLatin").orEmpty()}".trim()
                        if (ltName.isNotEmpty()) {
                            nameFr = ltName
                        }
                        if (arName.isNotEmpty()) {
                            fullName = arName
                        } else if (ltName.isNotEmpty()) {
                            fullName = ltName
                        }
                        wilaya = obj.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
                        eligibleForAccommodation = obj.boolVal("eligibleForAccommodation")
                            ?: obj.boolVal("hebergement")
                            ?: obj.boolVal("isHeberge")
                            ?: obj.boolVal("hasResidence")
                        val allowedArr = obj["allowedDepotIds"] as? JsonArray
                        if (allowedArr != null) {
                            allowedDepotIds = allowedArr.mapNotNull { elem ->
                                val prim = elem as? JsonPrimitive ?: return@mapNotNull null
                                (prim.intOrNull ?: prim.contentOrNull?.trim()?.toIntOrNull())
                                    ?.takeIf { it > 0 }
                            }.distinct()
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
                        if (wilaya.isNullOrBlank()) {
                            wilaya = first.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
                        }
                        if (eligibleForAccommodation == null) {
                            eligibleForAccommodation = first.boolVal("eligibleForAccommodation")
                                ?: first.boolVal("hebergement")
                        }
                    }
                }
            }

            StudentProfile(
                uuid = uuid,
                matricule = matricule,
                fullName = fullName,
                nameFr = nameFr,
                wilaya = wilaya,
                establishmentId = establishmentId,
                establishmentName = establishmentName,
                academicYear = academicYear,
                eligibleForAccommodation = eligibleForAccommodation,
                allowedDepotIds = allowedDepotIds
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
                        depotId = item.firstPositiveInt("id_depot", "depot_id", "idDepot", "depotId"),
                        depotName = item.firstStr("depot_ar", "ll_depot_ar", "depot_name", "depotName"),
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
    ): MealBookingAttemptResult {
        val cleanWilaya = wilayaCode.trim()
        if (cleanWilaya.isBlank() || depotId <= 0) {
            throw AppException.ValidationException(
                messageAr = "معرّف موقع الحجز أو رمز الولاية غير صالح.",
                messageEn = "Booking location ID or wilaya code is invalid."
            )
        }
        return RetryExecutor.executeWithRetry {
            withContext(Dispatchers.IO) {
                val detailStr = buildJsonObject {
                    put("date_reserve", dateReserve)
                    put("menu_type", mealType.id)
                    put("idDepot", depotId)
                }.toString()

                val bodyStr = buildJsonObject {
                    put("uuid", uuid)
                    put("wilaya", cleanWilaya)
                    put("residence", residenceId.coerceAtLeast(0))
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
    }

    override suspend fun cancelMealReservation(
        onouToken: String,
        reservationId: Int
    ): MealBookingAttemptResult {
        if (reservationId <= 0) {
            throw AppException.ValidationException(
                messageAr = "معرّف الحجز غير صالح للإلغاء.",
                messageEn = "Reservation ID is invalid for cancellation."
            )
        }
        return RetryExecutor.executeWithRetry {
            withContext(Dispatchers.IO) {
                val path = ApiConstants.ONOU_CANCEL_RESERVATION_ENDPOINT
                    .replace("{reservationId}", reservationId.toString())
                val request = Request.Builder()
                    .url("${ApiConstants.ONOU_BASE_URL}$path")
                    .delete()
                    .applyOnouHeaders(bearerToken = onouToken)
                    .build()

                client.newCall(request).execute().use { resp ->
                    val status = resp.code
                    throwIfErrorStatus(status, resp.header("retry-after"))
                    if (status == 404 || status == 405 || status == 501) {
                        return@withContext MealBookingAttemptResult(
                            accepted = false,
                            message = "ميزة إلغاء الحجز غير مفعّلة على خادم ONOU حالياً"
                        )
                    }
                    if (status != 200 && status != 204) {
                        throw AppException.NetworkException(statusCode = status)
                    }

                    val raw = resp.body?.string().orEmpty()
                    if (status == 204 || raw.isBlank()) {
                        return@withContext MealBookingAttemptResult(
                            accepted = true,
                            message = "تم إلغاء الحجز بنجاح"
                        )
                    }
                    val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    val canceled = root?.boolVal("canceled") == true || root?.boolVal("status") == true
                    val msg = root?.firstStr("message").orEmpty()
                    MealBookingAttemptResult(
                        accepted = canceled,
                        message = msg.ifEmpty { if (canceled) "تم إلغاء الحجز بنجاح" else "تعذر إلغاء الحجز" }
                    )
                }
            }
        }
    }

    private fun parseOpenApiLocationsPayload(
        raw: String,
        fallbackWilaya: String?,
        approvedResidenceId: Int?,
        sourceTag: String
    ): List<BookingLocation> {
        val element = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: return emptyList()
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["data"] as? JsonArray)
                ?: (element["locations"] as? JsonArray)
                ?: (element["items"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return array.mapNotNull { entry ->
            val item = entry as? JsonObject ?: return@mapNotNull null
            val dId = item.firstPositiveInt("id", "idDepot", "depot_id", "id_depot", "depotId")
                ?: return@mapNotNull null

            val dWilaya = item.firstStr("wilaya", "wilaya_code", "wilayaCode", "id_wilaya")
                ?: fallbackWilaya?.trim()
                ?: ""
            if (dWilaya.isBlank()) return@mapNotNull null

            val typeRaw = item.firstStr("type")?.uppercase()
            val explicitIsResidence = item.boolVal("isResidence") ?: item.boolVal("is_residence")
            val isRes = when (typeRaw) {
                "RESIDENCE" -> true
                "RESTAURANT" -> false
                else -> explicitIsResidence ?: (item.firstPositiveInt("id_residence", "residenceId", "residence_id") != null)
            }

            val itemResId = if (isRes) {
                item.firstPositiveInt("id_residence", "residenceId", "residence_id", "residence") ?: dId
            } else {
                null
            }

            val nameAr = item.firstStr(
                "nameAr",
                "ll_depot_ar",
                "depot_ar",
                "residence_ar",
                "name",
                "nom"
            )
            val nameFr = item.firstStr("nameFr", "ll_depot_fr", "depot_fr", "residence_fr")
            val displayName = nameAr ?: nameFr ?: "#$dId"

            val eligibleForAcc = item.boolVal("eligibleForAccommodation")
                ?: item.boolVal("eligible_for_accommodation")
            val bookingElig = item.boolVal("bookingEligibility")
                ?: item.boolVal("booking_eligibility")
                ?: true

            val isApproved = item.boolVal("isApproved")
                ?: item.boolVal("is_approved")
                ?: item.boolVal("approved")
                ?: (isRes && (eligibleForAcc == true || (approvedResidenceId != null && (itemResId == approvedResidenceId || dId == approvedResidenceId))))

            BookingLocation(
                depotId = dId,
                name = displayName,
                nameFr = nameFr,
                wilayaCode = dWilaya,
                isResidence = isRes,
                residenceId = itemResId,
                isApproved = isApproved,
                eligibleForAccommodation = eligibleForAcc,
                bookingEligibility = bookingElig,
                source = sourceTag
            )
        }
    }

    private suspend fun fetchOpenApiLocationEndpoint(
        path: String,
        onouToken: String?,
        fallbackWilaya: String?,
        approvedResidenceId: Int?,
        sourceTag: String
    ): List<BookingLocation> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${ApiConstants.ONOU_BASE_URL}$path")
            .get()
            .applyOnouHeaders(bearerToken = onouToken)
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                when (resp.code) {
                    200 -> parseOpenApiLocationsPayload(
                        raw = resp.body?.string().orEmpty(),
                        fallbackWilaya = fallbackWilaya,
                        approvedResidenceId = approvedResidenceId,
                        sourceTag = sourceTag
                    )
                    401 -> throw AppException.AuthException()
                    403, 404, 405, 501 -> emptyList()
                    else -> emptyList()
                }
            }
        }.getOrElse { err ->
            if (err is AppException.AuthException) throw err
            emptyList()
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
        var resId: Int? = residenceId.takeIf { it > 0 }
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
            if (sessionResult.residenceId != null) {
                resId = sessionResult.residenceId
            }
            resName = sessionResult.residenceName
            discovered.addAll(sessionResult.discoveredLocations)
        }

        if (!activeOnouToken.isNullOrBlank() && uuid.isNotBlank()) {
            val eligiblePath = ApiConstants.ONOU_ELIGIBLE_LOCATIONS_ENDPOINT.replace("{uuid}", uuid)
            val studentEligible = fetchOpenApiLocationEndpoint(
                path = eligiblePath,
                onouToken = activeOnouToken,
                fallbackWilaya = cleanWilaya,
                approvedResidenceId = resId,
                sourceTag = "eligible_locations"
            )
            discovered.addAll(studentEligible)

            if (studentEligible.isEmpty()) {
                val directoryLocations = fetchOpenApiLocationEndpoint(
                    path = ApiConstants.ONOU_LOCATIONS_ENDPOINT,
                    onouToken = activeOnouToken,
                    fallbackWilaya = cleanWilaya,
                    approvedResidenceId = resId,
                    sourceTag = "locations_directory"
                )
                discovered.addAll(directoryLocations)
            }
        } else {
            val publicLocations = fetchOpenApiLocationEndpoint(
                path = ApiConstants.ONOU_LOCATIONS_ENDPOINT,
                onouToken = null,
                fallbackWilaya = cleanWilaya,
                approvedResidenceId = resId,
                sourceTag = "locations_directory"
            )
            discovered.addAll(publicLocations)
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

        val merged = mergeBookingLocations(discovered)
        val approvedFromLocations = merged.firstOrNull { it.isApproved && it.isResidence }
        if (status == AccommodationStatus.UNSPECIFIED && approvedFromLocations != null) {
            status = AccommodationStatus.RESIDENT
            if (resId == null) resId = approvedFromLocations.residenceId
            if (resName.isNullOrBlank()) resName = approvedFromLocations.name
        }

        return BookingLocationsFetchResult(
            accommodationStatus = status,
            residenceId = resId,
            residenceName = resName,
            wilayaCode = cleanWilaya ?: merged.firstOrNull()?.wilayaCode,
            locations = merged
        )
    }
}
