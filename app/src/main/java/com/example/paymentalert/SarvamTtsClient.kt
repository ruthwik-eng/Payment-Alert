package com.example.paymentalert

import android.content.Context
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Thin HTTP client for the Sarvam AI text-to-speech endpoint.
 *
 * ── Voice options ────────────────────────────────────────────────────────────
 * Male   : shubh (default), aditya, rahul, rohan
 * Female : ritu, priya, neha, pooja
 *
 * ── Language codes (target_language_code) ───────────────────────────────────
 * en-IN  English (Indian accent) — default
 * hi-IN  Hindi
 * ta-IN  Tamil   bn-IN  Bengali   te-IN  Telugu   mr-IN  Marathi
 * gu-IN  Gujarati   kn-IN  Kannada   ml-IN  Malayalam   od-IN  Odia
 *
 * Full voice + language list: https://docs.sarvam.ai/api-reference/text-to-speech
 * ─────────────────────────────────────────────────────────────────────────────
 */
object SarvamTtsClient {

    private const val TAG = "SarvamTtsClient"
    private const val ENDPOINT = "https://api.sarvam.ai/text-to-speech"
    private const val TIMEOUT_MS = 10_000

    /**
     * Calls the Sarvam TTS API synchronously and returns raw WAV bytes,
     * or null on any failure (network error, bad API key, malformed response).
     *
     * Must be called from a background thread — this performs blocking I/O.
     * All failures are written to [LogStore] so they're visible in the app's
     * debug log without needing a USB-connected PC.
     */
    fun synthesize(context: Context, text: String): ByteArray? {
        if (BuildConfig.SARVAM_API_KEY.isBlank()) {
            val msg = "TTS SKIP: SARVAM_API_KEY is empty — rebuild after adding key to local.properties"
            Log.w(TAG, msg)
            LogStore.appendSystem(context, msg)
            return null
        }

        return try {
            Log.d(TAG, "TTS request: \"$text\"")
            LogStore.appendSystem(context, "TTS → sending request for: \"$text\"")

            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("api-subscription-key", BuildConfig.SARVAM_API_KEY)
            }

            val body = JSONObject().apply {
                put("text", text)
                put("target_language_code", "en-IN")
                put("model", "bulbul:v3")
                put("speaker", "ritu")
                put("pace", 1.25)
            }.toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

            val responseCode = conn.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                // Read error body for diagnosis
                val errBody = runCatching {
                    conn.errorStream?.bufferedReader()?.readText() ?: "(no error body)"
                }.getOrDefault("(could not read error body)")
                val msg = "TTS ERROR: HTTP $responseCode — $errBody"
                Log.e(TAG, msg)
                LogStore.appendSystem(context, msg)
                conn.disconnect()
                return null
            }

            val responseJson = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            Log.d(TAG, "TTS response received (${responseJson.length} chars)")

            // Parse the response.
            // The Sarvam API returns one of two shapes depending on version:
            //   Shape A (array of strings):  {"audios": ["<base64>", ...]}
            //   Shape B (array of objects):  {"audios": [{"audio_data": "<base64>"}, ...]}
            val root = JSONObject(responseJson)
            val audios = root.getJSONArray("audios")

            if (audios.length() == 0) {
                val msg = "TTS ERROR: 'audios' array is empty in response"
                Log.e(TAG, msg)
                LogStore.appendSystem(context, msg)
                return null
            }

            val base64Audio: String = when (val first = audios.get(0)) {
                is String     -> first                          // Shape A
                is JSONObject -> first.getString("audio_data") // Shape B
                else -> {
                    val msg = "TTS ERROR: unexpected audios[0] type: ${first::class.java.simpleName}"
                    Log.e(TAG, msg)
                    LogStore.appendSystem(context, msg)
                    return null
                }
            }

            val wavBytes = Base64.decode(base64Audio, Base64.DEFAULT)
            LogStore.appendSystem(context, "TTS OK: received ${wavBytes.size} bytes of WAV audio")
            wavBytes

        } catch (e: Exception) {
            val msg = "TTS EXCEPTION: ${e::class.java.simpleName}: ${e.message}"
            Log.e(TAG, msg)
            LogStore.appendSystem(context, msg)
            null
        }
    }
}
