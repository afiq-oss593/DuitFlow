package com.duitflow.pro.service

import com.duitflow.pro.data.model.TransactionType
import java.util.Locale

data class ParsedNotificationTransaction(
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val subcategory: String,
    val icon: String
)

object NotificationPaymentParser {

    private val securityCodePatterns = listOf(
        Regex("""\b(otp|tac|pin|pac|msos|cvv|cvc)\b""", RegexOption.IGNORE_CASE),
        Regex("""one[- ]?time\s*(password|passcode|pin|code)""", RegexOption.IGNORE_CASE),
        Regex("""verification\s*(code|number|pin|link)""", RegexOption.IGNORE_CASE),
        Regex("""security\s*(code|alert|pin)""", RegexOption.IGNORE_CASE),
        Regex("""auth(entication|orization)?\s*code""", RegexOption.IGNORE_CASE),
        Regex("""(login|sign[- ]?in)\s*(code|request|attempt|approval)""", RegexOption.IGNORE_CASE),
        Regex("""do\s*not\s*share|never\s*share|jangan\s*kongsi""", RegexOption.IGNORE_CASE),
        Regex("""(kod|nombor)\s*pengesahan|kata\s*laluan\s*sekali""", RegexOption.IGNORE_CASE),
        Regex("""3d\s*secure|approve\s*(this\s*)?(request|transaction|login)|confirm\s*your\s*identity""", RegexOption.IGNORE_CASE)
    )

    private val promoNoisePatterns = listOf(
        Regex("""\b(win|voucher|promo|cashback\s+up\s+to|up\s+to\s+rm|claim\s+now|limited\s+time|enjoy\s+up\s+to)\b""", RegexOption.IGNORE_CASE)
    )

    private val transactionSignalPatterns = listOf(
        Regex("""\b(paid|payment|spent|purchase|purchased|charged|debited|deducted|transferred|transfer|duitnow|qr\s*pay|scan\s*&\s*pay|checkout|order|fare|top\s*up|reload|received|credited|refund|bayaran|berjaya|diterima|ditolak)\b""", RegexOption.IGNORE_CASE)
    )

    private val incomePatterns = listOf(
        Regex("""\b(received|credited|incoming|cash\s*in|refund|refunded|diterima|masuk|transferred\s+to\s+you|you\s+received|duitnow\s+received)\b""", RegexOption.IGNORE_CASE)
    )

    private val amountRegex = Regex("""(?i)(?:RM|MYR|\$|SGD|USD)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""")

    fun isOtpOrSecurityMessage(fullText: String): Boolean {
        return securityCodePatterns.any { it.containsMatchIn(fullText) }
    }

    fun parse(
        appName: String,
        packageName: String,
        title: String,
        body: String
    ): ParsedNotificationTransaction? {
        val combined = "$title $body".trim()
        if (combined.isBlank()) return null

        // Strictly ignore ALL OTP, TAC, PIN, and verification code notifications
        if (isOtpOrSecurityMessage(combined)) return null

        // Must have an explicit payment/transaction verb
        if (transactionSignalPatterns.none { it.containsMatchIn(combined) }) return null

        // Avoid promotional notifications unless there's an explicit completed debit/credit signal
        val hasPromoNoise = promoNoisePatterns.any { it.containsMatchIn(combined) }
        val hasHardTx = Regex("""\b(you\s+paid|you\s+spent|debited|credited|payment\s+of|successful|berjaya)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(combined)
        if (hasPromoNoise && !hasHardTx) return null

        val amount = amountRegex.find(combined)
            ?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.toDoubleOrNull()
            ?: return null

        if (amount <= 0.0 || amount > 500_000.0) return null

        val type = if (incomePatterns.any { it.containsMatchIn(combined) }) {
            TransactionType.INCOME
        } else {
            TransactionType.EXPENSE
        }

        val merchant = extractMerchant(title, body, appName, type)
        val (category, subcategory, icon) = inferCategory(packageName, combined, type)

        return ParsedNotificationTransaction(
            title = merchant,
            amount = amount,
            type = type,
            category = category,
            subcategory = subcategory,
            icon = icon
        )
    }

    private fun extractMerchant(
        title: String,
        body: String,
        appName: String,
        type: TransactionType
    ): String {
        val patterns = listOf(
            Regex("""(?i)\b(?:at|to|from|merchant:?|kepada|daripada)\s+([A-Za-z0-9][A-Za-z0-9\s&.'\-/]{1,36}?)(?=\s+(?:on|via|using|with|for|ref|was|is|rm|myr|\.|,|$))"""),
            Regex("""(?i)\b(?:at|to|from)\s+([A-Za-z0-9][A-Za-z0-9\s&.'\-]{1,32})""")
        )
        for (p in patterns) {
            val found = p.find(body)?.groupValues?.getOrNull(1)?.trim()
                ?: p.find(title)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank() && found.length >= 2) {
                return found.take(40)
            }
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isNotBlank() && !cleanTitle.equals(appName, ignoreCase = true) && cleanTitle.length <= 40) {
            return cleanTitle
        }
        return if (type == TransactionType.INCOME) "$appName Received" else "$appName Payment"
    }

    private fun inferCategory(
        packageName: String,
        text: String,
        type: TransactionType
    ): Triple<String, String, String> {
        val lowerPkg = packageName.lowercase(Locale.US)
        val lowerText = text.lowercase(Locale.US)

        if (type == TransactionType.INCOME) {
            return when {
                lowerText.contains("salary") || lowerText.contains("payroll") ->
                    Triple("Salary", "Monthly Pay", "payments")
                lowerText.contains("cashback") || lowerText.contains("interest") || lowerText.contains("dividend") ->
                    Triple("Dividends & Returns", "Cashback", "savings")
                else -> Triple("Freelance", "Transfer In", "work")
            }
        }

        return when {
            lowerPkg.contains("setel") || lowerText.contains("petrol") || lowerText.contains("fuel") ||
                lowerText.contains("petronas") || lowerText.contains("shell") || lowerText.contains("toll") ||
                lowerText.contains("rfid") || lowerText.contains("grab") ->
                Triple("Transport", "Auto-Track", "directions_car")

            lowerPkg.contains("shopee") || lowerPkg.contains("lazada") || lowerText.contains("shopee") ->
                Triple("Shopping", "Online", "shopping_bag")

            lowerText.contains("food") || lowerText.contains("cafe") || lowerText.contains("coffee") ||
                lowerText.contains("kopi") || lowerText.contains("restaurant") || lowerText.contains("starbucks") ||
                lowerText.contains("mcd") || lowerText.contains("kfc") || lowerText.contains("zus") ->
                Triple("Food & Dining", "Dining", "restaurant")

            lowerText.contains("bill") || lowerText.contains("tnb") || lowerText.contains("unifi") ||
                lowerText.contains("maxis") || lowerText.contains("celcom") || lowerText.contains("digi") ->
                Triple("Bills & Utilities", "Utilities", "receipt_long")

            else -> Triple("Food & Dining", "Auto-Track", "receipt")
        }
    }
}
