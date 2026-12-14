package com.giftjobs.app.data

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** One job post as published in feed/jobs.json. */
data class Job(
    val id: String,
    val title: String,
    val organization: String,
    val sector: String,          // "govt" or "private"
    val location: String?,
    val giftCity: Boolean,
    val postedDate: String?,     // yyyy-MM-dd
    val lastDate: String?,       // yyyy-MM-dd
    val applyUrl: String?,
    val companyWebsite: String?,
    val hrEmail: String?,
    val salary: String?,
    val experience: String?,
    val summary: String?,
    val sourceName: String?,
    val sourceUrl: String?,
) {
    val isGovt: Boolean get() = sector == "govt"

    /** Domain shown as "Source: upsc.gov.in" so users can verify the information. */
    val sourceDomain: String?
        get() = (sourceUrl ?: applyUrl ?: companyWebsite)?.let { runCatching { Uri.parse(it).host }.getOrNull() }
            ?.removePrefix("www.")

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("organization", organization); put("sector", sector)
        put("location", location); put("giftCity", giftCity); put("postedDate", postedDate)
        put("lastDate", lastDate); put("applyUrl", applyUrl); put("companyWebsite", companyWebsite)
        put("hrEmail", hrEmail); put("salary", salary); put("experience", experience)
        put("summary", summary); put("sourceName", sourceName); put("sourceUrl", sourceUrl)
    }

    companion object {
        fun fromJson(o: JSONObject): Job? {
            val id = o.str("id") ?: return null
            val title = o.str("title") ?: return null
            return Job(
                id = id,
                title = title,
                organization = o.str("organization") ?: "",
                sector = if (o.str("sector") == "govt") "govt" else "private",
                location = o.str("location"),
                giftCity = o.optBoolean("giftCity", false),
                postedDate = o.str("postedDate"),
                lastDate = o.str("lastDate"),
                applyUrl = o.str("applyUrl"),
                companyWebsite = o.str("companyWebsite"),
                hrEmail = o.str("hrEmail"),
                salary = o.str("salary"),
                experience = o.str("experience"),
                summary = o.str("summary"),
                sourceName = o.str("sourceName"),
                sourceUrl = o.str("sourceUrl"),
            )
        }
    }
}

data class Feed(val updatedAt: String?, val jobs: List<Job>)

fun parseFeed(text: String): Feed {
    val root = JSONObject(text)
    val arr = root.optJSONArray("jobs") ?: JSONArray()
    val jobs = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(Job::fromJson) }
    return Feed(root.str("updatedAt"), jobs)
}

/** Returns null for missing, JSON-null or blank values (optString would return "null"). */
internal fun JSONObject.str(key: String): String? =
    if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }
