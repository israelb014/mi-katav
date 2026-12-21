package com.ibfix.mikatav.core

/**
 * Default Hebrew spoken names. The Hebrew voice reads Latin app names badly, so common apps get a
 * Hebrew spelling. A label that already has Hebrew letters is used as-is; unknown labels too,
 * until the user edits the name in settings.
 */
object SpokenNames {
    private val byLabel: Map<String, String> = mapOf(
        "claude" to "קלוד",
        "gmail" to "ג'ימייל",
        "youtube" to "יוטיוב",
        "youtube music" to "יוטיוב מיוזיק",
        "instagram" to "אינסטגרם",
        "facebook" to "פייסבוק",
        "messenger" to "מסנג'ר",
        "telegram" to "טלגרם",
        "chrome" to "כרום",
        "google" to "גוגל",
        "waze" to "וייז",
        "spotify" to "ספוטיפיי",
        "messages" to "הודעות",
        "phone" to "טלפון",
        "calendar" to "יומן",
        "clock" to "שעון",
        "play store" to "פליי סטור",
        "google play store" to "פליי סטור",
        "samsung" to "סמסונג",
        "github" to "גיטהאב",
        "outlook" to "אאוטלוק",
        "netflix" to "נטפליקס",
        "bit" to "ביט",
        "paybox" to "פייבוקס",
        "chatgpt" to "צ'אט ג'י פי טי",
        "gemini" to "ג'מיני",
        "maps" to "מפות",
        "google maps" to "גוגל מפות",
        "drive" to "דרייב",
        "photos" to "תמונות",
        "contacts" to "אנשי קשר",
        "settings" to "הגדרות",
        "camera" to "מצלמה",
        "gallery" to "גלריה",
        "my files" to "הקבצים שלי",
        "galaxy store" to "גלקסי סטור",
        "samsung health" to "סמסונג הלת'",
        "tiktok" to "טיקטוק",
        "linkedin" to "לינקדאין",
        "zoom" to "זום",
        "teams" to "טימס",
        "microsoft teams" to "טימס",
        "slack" to "סלאק",
        "discord" to "דיסקורד",
        "signal" to "סיגנל",
        "amazon" to "אמזון",
        "aliexpress" to "עליאקספרס",
        "moovit" to "מוביט",
        "wolt" to "וולט",
        "gett" to "גט",
        "uber" to "אובר",
        "x" to "אקס",
        "twitter" to "טוויטר",
    )

    private val byPackage: Map<String, String> = mapOf(
        Packages.GMAIL to "ג'ימייל",
        "com.anthropic.claude" to "קלוד",
        "com.google.android.youtube" to "יוטיוב",
        "com.instagram.android" to "אינסטגרם",
        "com.facebook.katana" to "פייסבוק",
        "org.telegram.messenger" to "טלגרם",
        "com.android.chrome" to "כרום",
        "com.google.android.googlequicksearchbox" to "גוגל",
        "com.waze" to "וייז",
        "com.spotify.music" to "ספוטיפיי",
        "com.android.vending" to "פליי סטור",
        "com.github.android" to "גיטהאב",
        "com.microsoft.office.outlook" to "אאוטלוק",
        "com.netflix.mediaclient" to "נטפליקס",
        "com.bnhp.payments.paymentsapp" to "ביט",
        "com.payboxapp" to "פייבוקס",
    )

    fun hasHebrew(s: String) = s.any { it in 'א'..'ת' }

    fun default(label: String, pkg: String): String {
        val l = Text.clean(label)
        if (hasHebrew(l)) return l
        return byLabel[l.lowercase()] ?: byPackage[pkg] ?: l.ifEmpty { pkg }
    }
}
