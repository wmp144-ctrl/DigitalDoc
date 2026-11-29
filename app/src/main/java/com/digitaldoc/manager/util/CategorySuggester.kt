package com.digitaldoc.manager.util

object CategorySuggester {
    private data class Rule(val presetKey: String, val keywords: List<String>)

    private val rules = listOf(
        Rule(
            "ids",
            listOf(
                "passport", "national id", "birth certificate", "driver", "identity card",
                "شناسنامه", "کارت ملی", "گذرنامه", "پاسپورت", "گواهینامه", "مدرک هویتی", "کد ملی"
            )
        ),
        Rule(
            "contracts",
            listOf(
                "contract", "agreement", "lease", "nda", "employment letter",
                "قرارداد", "پیمان", "تعهد", "اجاره‌نامه", "تفاهم‌نامه", "الحاقیه"
            )
        ),
        Rule(
            "invoices",
            listOf(
                "invoice", "receipt", "bill", "payment", "purchase order",
                "فاکتور", "صورت‌حساب", "صورتحساب", "رسید", "قبض", "پرداخت", "سفارش خرید"
            )
        ),
        Rule(
            "medical",
            listOf(
                "medical", "prescription", "laboratory", "hospital", "doctor", "insurance",
                "پزشکی", "نسخه", "آزمایش", "بیمارستان", "دارو", "سلامت", "بیمه درمان"
            )
        ),
        Rule(
            "reports",
            listOf(
                "report", "statement", "analysis", "balance sheet", "financial",
                "گزارش", "صورت‌وضعیت", "تحلیل", "ترازنامه", "مالی"
            )
        )
    )

    fun suggest(fileName: String, text: String?): String? {
        val haystack = (fileName + "\n" + (text?.take(30_000) ?: "")).lowercase()
        var bestKey: String? = null
        var bestScore = 0
        rules.forEach { rule ->
            var score = 0
            rule.keywords.forEach { keyword ->
                var index = haystack.indexOf(keyword)
                var occurrences = 0
                while (index >= 0 && occurrences < 5) {
                    score++
                    occurrences++
                    index = haystack.indexOf(keyword, index + keyword.length)
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestKey = rule.presetKey
            }
        }
        return if (bestScore > 0) bestKey else null
    }
}
