package com.example.paymentalert

import android.content.Context
import android.content.pm.PackageManager

/**
 * Resolves the user-friendly spoken name of the payment app or banking source
 * (e.g. "PhonePe", "Google Pay", "Paytm", "BHIM", "HDFC Bank", "SBI").
 */
object PaymentAppResolver {

    private val packageToAppName = mapOf(
        // PhonePe
        "com.phonepe.app" to "PhonePe",
        "com.phonepe.app.business" to "PhonePe",

        // Google Pay
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.google.android.apps.walletnfcrel" to "Google Pay",

        // Paytm
        "net.one97.paytm" to "Paytm",
        "com.paytm.business" to "Paytm",

        // NPCI / BHIM
        "in.org.npci.upiapp" to "BHIM",

        // WhatsApp
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp",

        // Amazon Pay
        "in.amazon.mShop.android.shopping" to "Amazon Pay",

        // CRED
        "com.dreamplug.cred" to "CRED",
        "com.cred.club" to "CRED",

        // Other UPI / Wallets
        "com.freecharge.android" to "Freecharge",
        "com.mobikwik_new" to "MobiKwik",
        "com.fi.money" to "Fi Money",
        "money.jupiter" to "Jupiter",

        // Banks
        "com.sbi.upi" to "SBI",
        "com.sbi.lotusintouch" to "SBI",
        "com.statebankofindia" to "SBI",
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.hdfcbank.payzapp" to "HDFC Bank",
        "com.hdfcbank.mbanking" to "HDFC Bank",
        "com.csam.icici.bank.imobile" to "ICICI Bank",
        "com.icicibank.imobile" to "ICICI Bank",
        "com.axis.mobile" to "Axis Bank",
        "com.axis.upi" to "Axis Bank",
        "com.kotak.mobile" to "Kotak Bank",
        "com.msf.kbank.mobile" to "Kotak Bank",
        "com.pnb.pnbone" to "PNB",
        "com.canarabank.ai1" to "Canara Bank",
        "com.bankofbaroda.upi" to "Bank of Baroda",
        "com.bob.mconnect" to "Bank of Baroda",
        "com.infrasofttech.uboi" to "Union Bank",
        "com.indusind.mobile" to "IndusInd Bank",
        "com.aubank.au0101" to "AU Small Finance Bank"
    )

    private val smsPackages = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.truecaller",
        "com.miui.sms",
        "com.coloros.mms",
        "com.oneplus.mms",
        "com.vivo.mms"
    )

    private val keywordToSource = listOf(
        Regex("""(?:phonepe|phone\s*pe)""", RegexOption.IGNORE_CASE) to "PhonePe",
        Regex("""(?:google\s*pay|gpay)""", RegexOption.IGNORE_CASE) to "Google Pay",
        Regex("""paytm""", RegexOption.IGNORE_CASE) to "Paytm",
        Regex("""\bbhim\b""", RegexOption.IGNORE_CASE) to "BHIM",
        Regex("""amazon\s*pay""", RegexOption.IGNORE_CASE) to "Amazon Pay",
        Regex("""\bcred\b""", RegexOption.IGNORE_CASE) to "CRED",
        Regex("""whatsapp""", RegexOption.IGNORE_CASE) to "WhatsApp",
        Regex("""hdfc""", RegexOption.IGNORE_CASE) to "HDFC Bank",
        Regex("""(?:sbi|state\s*bank)""", RegexOption.IGNORE_CASE) to "SBI",
        Regex("""icici""", RegexOption.IGNORE_CASE) to "ICICI Bank",
        Regex("""axis""", RegexOption.IGNORE_CASE) to "Axis Bank",
        Regex("""kotak""", RegexOption.IGNORE_CASE) to "Kotak Bank",
        Regex("""pnb""", RegexOption.IGNORE_CASE) to "PNB",
        Regex("""canara""", RegexOption.IGNORE_CASE) to "Canara Bank",
        Regex("""(?:bank\s*of\s*baroda|baroda|\bbob\b)""", RegexOption.IGNORE_CASE) to "Bank of Baroda",
        Regex("""union\s*bank""", RegexOption.IGNORE_CASE) to "Union Bank",
        Regex("""indusind""", RegexOption.IGNORE_CASE) to "IndusInd Bank",
        Regex("""\bupi\b""", RegexOption.IGNORE_CASE) to "UPI"
    )

    /**
     * Resolves the app/source name from the package name and notification content.
     */
    fun resolve(context: Context?, packageName: String, title: String = "", body: String = ""): String? {
        // 1. Direct package map match
        packageToAppName[packageName]?.let { return it }

        val isSmsApp = packageName in smsPackages ||
                packageName.contains("sms") ||
                packageName.contains("mms") ||
                packageName.contains("message")

        val combined = "$title $body"

        // 2. If it is an SMS/messaging app, inspect content to find the specific bank or UPI app
        if (isSmsApp) {
            for ((regex, name) in keywordToSource) {
                if (regex.containsMatchIn(combined)) {
                    return name
                }
            }
            return "SMS"
        }

        // 3. Check keywords in content for other non-standard payment apps
        for ((regex, name) in keywordToSource) {
            if (regex.containsMatchIn(combined)) {
                return name
            }
        }

        // 4. Fallback: Query PackageManager application label if available
        if (context != null) {
            try {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                if (label.isNotBlank() && label != packageName) {
                    return label
                }
            } catch (_: PackageManager.NameNotFoundException) {
                // Ignore
            } catch (_: Exception) {
                // Ignore
            }
        }

        return null
    }
}
