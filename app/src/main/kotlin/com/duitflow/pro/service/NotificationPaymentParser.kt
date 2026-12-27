package com.duitflow.pro.service

import com.duitflow.pro.data.model.TransactionType
import java.util.Locale

data class ParsedNotificationTransaction(
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val subcategory: String,
    val icon: String,
    val channelLabel: String = ""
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
        Regex("""3d\s*secure|approve\s*(this\s*)?(request|transaction|login)|confirm\s*your\s*identity|secure2u\s*approval""", RegexOption.IGNORE_CASE),
        Regex("""\b(failed|declined|unsuccessful|rejected|gagal|dibatalkan|tidak\s+berjaya)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(transaksi|pembayaran|bayaran|kad|permohonan)\s+ditolak\b""", RegexOption.IGNORE_CASE)
    )

    private val hardPromoPatterns = listOf(
        Regex(
            """\b(promo|promosi|voucher|baucar|diskaun|discount|win|menang|spin|campaign|kempen|claim\s+now|tebus|up\s+to\s+(?:rm|myr)|sehingga\s+(?:rm|myr)|cashback\s+up\s+to)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    private val softPromoPatterns = listOf(
        Regex(
            """\b(cashback|pulangan\s+tunai|rewards?|ganjaran|offer|tawaran|redeem|points?|mata\s+ganjaran|up\s+to|sehingga|enjoy|nikmati)\b""",
            RegexOption.IGNORE_CASE
        )
    )

    private val confirmedExpensePattern = Regex(
        """\b(paid|payment|bayar|pembayaran|debited|debit|spent|belanja|purchase|purchased|pembelian|berjaya|successful|completed|selesai|transferred|transfer|pindahan|pemindahan|sent|dihantar|deducted|deduction|ditolak|penolakan|charged|caj|duitnow|qr|qrpay|scan\s*&\s*pay|card|kad|visa|mastercard|amex|mydebit|paywave|contactless|used|digunakan|authorised|authorized|withdrawn|withdrawal|pengeluaran|keluar|toll|tol|rfid|parking|transit|fare|checkout|order|autodebit|auto[- ]?debit|transaction|transaksi)\b""",
        RegexOption.IGNORE_CASE
    )

    private val confirmedIncomePattern = Regex(
        """\b(received|terima|diterima|credited|kredit|masuk|top\s*up|top-up|tambah\s+nilai|reload|refund|refunded|bayaran\s+balik|salary|gaji|dividend|dividen|hibah|payout|deposit)\b""",
        RegexOption.IGNORE_CASE
    )

    private val amountRegex = Regex("""(?i)(?:RM|MYR|\$|SGD|USD)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""")

    fun isOtpOrSecurityMessage(fullText: String): Boolean {
        return securityCodePatterns.any { it.containsMatchIn(fullText) }
    }

    fun isBlockedPromoMessage(fullText: String): Boolean {
        if (hardPromoPatterns.any { it.containsMatchIn(fullText) }) return true
        if (softPromoPatterns.any { it.containsMatchIn(fullText) }) {
            val hasHardReceipt = Regex(
                """\b(you\s+paid|you\s+spent|you\s+received|paid\s+(?:to|at)|payment\s+(?:of|to|at)|purchase|pembelian|bayaran|pembayaran|debited|credited|telah\s+ditolak|diterima|transferred|berjaya|successful|completed|visa|mastercard|duitnow)\b""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(fullText)
            if (!hasHardReceipt) return true
        }
        return false
    }

    fun parse(
        appName: String,
        packageName: String,
        title: String,
        body: String
    ): ParsedNotificationTransaction? {
        val combined = "$title $body".trim()
        if (combined.isBlank()) return null

        // Strictly drop ALL OTP, TAC, PIN, verification, failed/declined, and marketing/promo notifications
        if (isOtpOrSecurityMessage(combined)) return null
        if (isBlockedPromoMessage(combined)) return null

        val isIncome = confirmedIncomePattern.containsMatchIn(combined)
        val isExpense = confirmedExpensePattern.containsMatchIn(combined)
        // Also allow if the notification comes from a known/enabled finance app and contains a valid RM/MYR amount
        // without OTP or promo keywords (e.g. "MAE: RM 12.50 at Kopi Saigon" or "RM 15.00 • Visa 1234").
        val hasRmAmount = Regex("""(?i)\b(?:RM|MYR)\s*[0-9]""").containsMatchIn(combined)
        if (!isIncome && !isExpense && !hasRmAmount) return null

        val amount = amountRegex.find(combined)
            ?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.toDoubleOrNull()
            ?: return null

        if (amount <= 0.0 || amount > 500_000.0) return null

        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

        val merchant = extractMerchant(title, body, appName, type)
        val (category, subcategory, icon) = inferCategory(packageName, "$merchant $combined", type)
        val channelLabel = detectPaymentChannel(appName, packageName, combined, type)

        return ParsedNotificationTransaction(
            title = merchant,
            amount = amount,
            type = type,
            category = category,
            subcategory = subcategory,
            icon = icon,
            channelLabel = channelLabel
        )
    }

    fun detectPaymentChannel(
        appName: String,
        packageName: String,
        combinedText: String,
        type: TransactionType
    ): String {
        val pkg = packageName.lowercase(Locale.US)
        val low = combinedText.lowercase(Locale.US)
        val base = when {
            appName.isNotBlank() && !appName.contains('.') -> appName.trim()
            pkg.contains("maybank") || pkg.contains("mae") -> "MAE"
            pkg.contains("tng") -> "TNG eWallet"
            pkg.contains("cimb") -> "CIMB"
            pkg.contains("spay") || pkg.contains("samsung") -> "Samsung Pay"
            pkg.contains("walletnfcrel") || pkg.contains("google.android.apps.wallet") -> "Google Wallet"
            pkg.contains("gx") -> "GXBank"
            pkg.contains("setel") -> "Setel"
            pkg.contains("shopee") -> "ShopeePay"
            pkg.contains("boost") -> "Boost"
            pkg.contains("atome") -> "Atome"
            pkg.contains("grab") -> "GrabPay"
            else -> appName.trim().ifBlank { "Auto-Track" }
        }
        if (type == TransactionType.INCOME) return base
        val subtype = when {
            low.contains("qrpay") || low.contains("duitnow qr") || low.contains("scan & pay") ||
                Regex("""\bqr\b""").containsMatchIn(low) -> "QR"
            low.contains("debit") || low.contains("card") || low.contains("visa") ||
                low.contains("mastercard") || low.contains("paywave") || low.contains("contactless") -> "Debit"
            low.contains("duitnow transfer") || low.contains("transfer") ||
                Regex("""\bibg\b""").containsMatchIn(low) -> "Transfer"
            else -> ""
        }
        return if (subtype.isNotEmpty() && !base.endsWith(subtype, ignoreCase = true)) {
            "$base $subtype"
        } else {
            base
        }
    }

    private fun extractMerchant(
        title: String,
        body: String,
        appName: String,
        type: TransactionType
    ): String {
        val patterns = listOf(
            Regex("""(?i)\b(?:at|to|from|merchant:?|kepada|daripada|di)\s+([A-Za-z0-9][A-Za-z0-9\s&.'\-/]{1,36}?)(?=(?:\s+(?:on|via|using|with|for|ref|was|is|rm|myr|pada|melalui)|\.|,|$))"""),
            Regex("""(?i)\b(?:at|to|from|kepada|daripada)\s+([A-Za-z0-9][A-Za-z0-9\s&.'\-]{1,32})""")
        )
        for (p in patterns) {
            val found = p.find(body)?.groupValues?.getOrNull(1)?.trim()
                ?: p.find(title)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank() && found.length >= 2) {
                return found.take(40)
            }
        }
        val cleanTitle = title
            .replace(amountRegex, "")
            .replace(Regex("(?i)\\b(maybank2u|mae|cimb|octo|tng ewallet|samsung pay|payment|successful|alert)\\b"), "")
            .trim(' ', '-', ':', '|', '•')
        if (cleanTitle.isNotBlank() && !cleanTitle.equals(appName, ignoreCase = true) && cleanTitle.length in 2..40) {
            return cleanTitle
        }
        return if (type == TransactionType.INCOME) "Income" else "$appName Payment"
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
                lowerText.contains("salary") || lowerText.contains("payroll") || lowerText.contains("gaji") ->
                    Triple("Income", "Gaji", "💵")
                lowerText.contains("cashback") || lowerText.contains("interest") || lowerText.contains("dividend") || lowerText.contains("hibah") ->
                    Triple("Income", "Dividen / Cashback", "💵")
                else -> Triple("Income", "Duit Masuk", "💵")
            }
        }

        return when {
            lowerPkg.contains("setel") || lowerText.contains("petrol") || lowerText.contains("fuel") ||
                lowerText.contains("petronas") || lowerText.contains("shell") || lowerText.contains("caltex") ||
                lowerText.contains("petron") || lowerText.contains("toll") || lowerText.contains("rfid") ||
                lowerText.contains("grab") || lowerText.contains("minyak") || lowerText.contains("parking") ->
                Triple("Keperluan", "Minyak", "⛽")

            lowerText.contains("kopi") || lowerText.contains("coffee") || lowerText.contains("zus") ||
                lowerText.contains("starbucks") || lowerText.contains("kenangan") || lowerText.contains("tealive") ||
                lowerText.contains("mixue") || lowerText.contains("cendol") || lowerText.contains("boba") ||
                lowerText.contains("cafe") || lowerText.contains("minum") ->
                Triple("Kemahuan", "Minum", "☕")

            lowerText.contains("food") || lowerText.contains("makan") || lowerText.contains("restaurant") ||
                lowerText.contains("restoran") || lowerText.contains("ayam") || lowerText.contains("gepuk") ||
                lowerText.contains("subway") || lowerText.contains("nasi") || lowerText.contains("mcd") ||
                lowerText.contains("kfc") || lowerText.contains("burger") || lowerText.contains("pizza") ||
                lowerText.contains("sushi") || lowerText.contains("dimsum") || lowerText.contains("foodpanda") ||
                lowerText.contains("grabfood") || lowerText.contains("shopeefood") ->
                Triple("Kemahuan", "Makan", "🍔")

            lowerText.contains("mydin") || lowerText.contains("lotus") || lowerText.contains("jaya grocer") ||
                lowerText.contains("speedmart") || lowerText.contains("kk mart") || lowerText.contains("econsave") ||
                lowerText.contains("grocer") || lowerText.contains("dapur") ->
                Triple("Keperluan", "Barang Dapur", "🛒")

            lowerPkg.contains("shopee") || lowerPkg.contains("lazada") || lowerText.contains("shopee") || lowerText.contains("tiktok") ->
                Triple("Kemahuan", "Saja", "✨")

            lowerText.contains("bill") || lowerText.contains("bil") || lowerText.contains("tnb") ||
                lowerText.contains("unifi") || lowerText.contains("maxis") || lowerText.contains("celcom") ||
                lowerText.contains("digi") || lowerText.contains("umobile") || lowerText.contains("syabas") ||
                lowerText.contains("indah water") ->
                Triple("Keperluan", "Bil", "💡")

            lowerText.contains("klinik") || lowerText.contains("hospital") || lowerText.contains("farmasi") ||
                lowerText.contains("guardian") || lowerText.contains("watsons") || lowerText.contains("clinic") ->
                Triple("Keperluan", "Kesihatan", "💊")

            else -> Triple("Keperluan", "Makan", "🧾")
        }
    }
}
