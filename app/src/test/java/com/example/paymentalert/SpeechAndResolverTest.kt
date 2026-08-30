package com.example.paymentalert

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechAndResolverTest {

    @Test
    fun testAmountSpeechFormatterAlertPhrases() {
        // Integer amount + PhonePe
        assertEquals(
            "Payment received of rupees, five hundred via PhonePe. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("500", "PhonePe")
        )

        // Decimal amount + Google Pay
        assertEquals(
            "Payment received of rupees, five hundred and fifty paise via Google Pay. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("500.50", "Google Pay")
        )

        // Single rupee + Paytm
        assertEquals(
            "Payment received of rupees, one via Paytm. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("1", "Paytm")
        )

        // Large amount + BHIM
        assertEquals(
            "Payment received of rupees, one thousand two hundred fifty via BHIM. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("1,250", "BHIM")
        )

        // Lakh + CRED
        assertEquals(
            "Payment received of rupees, one lakh via CRED. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("100000", "CRED")
        )

        // Amount with no app
        assertEquals(
            "Payment received of rupees, five hundred. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase("500", null)
        )

        // App with no amount
        assertEquals(
            "Payment received via PhonePe. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase(null, "PhonePe")
        )

        // Neither
        assertEquals(
            "Payment received. Thank you.",
            AmountSpeechFormatter.buildAlertPhrase(null, null)
        )
    }

    @Test
    fun testPaymentAppResolverPackages() {
        assertEquals("PhonePe", PaymentAppResolver.resolve(null, "com.phonepe.app"))
        assertEquals("PhonePe", PaymentAppResolver.resolve(null, "com.phonepe.app.business"))
        assertEquals("Google Pay", PaymentAppResolver.resolve(null, "com.google.android.apps.nbu.paisa.user"))
        assertEquals("Paytm", PaymentAppResolver.resolve(null, "net.one97.paytm"))
        assertEquals("Paytm", PaymentAppResolver.resolve(null, "com.paytm.business"))
        assertEquals("BHIM", PaymentAppResolver.resolve(null, "in.org.npci.upiapp"))
        assertEquals("WhatsApp", PaymentAppResolver.resolve(null, "com.whatsapp"))
        assertEquals("Amazon Pay", PaymentAppResolver.resolve(null, "in.amazon.mShop.android.shopping"))
        assertEquals("CRED", PaymentAppResolver.resolve(null, "com.dreamplug.cred"))
        assertEquals("HDFC Bank", PaymentAppResolver.resolve(null, "com.snapwork.hdfc"))
        assertEquals("SBI", PaymentAppResolver.resolve(null, "com.sbi.upi"))
        assertEquals("ICICI Bank", PaymentAppResolver.resolve(null, "com.csam.icici.bank.imobile"))
        assertEquals("Axis Bank", PaymentAppResolver.resolve(null, "com.axis.mobile"))
        assertEquals("Kotak Bank", PaymentAppResolver.resolve(null, "com.kotak.mobile"))
    }

    @Test
    fun testPaymentAppResolverSmsDetection() {
        // SMS mentioning PhonePe
        assertEquals(
            "PhonePe",
            PaymentAppResolver.resolve(
                null,
                "com.google.android.apps.messaging",
                "Bank Alert",
                "Rs. 500 credited to your A/C by PhonePe UPI"
            )
        )

        // SMS mentioning Google Pay
        assertEquals(
            "Google Pay",
            PaymentAppResolver.resolve(
                null,
                "com.google.android.apps.messaging",
                "Alert",
                "Received Rs 250 via GPay ref 12345"
            )
        )

        // SMS mentioning HDFC
        assertEquals(
            "HDFC Bank",
            PaymentAppResolver.resolve(
                null,
                "com.samsung.android.messaging",
                "HDFCBK",
                "INR 1,000.00 credited to A/c ...0123"
            )
        )

        // Generic SMS
        assertEquals(
            "SMS",
            PaymentAppResolver.resolve(
                null,
                "com.google.android.apps.messaging",
                "Unknown",
                "Your account was credited Rs 100"
            )
        )
    }
}
