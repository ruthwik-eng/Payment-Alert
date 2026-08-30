package com.example.paymentalert

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stores the last [MAX_ENTRIES] captured notification payloads in SharedPreferences
 * so they can be reviewed inside the app's debug log section.
 *
 * Entries are stored newest-first and serialised as a single newline-delimited string
 * to keep the implementation simple and dependency-free.
 */
object LogStore {

    private const val PREFS_NAME     = "payment_alert_log"
    private const val KEY_LOG        = "log_entries"
    private const val KEY_DEBUG      = "debug_enabled"
    private const val MAX_ENTRIES    = 50
    private const val ENTRY_SEP      = "\n---\n"          // separator between log entries
    private const val PLACEHOLDER    = "(No notifications captured yet.\n\nEnable notification access and wait for a UPI notification to appear here.)"

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    // ──────────────────────────────────────────────────────────────────────────

    /** Add a new entry to the front of the log, trimming to [MAX_ENTRIES]. */
    fun append(context: Context, packageName: String, title: String, text: String) {
        val prefs      = prefs(context)
        val existing   = prefs.getString(KEY_LOG, "") ?: ""
        val timestamp  = dateFormat.format(Date())

        val newEntry = buildString {
            appendLine("[$timestamp]")
            appendLine("pkg  : $packageName")
            appendLine("title: $title")
            append    ("text : $text")
        }

        val entries = if (existing.isBlank()) {
            mutableListOf(newEntry)
        } else {
            existing.split(ENTRY_SEP).toMutableList().also { it.add(0, newEntry) }
        }

        // Keep only the most recent MAX_ENTRIES
        val trimmed = entries.take(MAX_ENTRIES).joinToString(ENTRY_SEP)
        prefs.edit().putString(KEY_LOG, trimmed).apply()
    }

    /**
     * Logs an internal system message (TTS status, player errors, etc.) visible
     * in the debug log panel. Prefixed with [SYS] so it's distinct from notification entries.
     * Always appended regardless of the isDebugEnabled flag.
     */
    fun appendSystem(context: Context, message: String) {
        val timestamp = dateFormat.format(Date())
        val newEntry = "[SYS $timestamp]\n$message"
        val prefs = prefs(context)
        val existing = prefs.getString(KEY_LOG, "") ?: ""
        val entries = if (existing.isBlank()) mutableListOf(newEntry)
                      else existing.split(ENTRY_SEP).toMutableList().also { it.add(0, newEntry) }
        prefs.edit().putString(KEY_LOG, entries.take(MAX_ENTRIES).joinToString(ENTRY_SEP)).apply()
    }

    /**
     * Returns the full log as a human-readable string (newest entry first).
     * Returns a friendly placeholder when the log is empty.
     */
    fun read(context: Context): String {
        val raw = prefs(context).getString(KEY_LOG, "") ?: ""
        return if (raw.isBlank()) PLACEHOLDER else raw
    }

    /** Clears all stored log entries. */
    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_LOG).apply()
    }

    // ── Debug-enabled flag ────────────────────────────────────────────────────

    /** Returns true if debug logging is active (default: true). */
    fun isDebugEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEBUG, true)

    /** Enables or disables debug logging. */
    fun setDebugEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DEBUG, enabled).apply()
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
