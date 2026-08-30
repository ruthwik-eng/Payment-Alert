package com.example.paymentalert

/**
 * Converts numeric amounts (like "500", "1.00", "1,250.50") into clear English spoken words
 * and constructs the spoken announcement phrase:
 * "Payment received of rupees, 500 via PhonePe. Thank you."
 */
object AmountSpeechFormatter {

    private val units = arrayOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"
    )

    private val tens = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    /**
     * Builds the complete spoken alert phrase including amount and originating app name.
     *
     * Examples:
     *   ("500", "PhonePe")     -> "Payment received of rupees, five hundred via PhonePe. Thank you."
     *   ("1", "Google Pay")    -> "Payment received of rupees, one via Google Pay. Thank you."
     *   ("500.50", "Paytm")    -> "Payment received of rupees, five hundred and fifty paise via Paytm. Thank you."
     *   ("500", null)          -> "Payment received of rupees, five hundred. Thank you."
     *   (null, "PhonePe")      -> "Payment received via PhonePe. Thank you."
     *   (null, null)           -> "Payment received. Thank you."
     */
    fun buildAlertPhrase(amountStr: String?, appName: String?): String {
        val app = appName?.trim()
        val hasApp = !app.isNullOrBlank()
        val viaSuffix = if (hasApp) " via $app. Thank you." else ". Thank you."

        if (amountStr.isNullOrBlank()) {
            return if (hasApp) "Payment received via $app. Thank you." else "Payment received. Thank you."
        }

        val clean = amountStr.replace(",", "").replace(" ", "").trim()
        val parts = clean.split(".")
        val rupees = parts[0].toLongOrNull()

        if (rupees == null) {
            return "Payment received of rupees, $clean$viaSuffix"
        }

        val paise = if (parts.size > 1) {
            parts[1].take(2).padEnd(2, '0').toIntOrNull() ?: 0
        } else {
            0
        }

        val rupeesText = convertToWords(rupees)

        val formattedAmount = if (paise > 0) {
            val paiseText = convertToWords(paise.toLong())
            "$rupeesText and $paiseText paise"
        } else {
            rupeesText
        }

        return "Payment received of rupees, $formattedAmount$viaSuffix"
    }

    /**
     * Converts numeric amount string to words with unit (e.g. "500" -> "five hundred rupees")
     */
    fun format(amountStr: String): String {
        return try {
            val clean = amountStr.replace(",", "").replace(" ", "").trim()
            val parts = clean.split(".")

            val rupees = parts[0].toLongOrNull() ?: return "$amountStr rupees"
            val paise = if (parts.size > 1) {
                val pStr = parts[1].take(2).padEnd(2, '0')
                pStr.toIntOrNull() ?: 0
            } else {
                0
            }

            val rupeesText = convertToWords(rupees)
            val rupeeUnit = if (rupees == 1L && paise == 0) "rupee" else "rupees"

            if (paise > 0) {
                val paiseText = convertToWords(paise.toLong())
                "$rupeesText $rupeeUnit and $paiseText paise"
            } else {
                "$rupeesText $rupeeUnit"
            }
        } catch (e: Exception) {
            "$amountStr rupees"
        }
    }

    private fun convertToWords(num: Long): String {
        if (num == 0L) return "zero"
        return convertHelper(num).trim()
    }

    private fun convertHelper(n: Long): String {
        return when {
            n < 0 -> "minus " + convertHelper(-n)
            n < 20 -> units[n.toInt()]
            n < 100 -> tens[(n / 10).toInt()] + if (n % 10 != 0L) " " + units[(n % 10).toInt()] else ""
            n < 1000 -> units[(n / 100).toInt()] + " hundred" + if (n % 100 != 0L) " " + convertHelper(n % 100) else ""
            n < 100000 -> convertHelper(n / 1000) + " thousand" + if (n % 1000 != 0L) " " + convertHelper(n % 1000) else ""
            n < 10000000 -> convertHelper(n / 100000) + " lakh" + if (n % 100000 != 0L) " " + convertHelper(n % 100000) else ""
            else -> convertHelper(n / 10000000) + " crore" + if (n % 10000000 != 0L) " " + convertHelper(n % 10000000) else ""
        }
    }
}
