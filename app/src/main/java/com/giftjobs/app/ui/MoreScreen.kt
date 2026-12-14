package com.giftjobs.app.ui

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.giftjobs.app.BuildConfig
import com.giftjobs.app.data.Prefs
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun MoreScreen(prefs: Prefs, updatedAt: String?) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ---- Alerts ----
        Card {
            Column(Modifier.padding(16.dp)) {
                Text("Daily job alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("We check for new jobs once a day and notify you.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PrefSwitch("Send me job alerts", prefs.alertsEnabled) { prefs.alertsEnabled = it }
                PrefSwitch("Private sector jobs", prefs.alertPrivate) { prefs.alertPrivate = it }
                PrefSwitch("Government jobs", prefs.alertGovt) { prefs.alertGovt = it }
                PrefSwitch("Only GIFT City jobs", prefs.alertGiftOnly) { prefs.alertGiftOnly = it }
            }
        }

        // ---- Donation (optional) ----
        if (BuildConfig.DONATIONS_ENABLED && BuildConfig.UPI_ID.isNotBlank()) DonateCard()

        // ---- About ----
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("About this app", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "GIFT Jobs Hub collects job openings in GIFT City and government recruitment notices from public " +
                        "sources and shows them in one place. It is free to use.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Disclaimer: This is an independent app. It is NOT affiliated with, endorsed by, or acting on behalf of " +
                        "any government, ministry, department, GIFT City company or IFSCA. Government job information comes from " +
                        "the official websites linked on every job. Always confirm details on the official website before applying.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                updatedAt?.let { Text("Job list last updated: $it", style = MaterialTheme.typography.bodySmall) }
                HorizontalDivider()
                if (BuildConfig.PRIVACY_URL.startsWith("http")) {
                    TextButton(onClick = { context.openUrl(BuildConfig.PRIVACY_URL) }) { Text("Privacy policy") }
                }
                if (BuildConfig.CONTACT_EMAIL.contains("@")) {
                    TextButton(onClick = { context.emailTo(BuildConfig.CONTACT_EMAIL, "Post a job on GIFT Jobs Hub") }) { Text("Employers: post a job for free") }
                    TextButton(onClick = { context.emailTo(BuildConfig.CONTACT_EMAIL, "GIFT Jobs Hub – report a problem") }) { Text("Report a problem or wrong job") }
                }
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PrefSwitch(label: String, initial: Boolean, onChange: (Boolean) -> Unit) {
    var checked by remember { mutableStateOf(initial) }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = { checked = it; onChange(it) })
    }
}

@Composable
private fun DonateCard() {
    val context = LocalContext.current
    val upiUri = remember {
        "upi://pay?pa=${Uri.encode(BuildConfig.UPI_ID)}&pn=${Uri.encode(BuildConfig.UPI_NAME)}&cu=INR&tn=${Uri.encode("Support GIFT Jobs Hub")}"
    }
    val qr = remember(upiUri) { qrBitmap(upiUri) }

    Card {
        Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Favorite, null, tint = Color(0xFFD81B60))
                Spacer(Modifier.width(8.dp))
                Text("Support this app (optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                "This app is completely free and every feature stays free. If it helped you find a job and you'd like to say thanks, " +
                    "you can send any amount by UPI. Donations are voluntary and do not unlock anything.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Image(
                bitmap = qr,
                contentDescription = "UPI QR code for ${BuildConfig.UPI_ID}",
                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("UPI: ${BuildConfig.UPI_ID}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                IconButton(onClick = {
                    context.copyText("UPI ID", BuildConfig.UPI_ID)
                    Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Outlined.ContentCopy, "Copy UPI ID") }
            }
            Button(onClick = { context.openUrl(upiUri) }, modifier = Modifier.fillMaxWidth()) { Text("Pay with any UPI app") }
            Text("Scan the code from another phone, or tap the button to open GPay, PhonePe, Paytm or BHIM.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun qrBitmap(text: String, size: Int = 600): ImageBitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val pixels = IntArray(size * size) { i ->
        if (matrix.get(i % size, i / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, size, 0, 0, size, size) }.asImageBitmap()
}
