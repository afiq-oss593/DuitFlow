package com.duitflow.pro

import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ocr.ReceiptOcrParser
import com.duitflow.pro.service.NotificationPaymentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class Phase2ParsersTest {

    @Test
    fun `receipt ocr parses merchant total and date`() {
        val sampleReceipt = """
            TAX INVOICE
            ZUS COFFEE SDN BHD
            Date: 05/12/2026 10:14 AM
            Iced Spanish Latte   RM 11.90
            Butter Croissant     RM 7.00
            Subtotal             RM 18.90
            Total                RM 18.90
            Paid via DuitNow QR
        """.trimIndent()

        val parsed = ReceiptOcrParser.parseReceiptText(sampleReceipt)
        assertEquals("ZUS COFFEE SDN BHD", parsed.merchant)
        assertEquals(18.90, parsed.amount!!, 0.001)
        assertEquals(LocalDate.of(2026, 12, 5), parsed.date)
    }

    @Test
    fun `notification parser strictly ignores OTP TAC PIN and verification codes`() {
        val otpMsg = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "Maybank2u",
            body = "RM0.00 Maybank TAC is 849201 for your transaction of RM 120.00. Do not share."
        )
        assertNull(otpMsg)

        val pinMsg = NotificationPaymentParser.parse(
            appName = "TNG eWallet",
            packageName = "my.com.tngdigital.ewallet",
            title = "Security Alert",
            body = "Your 6-digit PIN verification code is 392014."
        )
        assertNull(pinMsg)

        val otpSimple = NotificationPaymentParser.parse(
            appName = "CIMB OCTO",
            packageName = "com.cimbmalaysia.octo",
            title = "OTP Notice",
            body = "Your OTP is 551290 for RM 45.00 purchase"
        )
        assertNull(otpSimple)
    }

    @Test
    fun `notification parser extracts expense and income transactions`() {
        val expense = NotificationPaymentParser.parse(
            appName = "TNG eWallet",
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            body = "You paid RM 14.50 at Village Park Nasi Lemak via DuitNow QR."
        )
        assertNotNull(expense)
        assertEquals(TransactionType.EXPENSE, expense!!.type)
        assertEquals(14.50, expense.amount, 0.001)
        assertEquals("Village Park Nasi Lemak", expense.title)

        val income = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "DuitNow Received",
            body = "You received RM 250.00 from Ahmad Daniel via DuitNow."
        )
        assertNotNull(income)
        assertEquals(TransactionType.INCOME, income!!.type)
        assertEquals(250.00, income.amount, 0.001)
    }

    @Test
    fun `notification parser detects MAE Debit, MAE QR, and MAE Income channels`() {
        val maeDebit = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "MAE Debit",
            body = "RM 67.50 at AYAM GEPUK TOP G"
        )
        assertNotNull(maeDebit)
        assertEquals(TransactionType.EXPENSE, maeDebit!!.type)
        assertEquals(67.50, maeDebit.amount, 0.001)
        assertEquals("MAE Debit", maeDebit.channelLabel)

        val maeQr = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "DuitNow QR",
            body = "RM 10.50 paid to Subway"
        )
        assertNotNull(maeQr)
        assertEquals(TransactionType.EXPENSE, maeQr!!.type)
        assertEquals(10.50, maeQr.amount, 0.001)
        assertEquals("MAE QR", maeQr.channelLabel)
    }

    @Test
    fun `notification parser blocks promos and supports universal enabled apps`() {
        val promo = NotificationPaymentParser.parse(
            appName = "ShopeePay",
            packageName = "com.shopee.my",
            title = "Cashback Promo!",
            body = "You paid RM 15.00? Enjoy up to RM 10 cashback voucher today!"
        )
        assertNull(promo)

        val failed = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "Payment Failed",
            body = "Your payment of RM 30.00 was unsuccessful."
        )
        assertNull(failed)

        val universalBnpl = NotificationPaymentParser.parse(
            appName = "Atome",
            packageName = "my.atome.app",
            title = "Bayaran Berjaya",
            body = "Pembayaran RM 45.90 kepada Uniqlo Malaysia telah berjaya."
        )
        assertNotNull(universalBnpl)
        assertEquals(TransactionType.EXPENSE, universalBnpl!!.type)
        assertEquals(45.90, universalBnpl.amount, 0.001)
        assertEquals("Atome", universalBnpl.channelLabel)

        val malayDeducted = NotificationPaymentParser.parse(
            appName = "MAE",
            packageName = "com.maybank2u.life",
            title = "MAE",
            body = "RM 12.50 telah ditolak daripada akaun anda untuk DuitNow QR kepada Kedai Kopi."
        )
        assertNotNull(malayDeducted)
        assertEquals(TransactionType.EXPENSE, malayDeducted!!.type)
        assertEquals(12.50, malayDeducted.amount, 0.001)
        assertEquals("MAE QR", malayDeducted.channelLabel)

        val receiptWithPointsFooter = NotificationPaymentParser.parse(
            appName = "TNG eWallet",
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            body = "You paid RM 18.00 at Starbucks. Earn 18 points!"
        )
        assertNotNull(receiptWithPointsFooter)
        assertEquals(18.00, receiptWithPointsFooter!!.amount, 0.001)

        val googleWalletTap = NotificationPaymentParser.parse(
            appName = "Google Wallet",
            packageName = "com.google.android.apps.walletnfcrel",
            title = "SUBWAY",
            body = "RM 15.90 • Visa •••• 1234"
        )
        assertNotNull(googleWalletTap)
        assertEquals(TransactionType.EXPENSE, googleWalletTap!!.type)
        assertEquals(15.90, googleWalletTap.amount, 0.001)
        assertEquals("Google Wallet Debit", googleWalletTap.channelLabel)
    }
}
