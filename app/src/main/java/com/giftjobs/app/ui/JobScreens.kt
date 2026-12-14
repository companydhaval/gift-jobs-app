@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.giftjobs.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.giftjobs.app.data.Job
import com.giftjobs.app.ui.theme.GiftColor
import com.giftjobs.app.ui.theme.GovtColor
import com.giftjobs.app.ui.theme.Urgent

data class QuickLink(val label: String, val url: String)

val GovtPortals = listOf(
    QuickLink("UPSC", "https://upsc.gov.in"),
    QuickLink("SSC", "https://ssc.gov.in"),
    QuickLink("IBPS (Banks)", "https://www.ibps.in"),
    QuickLink("Railways (RRB)", "https://www.rrbapply.gov.in"),
    QuickLink("RBI", "https://opportunities.rbi.org.in"),
    QuickLink("IFSCA – GIFT City", "https://ifsca.gov.in/Career"),
    QuickLink("OJAS Gujarat", "https://ojas.gujarat.gov.in"),
    QuickLink("GPSC", "https://gpsc.gujarat.gov.in"),
    QuickLink("GSSSB", "https://gsssb.gujarat.gov.in"),
    QuickLink("National Career Service", "https://www.ncs.gov.in"),
    QuickLink("Employment News", "https://employmentnews.gov.in"),
)

val PrivateSearchLinks = listOf(
    QuickLink("LinkedIn – GIFT City", "https://www.linkedin.com/jobs/search/?location=GIFT%20City%2C%20Gandhinagar"),
    QuickLink("Naukri – GIFT City", "https://www.naukri.com/jobs-in-gift-city"),
    QuickLink("Indeed – GIFT City", "https://in.indeed.com/jobs?l=GIFT+City%2C+Gujarat"),
    QuickLink("GIFT City website", "https://www.giftgujarat.in"),
)

/** The Private or Govt tab. */
@Composable
fun JobListScreen(
    isGovt: Boolean,
    jobs: List<Job>,
    newIds: Set<String>,
    savedIds: Set<String>,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpen: (Job) -> Unit,
    onToggleSave: (Job) -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable(isGovt) { mutableStateOf("") }
    var giftOnly by rememberSaveable(isGovt) { mutableStateOf(false) }

    val sectorJobs = jobs.filter { it.isGovt == isGovt }
    val shown = sectorJobs.filter { job ->
        (!giftOnly || job.giftCity) && (query.isBlank() || listOfNotNull(job.title, job.organization, job.location)
            .any { it.contains(query.trim(), ignoreCase = true) })
    }
    val giftCount = sectorJobs.count { it.giftCity }

    PullToRefreshBox(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(if (isGovt) "Search post, department, state…" else "Search role, company, skill…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear") }
                    },
                    shape = RoundedCornerShape(14.dp),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !giftOnly, onClick = { giftOnly = false }, label = { Text("All (${sectorJobs.size})") })
                    FilterChip(selected = giftOnly, onClick = { giftOnly = true }, label = { Text("GIFT City ($giftCount)") })
                }
            }
            item {
                Text(
                    if (isGovt) "Official recruitment websites" else "Search more GIFT City jobs",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(if (isGovt) GovtPortals else PrivateSearchLinks) { link ->
                        AssistChip(
                            onClick = { context.openUrl(link.url) },
                            label = { Text(link.label) },
                            trailingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp)) },
                        )
                    }
                }
            }
            if (error != null) item { NoticeCard(error) }
            if (shown.isEmpty() && !loading) {
                item {
                    EmptyState(
                        if (sectorJobs.isEmpty()) "No jobs yet. Pull down to refresh — the list updates every day."
                        else "No jobs match your search.",
                    )
                }
            }
            items(shown, key = { it.id }) { job ->
                JobCard(job, isNew = job.id in newIds, saved = job.id in savedIds, onClick = { onOpen(job) }, onToggleSave = { onToggleSave(job) })
            }
        }
    }
}

@Composable
fun SavedScreen(saved: List<Job>, onOpen: (Job) -> Unit, onToggleSave: (Job) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (saved.isEmpty()) item { EmptyState("Tap the bookmark on any job to save it here for later.") }
        items(saved, key = { it.id }) { job ->
            JobCard(job, isNew = false, saved = true, onClick = { onOpen(job) }, onToggleSave = { onToggleSave(job) })
        }
    }
}

@Composable
fun JobCard(job: Job, isNew: Boolean, saved: Boolean, onClick: () -> Unit, onToggleSave: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isNew) Tag("NEW", MaterialTheme.colorScheme.primary)
                    if (job.giftCity) Tag("GIFT City", GiftColor)
                    if (job.isGovt) Tag("Govt", GovtColor)
                }
                Spacer(Modifier.height(4.dp))
                Text(job.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (job.organization.isNotBlank()) {
                    Text(job.organization, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                job.location?.let { IconLine(Icons.Outlined.LocationOn, it) }
                job.lastDate?.let { LastDateLine(it) }
            }
            IconButton(onClick = onToggleSave) {
                Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, if (saved) "Remove from saved" else "Save job")
            }
        }
    }
}

@Composable
private fun LastDateLine(iso: String) {
    val left = daysLeft(iso)
    val suffix = when {
        left == null -> ""
        left < 0 -> " (closed)"
        left == 0L -> " (today!)"
        left <= 5 -> " ($left days left)"
        else -> ""
    }
    val color = if (left != null && left <= 5) Urgent else MaterialTheme.colorScheme.onSurfaceVariant
    IconLine(Icons.Outlined.Event, "Last date: ${prettyDate(iso)}$suffix", color)
}

@Composable
private fun IconLine(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Tag(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

@Composable
fun NoticeCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Text(text, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun EmptyState(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Bottom sheet with full details and the ways to apply. */
@Composable
fun JobDetailSheet(job: Job, saved: Boolean, onToggleSave: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(if (job.isGovt) "Government" else "Private", if (job.isGovt) GovtColor else MaterialTheme.colorScheme.primary)
                if (job.giftCity) Tag("GIFT City", GiftColor)
            }
            Text(job.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (job.organization.isNotBlank()) Text(job.organization, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(Modifier.padding(14.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Location", job.location)
                    InfoRow("Salary", job.salary)
                    InfoRow("Experience", job.experience)
                    InfoRow("Posted", job.postedDate?.let(::prettyDate))
                    InfoRow("Last date", job.lastDate?.let(::prettyDate))
                }
            }
            job.summary?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

            Text("How to apply", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (job.applyUrl != null) {
                Button(onClick = { context.openUrl(job.applyUrl) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null); Spacer(Modifier.width(8.dp)); Text("Apply now")
                }
            }
            if (job.companyWebsite != null) {
                OutlinedButton(onClick = { context.openUrl(job.companyWebsite) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Language, null); Spacer(Modifier.width(8.dp)); Text(if (job.isGovt) "Official website" else "Company website")
                }
            }
            if (job.hrEmail != null) {
                OutlinedButton(onClick = { context.emailHr(job) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Email, null); Spacer(Modifier.width(8.dp))
                    Text("Email HR: ${job.hrEmail}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (job.applyUrl == null && job.companyWebsite == null && job.hrEmail == null) {
                Text("No application link was published. Open the source below for details.", style = MaterialTheme.typography.bodyMedium)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onToggleSave) {
                    Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null); Spacer(Modifier.width(6.dp)); Text(if (saved) "Saved" else "Save")
                }
                TextButton(onClick = { context.shareJob(job) }) {
                    Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(6.dp)); Text("Share")
                }
            }
            HorizontalDivider()

            val src = job.sourceUrl ?: job.applyUrl
            if (src != null) {
                Text(
                    "Source: " + listOfNotNull(job.sourceName, job.sourceDomain).distinct().joinToString(" · ").ifEmpty { src } + " — tap to verify",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { context.openUrl(src) },
                )
            }
            Text(
                if (job.isGovt) "GIFT Jobs Hub is an independent app and is not affiliated with, or endorsed by, any government body. " +
                    "Information is collected from the official website shown above. Always check the official notification before applying or paying any fee."
                else "Never pay anyone to get a job. Genuine employers do not ask for registration or interview fees.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
