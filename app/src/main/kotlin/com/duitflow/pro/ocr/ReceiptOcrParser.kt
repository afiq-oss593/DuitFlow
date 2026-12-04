package com.duitflow.pro.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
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

    suspend fun scanUri(context: Context, uri: Uri): Result<ParsedReceipt> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val visionText = suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
            cont.invokeOnCancellation {
                runCatching { recognizer.close() }
            }
        }
        runCatching { recognizer.close() }
        parseReceiptText(visionText)
    }

    fun parseReceiptText(rawText: String): ParsedReceipt {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val merchant = extractMerchant(lines)
        val amount = extractTotalAmount(lines)
        val date = extractDate(rawText)

        return ParsedReceipt(
            merchant = merchant,
            amount = amount,
            date = date,
            rawText = rawText
        )
    }

    private fun extractMerchant(lines: List<String>): String? {
        val skipKeywords = listOf(
            "tax invoice", "official receipt", "cash bill", "receipt", "invoice",
            "welcome", "thank you", "customer copy", "merchant copy", "gst", "sst",
            "tel:", "fax:", "reg no", "co. no", "date:", "time:", "cashier", "bill no"
        )
        for (line in lines.take(8)) {
            val lower = line.lowercase(Locale.US)
            if (line.length < 3) continue
            if (skipKeywords.any { lower == it || lower.startsWith(it) }) continue
            if (line.none { it.isLetter() }) continue
            // Skip pure phone/registration lines with mostly digits
            val digitCount = line.count { it.isDigit() }
            val letterCount = line.count { it.isLetter() }
            if (digitCount > letterCount * 2) continue
            return line
                .replace(Regex("""\s{2,}"""), " ")
                .take(48)
        }
        return lines.firstOrNull { it.any(Char::isLetter) }?.take(48)
    }

    private fun extractTotalAmount(lines: List<String>): Double? {
        val amountRegex = Regex("""(?i)(?:RM|MYR|\$)?\s*([0-9]{1,3}(?:,[0-9]{3})*\.[0-9]{2}|[0-9]+\.[0-9]{2})""")
        val strongTotalKeywords = listOf("grand total", "net total", "total amount", "amount due", "total due", "jumlah besar", "jumlah", "total")
        val weakKeywords = listOf("paid", "cash", "card", "ewallet", "tng", "visa", "mastercard", "duitnow", "payment")
        val excludeLineKeywords = listOf("subtotal", "sub-total", "sub total", "total qty", "total item", "tax", "sst", "gst", "rounding", "discount", "change")

        // 1. Check lines with strong total keywords (prefer bottom-most matching total line)
        val strongCandidates = mutableListOf<Double>()
        for (i in lines.indices) {
            val lower = lines[i].lowercase(Locale.US)
            if (excludeLineKeywords.any { lower.contains(it) }) continue
            if (strongTotalKeywords.any { lower.contains(it) }) {
                val matchesOnLine = amountRegex.findAll(lines[i]).toList()
                val parsed = matchesOnLine.lastOrNull()?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                if (parsed != null && parsed > 0.0 && parsed < 100_000.0) {
                    strongCandidates.add(parsed)
                } else if (i + 1 < lines.size) {
                    // Sometimes the amount is on the next line right after "TOTAL"
                    val nextLineMatch = amountRegex.find(lines[i + 1])?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    if (nextLineMatch != null && nextLineMatch > 0.0 && nextLineMatch < 100_000.0) {
                        strongCandidates.add(nextLineMatch)
                    }
                }
            }
        }
        if (strongCandidates.isNotEmpty()) {
            return strongCandidates.last()
        }

        // 2. Check payment lines (Cash / Card / Paid)
        for (line in lines.reversed()) {
            val lower = line.lowercase(Locale.US)
            if (excludeLineKeywords.any { lower.contains(it) }) continue
            if (weakKeywords.any { lower.contains(it) }) {
                val value = amountRegex.findAll(line).lastOrNull()?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                if (value != null && value > 0.0 && value < 100_000.0) {
                    return value
                }
            }
        }

        // 3. Fallback: largest plausible monetary amount in receipt
        val allAmounts = lines.flatMap { line ->
            amountRegex.findAll(line).mapNotNull {
                it.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
            }.toList()
        }.filter { it > 0.0 && it < 100_000.0 }

        return allAmounts.maxOrNull()
    }

    private fun extractDate(rawText: String): LocalDate? {
        val isoRegex = Regex("""\b(20[2-3][0-9])[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12][0-9]|3[01])\b""")
        isoRegex.find(rawText)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { return it }
        }

        val dmyRegex = Regex("""\b(0?[1-9]|[12][0-9]|3[01])[/\-.](0?[1-9]|1[0-2])[/\-.](20[2-3][0-9]|[2-3][0-9])\b""")
        dmyRegex.find(rawText)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yrRaw = m.groupValues[3].toInt()
            val y = if (yrRaw < 100) 2000 + yrRaw else yrRaw
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { return it }
        }

        val textMonthRegex = Regex("""\b(0?[1-9]|[12][0-9]|3[01])\s+([A-Za-z]{3,9})\s+(20[2-3][0-9]|[2-3][0-9])\b""")
        textMonthRegex.find(rawText)?.let { m ->
            val day = m.groupValues[1].padStart(2, '0')
            val mon = m.groupValues[2].take(3)
            val yrRaw = m.groupValues[3]
            val yr = if (yrRaw.length == 2) "20$yrRaw" else yrRaw
            val formatter = DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern("dd MMM yyyy")
                .toFormatter(Locale.US)
            runCatching { LocalDate.parse("$day $mon $yr", formatter) }.getOrNull()?.let { return it }
        }

        return null
    }
}
