package com.duitflow.pro.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ParsedReceipt(
    val merchant: String?,
    val amount: Double?,
    val date: LocalDate?,
    val rawText: String
)

object ReceiptOcrParser {

    private val ignoreTitleKeywords = listOf(
        "claim shop", "voucher", "free returns", "change of mind", "100% authentic",
        "order number", "sst included", "where applicable", "approved", "status",
        "date:", "card name", "amount:", "total:", "subtotal", "tax", "sst",
        "receipt", "invoice", "tax invoice", "thank you", "terima kasih",
        "maybank", "visa", "mastercard", "debit", "credit", "payment", "paid",
        "mall", "lalai", "default"
    )

    suspend fun scanUri(context: Context, uri: Uri): Result<ParsedReceipt> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val visionText = suspendCancellableCoroutine<Text> { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { e ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }
        parseVisionText(visionText)
    }

    private fun parseVisionText(visionText: Text): ParsedReceipt {
        val raw = visionText.text
        val allLines = visionText.textBlocks.flatMap { it.lines }

        // 1. Cari Title Pintar:
        //    - Keutamaan A: Nama produk e-dagang (TikTok Shop / Shopee, cth: "AFNAN Turathi Blue Eau De Parfum 90...")
        //    - Keutamaan B: Teks dengan ketinggian boundingBox paling besar (Samsung Pay, cth: "KOPI SAIGON-K.KETIL")
        val candidateLines = allLines.mapNotNull { line ->
            val txt = line.text.trim()
            val lower = txt.lowercase(Locale.US)
            val box = line.boundingBox
            val height = box?.height() ?: 0

            val isPriceOrDate = lower.startsWith("rm") || lower.startsWith("myr") ||
                Regex("^\\d+[.,]\\d{2}$").matches(txt) ||
                Regex("^\\d{1,2}/\\d{1,2}/\\d{2,4}.*").matches(txt) ||
                Regex("^x\\d+$").matches(lower)

            val isIgnored = txt.length < 3 ||
                isPriceOrDate ||
                ignoreTitleKeywords.any { kw -> lower.contains(kw) }

            if (isIgnored) null else Triple(txt, height, box?.top ?: Int.MAX_VALUE)
        }

        // Kesan nama produk panjang (seperti dalam TikTok Shop / Shopee)
        val productTitle = candidateLines.firstOrNull { (txt, _, _) ->
            txt.length >= 16 && (
                txt.contains("ml", ignoreCase = true) ||
                txt.contains("parfum", ignoreCase = true) ||
                txt.contains("perfume", ignoreCase = true) ||
                txt.contains("pro", ignoreCase = true) ||
                txt.contains("pack", ignoreCase = true) ||
                txt.endsWith("...") ||
                txt.split(" ").size >= 4
            )
        }?.first

        // Jika bukan tangkapan skrin produk e-dagang, ambil teks dengan saiz fon paling besar (Samsung Pay / Resit)
        val largestFontTitle = candidateLines
            .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenBy { it.third })
            .firstOrNull()?.first

        val detectedTitle = productTitle ?: largestFontTitle

        // 2. Cari Jumlah RM (Utamakan baris "Total:" / "Amount:" dan abaikan baucar "off")
        val detectedAmount = extractBestAmount(raw)

        // 3. Cari Tarikh (dd/MM/yyyy atau yyyy-MM-dd)
        val detectedDate = extractDate(raw)

        return ParsedReceipt(
            merchant = detectedTitle,
            amount = detectedAmount,
            date = detectedDate,
            rawText = raw
        )
    }

    fun parseReceiptText(raw: String): ParsedReceipt {
        val candidateLines = raw.lines().map { it.trim() }.filter { txt ->
            val lower = txt.lowercase(Locale.US)
            val isPriceOrDate = lower.startsWith("rm") || lower.startsWith("myr") ||
                Regex("^\\d+[.,]\\d{2}$").matches(txt) ||
                Regex("^\\d{1,2}/\\d{1,2}/\\d{2,4}.*").matches(txt) ||
                Regex("^x\\d+$").matches(lower)
            txt.length >= 3 && !isPriceOrDate && ignoreTitleKeywords.none { kw -> lower.contains(kw) }
        }
        return ParsedReceipt(
            merchant = candidateLines.firstOrNull(),
            amount = extractBestAmount(raw),
            date = extractDate(raw),
            rawText = raw
        )
    }

    private fun extractBestAmount(raw: String): Double? {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val amountRegex = Regex("(?:MYR|RM)\\s*([0-9]{1,6}(?:,[0-9]{3})*(?:\\.[0-9]{2})?)|([0-9]{1,6}(?:,[0-9]{3})*\\.[0-9]{2})", RegexOption.IGNORE_CASE)

        // Utamakan baris yang ada perkataan Total atau Amount
        for (line in lines.asReversed()) {
            val lower = line.lowercase(Locale.US)
            if (lower.contains("off") || lower.contains("voucher") || lower.contains("save")) continue
            if (lower.contains("total") || lower.contains("amount") || lower.contains("jumlah") || lower.contains("bayar")) {
                val match = amountRegex.find(line)
                val numStr = (match?.groups?.get(1)?.value ?: match?.groups?.get(2)?.value)?.replace(",", "")
                val valDouble = numStr?.toDoubleOrNull()
                if (valDouble != null && valDouble > 0.0) return valDouble
            }
        }

        // Jika tiada label Total/Amount, ambil nilai terbesar yang bukan diskaun/baucar
        val allNumbers = lines.filterNot { l ->
            val low = l.lowercase(Locale.US)
            low.contains("off") || low.contains("voucher") || low.contains("min. spend")
        }.flatMap { line ->
            amountRegex.findAll(line).mapNotNull { m ->
                (m.groups[1]?.value ?: m.groups[2]?.value)?.replace(",", "")?.toDoubleOrNull()
            }
        }.filter { it > 0.0 }

        return allNumbers.maxOrNull()
    }

    private fun extractDate(raw: String): LocalDate? {
        val slashMatch = Regex("(\\d{1,2})/(\\d{1,2})/(20\\d{2})").find(raw)
        if (slashMatch != null) {
            val d = slashMatch.groupValues[1].toIntOrNull() ?: return null
            val m = slashMatch.groupValues[2].toIntOrNull() ?: return null
            val y = slashMatch.groupValues[3].toIntOrNull() ?: return null
            return runCatching { LocalDate.of(y, m, d) }.getOrNull()
        }
        val isoMatch = Regex("(20\\d{2})-(\\d{2})-(\\d{2})").find(raw)
        if (isoMatch != null) {
            return runCatching { LocalDate.parse(isoMatch.value, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }
        return null
    }
}
