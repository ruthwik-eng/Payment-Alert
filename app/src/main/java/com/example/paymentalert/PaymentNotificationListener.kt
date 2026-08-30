package com.example.paymentalert

import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class PaymentNotificationListener : NotificationListenerService() {

    companion object {
        private const val TAG = "PaymentNotifListener"

        // Multi-pattern amount regexes to catch amounts regardless of symbol placement
        private val AMOUNT_PATTERNS = listOf(
            // Matches ₹500, Rs. 500, Rs 500, INR 500, ₹ 1.00
            Regex("""(?:₹|Rs\.?|INR)\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
            // Matches 500/-, 500 rs, 500 rupees, 500 INR
            Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s?(?:₹|Rs\.?|INR|rupees|rs|/-)""", RegexOption.IGNORE_CASE),
            // Matches "sent 50 to", "received 500 from", "credited 100"
            Regex("""(?:sent|credited|received|deposited|paid)\s+(?:for\s+|of\s+|with\s+)?(?:₹|Rs\.?|INR)?\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        )

        // Set of notification keys / content signatures that have already been spoken.
        // Prevents re-speaking unremoved notifications sitting in the notification center.
        private val processedNotificationKeys = java.util.Collections.synchronizedSet(
            object : LinkedHashSet<String>() {
                override fun add(element: String): Boolean {
                    if (size > 150) {
                        val iterator = iterator()
                        if (iterator.hasNext()) {
                            iterator.next()
                            iterator.remove()
                        }
                    }
                    return super.add(element)
                }
            }
        )
    }

    /**
     * Known payment/banking/messaging packages.
     */
    private val knownPaymentApps = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                         // PhonePe
        "com.phonepe.app.business",                // PhonePe Business
        "net.one97.paytm",                          // Paytm
        "com.paytm.business",                      // Paytm Business
        "in.org.npci.upiapp",                      // BHIM UPI
        "com.whatsapp",                            // WhatsApp Pay
        "com.truecaller",                          // Truecaller (SMS)
        "com.google.android.apps.messaging",       // Google Messages
        "com.samsung.android.messaging",           // Samsung Messages
        "com.android.mms",                         // Default SMS
        "com.miui.sms",                            // Xiaomi SMS
        "com.coloros.mms",                         // Oppo/Realme SMS
        "com.oneplus.mms",                         // OnePlus SMS
        "com.vivo.mms"                             // Vivo SMS
    )

    private val incomingKeywords = listOf(
        "to you",
        "to your",
        "sent you",
        "received",
        "credited",
        "credit of",
        "deposited",
        "money received",
        "payment received"
    )

    private val outgoingKeywords = listOf(
        "you sent",
        "you've sent",
        "you paid",
        "you've paid",
        "paid to",
        "debited",
        "debit of",
        "debited for",
        "withdrawn",
        "transfer to",
        "otp",
        "verification code",
        "request from"
    )

    private val definiteReceivedTitles = listOf(
        "money received",
        "amount received",
        "cash received",
        "payment received",
        "credited",
        "received"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected successfully")
        LogStore.appendSystem(applicationContext, "Listener CONNECTED: Service is actively listening to all notifications")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "Notification listener disconnected! Attempting rebind...")
        LogStore.appendSystem(applicationContext, "Listener DISCONNECTED: Rebinding...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            requestRebind(ComponentName(this, PaymentNotificationListener::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return

        val pkg = sbn.packageName ?: return

        // Ignore our own app's notifications
        if (pkg == packageName) return

        val extras = sbn.notification?.extras ?: return

        // Extract title from all potential extra keys
        val title = extras.getCharSequence("android.title")?.toString()
            ?: extras.getCharSequence("android.title.big")?.toString()
            ?: ""

        // Extract body text from all potential styles (standard, bigText, textLines, subText, ticker)
        val standardText = extras.getCharSequence("android.text")?.toString() ?: ""
        val bigText = extras.getCharSequence("android.bigText")?.toString() ?: ""
        val subText = extras.getCharSequence("android.subText")?.toString() ?: ""
        val textLines = extras.getCharSequenceArray("android.textLines")?.joinToString(" ") ?: ""
        val ticker = sbn.notification?.tickerText?.toString() ?: ""

        val combinedText = listOf(standardText, bigText, subText, textLines, ticker)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

        val fullContent = "$title $combinedText".lowercase()
        val titleLower = title.lowercase()

        // Filter: Check if package is a payment/banking app OR content has payment/credit terms
        val isKnownApp = pkg in knownPaymentApps || pkg.contains("bank") || pkg.contains("upi") || pkg.contains("pay") || pkg.contains("mms") || pkg.contains("sms") || pkg.contains("message")
        val hasPaymentKeywords = incomingKeywords.any { fullContent.contains(it) } || fullContent.contains("₹") || fullContent.contains("rs.") || fullContent.contains("inr")

        if (!isKnownApp && !hasPaymentKeywords) return

        // Must match at least one incoming phrase (e.g. "to you", "to your", "sent you", "received", "credited")
        val isIncoming = incomingKeywords.any { fullContent.contains(it) }
        if (!isIncoming) return

        // Check if there is explicit confirmation of incoming credit
        val hasExplicitIncomingTarget = fullContent.contains("to you") ||
                fullContent.contains("to your") ||
                fullContent.contains("sent you") ||
                definiteReceivedTitles.any { titleLower.contains(it) }

        if (hasExplicitIncomingTarget) {
            // It explicitly mentions "to you" / "to your" (e.g. PhonePe "Bava Jio sent ₹5 to you.")
            // Only ignore if it is an explicit outgoing action like "you sent" or "debited"
            if (fullContent.contains("you sent") || fullContent.contains("you paid") || fullContent.contains("debited for") || fullContent.contains("otp")) {
                return
            }
        } else {
            // General incoming keyword without explicit "to you" (e.g. SMS) — apply full outgoing filter
            val isOutgoing = outgoingKeywords.any { fullContent.contains(it) }
            if (isOutgoing) return
        }

        // Persistent Key Deduplication:
        // When a notification remains in the notification center, Android periodically updates it.
        // We use sbn.key (plus content signature) to guarantee each payment notification is spoken ONLY ONCE.
        val notifKey = sbn.key ?: "$pkg|$title|$combinedText"
        val contentSignature = "$pkg|$title|$combinedText"

        if (processedNotificationKeys.contains(notifKey) || processedNotificationKeys.contains(contentSignature)) {
            Log.d(TAG, "Notification already processed and spoken — skipping repeat playback: $notifKey")
            return
        }

        // Mark as processed so it will never repeat as long as it stays in the notification center
        processedNotificationKeys.add(notifKey)
        processedNotificationKeys.add(contentSignature)

        // --- Debug logging (stored in LogStore for display in the UI) ---
        if (LogStore.isDebugEnabled(applicationContext)) {
            Log.d(TAG, "pkg=$pkg title=$title text=$combinedText")
            LogStore.append(applicationContext, pkg, title, combinedText)
        }

        // Extract amount using multi-pattern match
        val originalFull = "$title $combinedText"
        var extractedAmount: String? = null
        for (pattern in AMOUNT_PATTERNS) {
            val match = pattern.find(originalFull)
            if (match != null) {
                extractedAmount = match.groupValues.getOrNull(1)
                if (!extractedAmount.isNullOrBlank()) break
            }
        }

        // Resolve the originating payment app name (e.g. "PhonePe", "Google Pay", "Paytm")
        val appName = PaymentAppResolver.resolve(applicationContext, pkg, title, combinedText)

        // Build the spoken announcement (e.g. "Payment received of rupees five hundred via PhonePe.")
        val phrase = AmountSpeechFormatter.buildAlertPhrase(extractedAmount, appName)

        LogStore.appendSystem(applicationContext, "Notification Trigger ($pkg): App=$appName, Speaking \"$phrase\"")
        PaymentSoundPlayer.play(applicationContext, phrase)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // When the user explicitly swipes away the notification from notification center,
        // clean up key.
        sbn?.key?.let { key ->
            processedNotificationKeys.remove(key)
        }
    }
}
