package com.giftjobs.app.data

import android.content.Context
import com.giftjobs.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads the job list and keeps a copy on the phone for offline use. */
class JobRepository(private val context: Context) {

    private val cacheFile: File get() = File(context.filesDir, "jobs_cache.json")

    suspend fun loadCached(): Feed? = withContext(Dispatchers.IO) {
        runCatching { if (cacheFile.exists()) parseFeed(cacheFile.readText()) else null }.getOrNull()
    }

    /** Fetches the latest list from the internet. Throws on network errors. */
    suspend fun fetch(): Feed = withContext(Dispatchers.IO) {
        // A changing query value stops phone/CDN caches from serving an old list.
        val url = URL(BuildConfig.FEED_URL + "?t=" + (System.currentTimeMillis() / 600_000))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode != 200) error("Server returned ${conn.responseCode}")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val feed = parseFeed(text) // validate before caching
            cacheFile.writeText(text)
            feed
        } finally {
            conn.disconnect()
        }
    }
}
