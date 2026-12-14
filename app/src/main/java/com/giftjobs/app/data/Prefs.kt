package com.giftjobs.app.data

import android.content.Context
import org.json.JSONArray

/** Small settings store: saved jobs, jobs already seen, alert preferences. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("gift_jobs", Context.MODE_PRIVATE)

    var disclaimerAccepted: Boolean
        get() = sp.getBoolean("disclaimer", false)
        set(v) = sp.edit().putBoolean("disclaimer", v).apply()

    var alertsEnabled: Boolean
        get() = sp.getBoolean("alerts", true)
        set(v) = sp.edit().putBoolean("alerts", v).apply()

    var alertPrivate: Boolean
        get() = sp.getBoolean("alert_private", true)
        set(v) = sp.edit().putBoolean("alert_private", v).apply()

    var alertGovt: Boolean
        get() = sp.getBoolean("alert_govt", true)
        set(v) = sp.edit().putBoolean("alert_govt", v).apply()

    var alertGiftOnly: Boolean
        get() = sp.getBoolean("alert_gift_only", false)
        set(v) = sp.edit().putBoolean("alert_gift_only", v).apply()

    /** IDs of jobs the user has already seen in the app (for "NEW" badges). */
    var seenIds: Set<String>
        get() = sp.getStringSet("seen", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("seen", v.toHashSet()).apply()
    val hasSeenList: Boolean get() = sp.contains("seen")

    /** IDs of jobs already announced (or shown in the app), so nobody gets alerted twice. */
    var alertedIds: Set<String>
        get() = sp.getStringSet("alerted", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("alerted", v.toHashSet()).apply()
    val hasAlertedList: Boolean get() = sp.contains("alerted")

    fun savedJobs(): List<Job> {
        val arr = runCatching { JSONArray(sp.getString("saved", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(Job::fromJson) }
    }

    fun toggleSaved(job: Job): Boolean {
        val list = savedJobs().toMutableList()
        val nowSaved = list.none { it.id == job.id }
        if (nowSaved) list.add(0, job) else list.removeAll { it.id == job.id }
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        sp.edit().putString("saved", arr.toString()).apply()
        return nowSaved
    }

    /** Should an alert be sent for this job, given the user's alert settings? */
    fun wantsAlertFor(job: Job): Boolean {
        if (alertGiftOnly && !job.giftCity) return false
        return if (job.isGovt) alertGovt else alertPrivate
    }
}
