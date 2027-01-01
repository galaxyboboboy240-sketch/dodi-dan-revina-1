package com.example.data.model

import com.example.data.util.dateKeyOf
import com.example.data.util.parseIsoDate
import java.util.Calendar

data class DailyChallengePrompt(
    val id: Int,
    val title: String,
    val hint: String,
    val category: String,
    val emoji: String,
)

/**
 * Curated rotating Indonesian daily couple photo challenges.
 * Both partners deterministically see the exact same mission for any dateKey ("YYYY-MM-DD").
 */
val DAILY_CHALLENGE_PROMPTS: List<DailyChallengePrompt> = listOf(
    DailyChallengePrompt(1, "Foto kopi atau minuman hari ini", "Abadikan minuman yang menemani harimu sekarang.", "Kuliner", "☕"),
    DailyChallengePrompt(2, "Langit di atasmu saat ini", "Mendung, cerah, atau senja — kirim langit versimu.", "Momen", "🌤️"),
    DailyChallengePrompt(3, "Selfie senyum paling manis", "Satu senyum kecil buat bikin pasangan ikut senang.", "Selfie", "😊"),
    DailyChallengePrompt(4, "Benda warna merah muda di dekatmu", "Cari sesuatu yang mengingatkanmu pada kasih sayang.", "Kreatif", "🌸"),
    DailyChallengePrompt(5, "Sepatu atau langkah kakimu", "Foto POV kaki saat beraktivitas hari ini.", "Keseharian", "👟"),
    DailyChallengePrompt(6, "Makanan favorit yang dimakan hari ini", "Bikin pasangan ngiler dikit nggak apa-apa.", "Kuliner", "🍜"),
    DailyChallengePrompt(7, "Sudut paling nyaman di rumah", "Tempat favoritmu untuk rebahan atau bersantai.", "Keseharian", "🛋️"),
    DailyChallengePrompt(8, "Foto jari atau tanda cinta", "Heart sign, peace, atau lambaian tangan buat dia.", "Romantis", "🫶"),
    DailyChallengePrompt(9, "Bayanganmu di bawah cahaya", "Main kreatif dengan bayangan matahari atau lampu.", "Kreatif", "✨"),
    DailyChallengePrompt(10, "Buku, lagu, atau tontonan hari ini", "Bagikan hiburan yang lagi bikin kamu betah.", "Momen", "🎧"),
    DailyChallengePrompt(11, "Pemandangan dari jendela terdekat", "Intip dunia luar dari tempatmu berada sekarang.", "Momen", "🪟"),
    DailyChallengePrompt(12, "Benda yang selalu kamu bawa", "Dompet, kunci, parfum, atau jimat keberuntunganmu.", "Keseharian", "🎒"),
    DailyChallengePrompt(13, "Foto cermin cepat (mirror selfie)", "Tunjukkan outfit hari ini tanpa perlu ribet.", "Selfie", "🪞"),
    DailyChallengePrompt(14, "Sesuatu yang hijau & bikin tenang", "Tanaman, pohon, atau daun kecil di sekitarmu.", "Momen", "🌿"),
    DailyChallengePrompt(15, "Camilan manis atau asin sore ini", "Apa teman ngemilmu hari ini?", "Kuliner", "🍪"),
    DailyChallengePrompt(16, "Ekspresi kangen versi lucu", "Foto wajah kangen, melet, atau manyun menggemaskan.", "Selfie", "🥺"),
    DailyChallengePrompt(17, "Warna biru yang kamu temukan", "Bisa baju, langit, mug, atau benda random di dekatmu.", "Kreatif", "💙"),
    DailyChallengePrompt(18, "Meja kerja atau belajar sekarang", "Rapi ataupun berantakan, kirim apa adanya.", "Keseharian", "💻"),
    DailyChallengePrompt(19, "Cahaya lampu paling estetik", "Lampu jalan, neon, atau lampu tidur hangat malam ini.", "Kreatif", "💡"),
    DailyChallengePrompt(20, "Foto jalanan yang kamu lewati", "Jejak perjalanan kecilmu hari ini.", "Momen", "🛣️"),
    DailyChallengePrompt(21, "Benda kecil pemberian pasangan", "Atau hal kecil yang bikin kamu langsung ingat dia.", "Romantis", "💌"),
    DailyChallengePrompt(22, "Sarapan atau makan malam hari ini", "Porsi kenyang biar tetap sehat dan semangat.", "Kuliner", "🍱"),
    DailyChallengePrompt(23, "Awan berbentuk unik", "Atau langit sore menjelang malam yang paling indah.", "Momen", "☁️"),
    DailyChallengePrompt(24, "Foto close-up tekstur favorit", "Kain lembut, kayu, hujan di kaca, atau bunga.", "Kreatif", "📸"),
    DailyChallengePrompt(25, "Sesuatu yang bikin kamu bersyukur", "Satu momen sederhana yang membuat harimu hangat.", "Romantis", "🙏"),
    DailyChallengePrompt(26, "Hewan lucu atau tanaman mungil", "Kalau ketemu kucing, burung, atau bunga cantik, jepret!", "Momen", "🐾"),
    DailyChallengePrompt(27, "Foto tangan dengan minuman hangat", "Pose cozy biar suasana makin adem.", "Keseharian", "🫖"),
    DailyChallengePrompt(28, "Tempat impian yang pengen dikunjungi", "Poster, layar, atau sudut mirip tempat liburan kita.", "Romantis", "✈️"),
    DailyChallengePrompt(29, "Pakaian warna favorit hari ini", "Spill warna baju atau aksesori andalanmu.", "Selfie", "👕"),
    DailyChallengePrompt(30, "Es krim, buah, atau minuman segar", "Yang paling pas buat nyegerin suasana hati.", "Kuliner", "🍓"),
    DailyChallengePrompt(31, "Tulisan tangan singkat untuk pasangan", "Tulis 'I love you' atau semangat di kertas, lalu foto!", "Romantis", "✍️"),
    DailyChallengePrompt(32, "Benda berbentuk bulat di sekitarmu", "Jam, cangkir, kue, atau apapun yang unik.", "Kreatif", "⭕"),
    DailyChallengePrompt(33, "Suasana pagi atau malam di kamarmu", "Pencahayaan hangat sebelum mulai atau tutup hari.", "Keseharian", "🌙"),
    DailyChallengePrompt(34, "Foto siluet atau backlight estetik", "Ambil foto menghadap cahaya biar dramatis.", "Kreatif", "🌅"),
    DailyChallengePrompt(35, "Favoritmu dari minggu ini", "Satu foto apa saja yang paling mewakili mood hari ini.", "Momen", "🌟"),
    DailyChallengePrompt(36, "Pose wink atau senyum mata", "Tutup minggu ini dengan foto terbaikmu buat pasangan.", "Selfie", "😉"),
)

fun dailyPromptForDate(dateKey: String): DailyChallengePrompt {
    val (y, m, d) = parseIsoDate(dateKey)
    val cal = Calendar.getInstance().apply {
        set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val dayIndex = (cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR))
        .mod(DAILY_CHALLENGE_PROMPTS.size)
    return DAILY_CHALLENGE_PROMPTS[dayIndex]
}

data class DailyChallengeStats(
    val bothCompletedCount: Int,
    val currentMissionStreak: Int,
    val totalParticipatedCount: Int,
)

fun computeDailyChallengeStats(
    entries: List<DailyChallengeEntry>,
    todayDateKey: String,
): DailyChallengeStats {
    val byDate = entries.associateBy { it.dateKey }
    val bothCompletedDates = entries
        .filter { it.isBothCompleted }
        .map { it.dateKey }
        .toSet()

    var streak = 0
    val cal = Calendar.getInstance().apply {
        val (y, m, d) = parseIsoDate(todayDateKey)
        set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    // If today isn't completed yet, allow streak counting to continue from yesterday
    if (!bothCompletedDates.contains(todayDateKey)) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (bothCompletedDates.contains(dateKeyOf(cal))) {
        streak++
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }

    val participated = byDate.values.count { it.hasOwnerPhoto || it.hasPartnerPhoto }
    return DailyChallengeStats(
        bothCompletedCount = bothCompletedDates.size,
        currentMissionStreak = streak,
        totalParticipatedCount = participated,
    )
}
