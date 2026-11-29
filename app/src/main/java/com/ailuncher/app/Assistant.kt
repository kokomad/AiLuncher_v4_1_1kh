package com.ailuncher.app

/** مساعد محلي بالكامل: يفهم أوامر عربية/إنجليزية بسيطة ويبحث بتسامح مع الأخطاء الإملائية. */
object Assistant {
    private val stop = setOf(
        "افتح", "شغل", "ابحث", "عن", "لي", "تطبيق", "برنامج", "اريد", "ابي", "ابغي", "بدي", "ممكن", "لو", "سمحت",
        "في", "على", "open", "launch", "start", "the", "app", "search", "for"
    )

    private val synonyms: Map<String, List<String>> = mapOf(
        "كاميرا" to listOf("camera"), "تصوير" to listOf("camera"),
        "صور" to listOf("photos", "gallery"), "معرض" to listOf("gallery", "photos"), "استديو" to listOf("gallery"),
        "رسايل" to listOf("messag", "sms", "mms"), "رسائل" to listOf("messag", "sms"), "مسج" to listOf("messag", "sms"),
        "هاتف" to listOf("phone", "dialer", "contacts"), "اتصال" to listOf("phone", "dialer"), "جهات" to listOf("contacts"),
        "متصفح" to listOf("chrome", "browser", "firefox", "edge", "brave"), "انترنت" to listOf("chrome", "browser"),
        "خرايط" to listOf("maps"), "خرائط" to listOf("maps"), "موقع" to listOf("maps"),
        "ساعه" to listOf("clock"), "منبه" to listOf("clock", "alarm"), "حاسبه" to listOf("calcul"),
        "موسيقي" to listOf("music", "spotify", "player"), "اغاني" to listOf("music", "spotify"),
        "فيديو" to listOf("youtube", "video"), "ملفات" to listOf("files", "documents"),
        "اعدادات" to listOf("settings"), "بريد" to listOf("mail", "gmail"), "ايميل" to listOf("mail", "gmail"),
        "متجر" to listOf("vending", "play store", "store"), "تقويم" to listOf("calendar"), "ملاحظات" to listOf("notes", "keep")
    )

    fun normalize(input: String): String = input.lowercase()
        .replace(Regex("[\\u064B-\\u065F\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي')
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun stem(t: String) = if (t.length > 3 && t.startsWith("ال")) t.substring(2) else t

    fun tokens(q: String): List<String> =
        normalize(q).split(" ").filter { it.isNotBlank() && it !in stop }.map(::stem)

    private fun lev(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    fun search(query: String, apps: List<AppEntry>): List<AppEntry> {
        val toks = tokens(query)
        if (toks.isEmpty()) return apps
        return apps.map { app ->
            val title = normalize(app.title)
            val pkg = app.packageName.lowercase()
            val words = title.split(" ")
            var score = 0.0
            for (t in toks) {
                if (title.startsWith(t)) score += 4.0 else if (title.contains(t)) score += 3.0
                if (pkg.contains(t)) score += 2.0
                synonyms.filterKeys { it.contains(t) || t.contains(it) }.values.flatten()
                    .forEach { s -> if (pkg.contains(s) || title.contains(s)) score += 2.0 }
                if (t.length >= 4 && words.any { w -> w.length >= 3 && lev(t, w) <= 1 }) score += 1.5
            }
            app to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}
