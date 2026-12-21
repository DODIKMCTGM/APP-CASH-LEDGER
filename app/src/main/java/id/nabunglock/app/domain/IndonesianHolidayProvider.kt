package id.nabunglock.app.domain

import id.nabunglock.app.data.db.HolidayEntity

object IndonesianHolidayProvider {

    val provinces = listOf(
        "Jawa Timur",
        "Jawa Tengah",
        "Jawa Barat",
        "DKI Jakarta",
        "DI Yogyakarta",
        "Banten",
        "Bali",
        "Sumatera Utara",
        "Sumatera Selatan",
        "Sulawesi Selatan",
        "Kalimantan Timur"
    )

    /**
     * Daftar referensi libur nasional, hari raya, serta perkiraan libur semester/kenaikan kelas
     * berdasarkan pola kalender pendidikan Indonesia (2025-2027).
     * Karena tanggal libur semester daerah dapat berubah sesuai SK Dinas Pendidikan setempat,
     * pengguna dapat memperbarui atau menambah tanggal manual melalui halaman Kalender.
     */
    fun getDefaultHolidays(): List<HolidayEntity> = listOf(
        // 2025 Nasional & Hari Raya
        HolidayEntity("2025-01-01", "Tahun Baru 2025 Masehi", "NATIONAL"),
        HolidayEntity("2025-01-27", "Isra Mikraj Nabi Muhammad SAW", "RELIGIOUS"),
        HolidayEntity("2025-01-29", "Tahun Baru Imlek 2576", "RELIGIOUS"),
        HolidayEntity("2025-03-29", "Hari Suci Nyepi", "RELIGIOUS"),
        HolidayEntity("2025-03-31", "Hari Raya Idul Fitri 1446 H", "RELIGIOUS"),
        HolidayEntity("2025-04-01", "Hari Raya Idul Fitri 1446 H (Hari ke-2)", "RELIGIOUS"),
        HolidayEntity("2025-04-18", "Wafat Yesus Kristus", "RELIGIOUS"),
        HolidayEntity("2025-05-01", "Hari Buruh Internasional", "NATIONAL"),
        HolidayEntity("2025-05-12", "Hari Raya Waisak 2569 BE", "RELIGIOUS"),
        HolidayEntity("2025-05-29", "Kenaikan Yesus Kristus", "RELIGIOUS"),
        HolidayEntity("2025-06-01", "Hari Lahir Pancasila", "NATIONAL"),
        HolidayEntity("2025-06-06", "Hari Raya Idul Adha 1446 H", "RELIGIOUS"),
        HolidayEntity("2025-06-27", "Tahun Baru Islam 1447 H", "RELIGIOUS"),
        HolidayEntity("2025-08-17", "Hari Kemerdekaan RI", "NATIONAL"),
        HolidayEntity("2025-09-05", "Maulid Nabi Muhammad SAW", "RELIGIOUS"),
        HolidayEntity("2025-12-25", "Hari Raya Natal", "RELIGIOUS"),

        // 2026 Nasional & Hari Raya
        HolidayEntity("2026-01-01", "Tahun Baru 2026 Masehi", "NATIONAL"),
        HolidayEntity("2026-01-16", "Isra Mikraj Nabi Muhammad SAW", "RELIGIOUS"),
        HolidayEntity("2026-02-17", "Tahun Baru Imlek 2577", "RELIGIOUS"),
        HolidayEntity("2026-03-19", "Hari Suci Nyepi", "RELIGIOUS"),
        HolidayEntity("2026-03-20", "Idul Fitri 1447 H", "RELIGIOUS"),
        HolidayEntity("2026-03-21", "Idul Fitri 1447 H (Hari ke-2)", "RELIGIOUS"),
        HolidayEntity("2026-04-03", "Wafat Yesus Kristus", "RELIGIOUS"),
        HolidayEntity("2026-05-01", "Hari Buruh Internasional", "NATIONAL"),
        HolidayEntity("2026-05-14", "Kenaikan Yesus Kristus", "RELIGIOUS"),
        HolidayEntity("2026-05-27", "Hari Raya Idul Adha 1447 H", "RELIGIOUS"),
        HolidayEntity("2026-05-31", "Hari Raya Waisak 2570 BE", "RELIGIOUS"),
        HolidayEntity("2026-06-01", "Hari Lahir Pancasila", "NATIONAL"),
        HolidayEntity("2026-06-16", "Tahun Baru Islam 1448 H", "RELIGIOUS"),
        HolidayEntity("2026-08-17", "Hari Kemerdekaan RI", "NATIONAL"),
        HolidayEntity("2026-08-25", "Maulid Nabi Muhammad SAW", "RELIGIOUS"),
        HolidayEntity("2026-12-25", "Hari Raya Natal", "RELIGIOUS"),

        // Libur Semester & Kenaikan Kelas / Akhir Tahun Ajaran (Referensi Kalender Pendidikan)
        *rangeHolidays("2026-06-22", "2026-07-11", "Libur Kenaikan Kelas / Akhir Tahun Ajaran 2025/2026", "CLASS_PROMOTION").toTypedArray(),
        *rangeHolidays("2026-12-21", "2027-01-02", "Libur Semester Ganjil 2026/2027", "SEMESTER").toTypedArray(),

        // 2027 Awal Tahun
        HolidayEntity("2027-01-01", "Tahun Baru 2027 Masehi", "NATIONAL"),
        HolidayEntity("2027-01-05", "Isra Mikraj Nabi Muhammad SAW (Perkiraan)", "RELIGIOUS"),
        HolidayEntity("2027-02-06", "Tahun Baru Imlek 2578", "RELIGIOUS")
    )

    private fun rangeHolidays(startIso: String, endIso: String, title: String, category: String): List<HolidayEntity> {
        val list = mutableListOf<HolidayEntity>()
        var current = java.time.LocalDate.parse(startIso)
        val end = java.time.LocalDate.parse(endIso)
        while (!current.isAfter(end)) {
            list.add(HolidayEntity(current.toString(), title, category, "Referensi Nasional"))
            current = current.plusDays(1)
        }
        return list
    }

    fun categoryLabel(category: String): String = when (category) {
        "NATIONAL" -> "Libur Nasional"
        "RELIGIOUS" -> "Hari Raya"
        "SEMESTER" -> "Libur Semester"
        "CLASS_PROMOTION" -> "Libur Kenaikan Kelas"
        "ACADEMIC_YEAR_END" -> "Akhir Tahun Ajaran"
        "REGIONAL" -> "Libur Sekolah Daerah"
        "MANUAL" -> "Libur Manual"
        else -> "Hari Libur"
    }
}
