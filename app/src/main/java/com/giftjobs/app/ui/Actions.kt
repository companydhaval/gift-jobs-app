package com.giftjobs.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.giftjobs.app.data.Job
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, "No app found to open this link", Toast.LENGTH_SHORT).show()
    }
}

fun Context.emailHr(job: Job) {
    val email = job.hrEmail ?: return
    val subject = "Application for ${job.title}"
    val body = "Dear Hiring Team,\n\nI would like to apply for the position of ${job.title} at ${job.organization}. " +
        "Please find my resume attached.\n\nName:\nPhone:\nQualification:\nExperience:\n\nThank you,\n"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        copyText("HR email", email)
        Toast.makeText(this, "No email app found. Email copied: $email", Toast.LENGTH_LONG).show()
    }
}

fun Context.emailTo(email: String, subject: String) {
    try {
        startActivity(
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    } catch (e: ActivityNotFoundException) {
        copyText("Email", email)
        Toast.makeText(this, "Email copied: $email", Toast.LENGTH_LONG).show()
    }
}

fun Context.shareJob(job: Job) {
    val link = job.applyUrl ?: job.companyWebsite ?: job.sourceUrl ?: ""
    val text = buildString {
        append("${job.title}\n${job.organization}")
        job.location?.let { append("\n📍 $it") }
        job.lastDate?.let { append("\nLast date: ${prettyDate(it)}") }
        if (link.isNotEmpty()) append("\n$link")
        append("\n\nShared from GIFT Jobs Hub")
    }
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    startActivity(Intent.createChooser(send, "Share job").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun Context.copyText(label: String, text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
}

private val pretty = DateTimeFormatter.ofPattern("d MMM yyyy")

fun prettyDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(pretty) }.getOrDefault(iso)

/** Days left until the last date, or null if unknown. */
fun daysLeft(iso: String?): Long? =
    iso?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it)) }.getOrNull() }
