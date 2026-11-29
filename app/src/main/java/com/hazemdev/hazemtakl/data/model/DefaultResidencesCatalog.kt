package com.hazemdev.hazemtakl.data.model

/**
 * Verified catalog of Algerian university residences extracted from live ONOU API responses
 * and project constants. Only verified numeric `depotId` values are included.
 */
object DefaultResidencesCatalog {

    val RESIDENCES: List<BookingLocation> = listOf(
        // Batna - Wilaya 05 (DOU Batna Fesdis)
        BookingLocation(
            depotId = 48,
            name = "الاقامة الجامعية فسديس 01",
            nameFr = "RU FESDIS 01",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 49,
            name = "الاقامة الجامعية فسديس 02",
            nameFr = "RU FESDIS 02",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 50,
            name = "الاقامة الجامعية فسديس 03",
            nameFr = "RU FESDIS 03",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 51,
            name = "الاقامة الجامعية فسديس 04",
            nameFr = "RU FESDIS 04",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 52,
            name = "الاقامة الجامعية فسديس 05",
            nameFr = "RU FESDIS 05",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 53,
            name = "الاقامة الجامعية فسديس 06",
            nameFr = "RU FESDIS 06",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 54,
            name = "الاقامة الجامعية 1000 سرير بريكة",
            nameFr = "RU 1000 Lits Barika",
            wilayaCode = "05",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        // Other verified residences extracted from ONOU API (46-47)
        BookingLocation(
            depotId = 46,
            name = "الإقامة الجامعية الإخوة الشهداء حليسي عيسى ومحمد والسعيد أبناء دمبري",
            nameFr = "RU Freres Hellissi",
            wilayaCode = "04",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 47,
            name = "الإقامة الجامعية عمران أم هاني إبنة عمار",
            nameFr = "RU Amrane Oum Hani",
            wilayaCode = "04",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        // Bejaia - Wilaya 06
        BookingLocation(
            depotId = 57,
            name = "الإقامة الجامعية تارقة أوزمور",
            nameFr = "RU Targa Ouzemmour",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 58,
            name = "الإقامة الجامعية إحدادن",
            nameFr = "RU Ihaddaden",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 59,
            name = "الإقامة الجامعية 1000 سرير",
            nameFr = "RU 1000 Lits",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 60,
            name = "الإقامة الجامعية 17 أكتوبر 1961",
            nameFr = "RU 17 Octobre 1961",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 61,
            name = "الإقامة الجامعية المشتلة",
            nameFr = "RU El Machtelet",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 62,
            name = "الإقامة الجامعية إرياحن",
            nameFr = "RU Iriahen",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 63,
            name = "الاقامة الجامعية برشيش 01",
            nameFr = "RU Berchiche 01",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 64,
            name = "الاقامة الجامعية برشيش 02",
            nameFr = "RU Berchiche 02",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 65,
            name = "الاقامة الجامعية برشيش 03",
            nameFr = "RU Berchiche 03",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 66,
            name = "الاقامة الجامعية برشيش 04",
            nameFr = "RU Berchiche 04",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 67,
            name = "الاقامة الجامعية اميزور 01",
            nameFr = "RU Amizour 01",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 68,
            name = "الاقامة الجامعية اميزور 02",
            nameFr = "RU Amizour 02",
            wilayaCode = "06",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        // Biskra - Wilaya 07
        BookingLocation(
            depotId = 70,
            name = "الاقامة الجامعية اناث",
            nameFr = "RU Filles",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 71,
            name = "الاقامة الجامعية 1000 سرير",
            nameFr = "RU 1000 Lits Biskra",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 72,
            name = "الاقامة الجامعية 1000 سرير الجديدة",
            nameFr = "RU 1000 Lits Nouvelle",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 73,
            name = "الاقامة الجامعية 500 سرير السكن سابقا",
            nameFr = "RU 500 Lits",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 74,
            name = "الاقامة خباش عبد الحميد",
            nameFr = "RU Khobache Abdelhamid",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 75,
            name = "الاقامة الجامعية الحاجب 01",
            nameFr = "RU El Hadjeb 01",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 77,
            name = "الاقامة الجامعية سلطاني صالح المدعو القط",
            nameFr = "RU Soltani Salah",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 78,
            name = "الاقامة الجامعية دبابش السعيد بن محمد",
            nameFr = "RU Debabeche Said",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 79,
            name = "الاقامة الجامعية بوبقيرة الحاج بن أحمد",
            nameFr = "RU Boubekira Hadj",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        ),
        BookingLocation(
            depotId = 80,
            name = "الاقامة الجامعية جوادي بشير بن صالح المدعو بولحبال",
            nameFr = "RU Djouadi Bachir",
            wilayaCode = "07",
            isResidence = true,
            bookingEligibility = true,
            source = "catalog_verified"
        )
    )

    /**
     * Merges [liveLocations] from ONOU API / local database with [RESIDENCES],
     * deduplicating by `depotId` and prioritizing live API data when present.
     */
    fun mergeWith(
        liveLocations: List<BookingLocation>,
        wilayaFilter: String? = null
    ): List<BookingLocation> {
        val mergedByDepot = linkedMapOf<Int, BookingLocation>()
        for (loc in liveLocations) {
            mergedByDepot[loc.depotId] = loc
        }

        val cleanWilaya = wilayaFilter?.trim()?.takeIf { it.isNotEmpty() }
        for (catalogLoc in RESIDENCES) {
            if (cleanWilaya != null && catalogLoc.wilayaCode != cleanWilaya) continue
            if (!mergedByDepot.containsKey(catalogLoc.depotId)) {
                mergedByDepot[catalogLoc.depotId] = catalogLoc
            }
        }

        return mergedByDepot.values.sortedWith(
            compareByDescending<BookingLocation> { it.isApproved }
                .thenByDescending { it.source != "catalog_verified" }
                .thenBy { it.depotId }
        )
    }
}
