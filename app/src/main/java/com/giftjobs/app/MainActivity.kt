@file:OptIn(ExperimentalMaterial3Api::class)

package com.giftjobs.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.giftjobs.app.data.Job
import com.giftjobs.app.ui.JobDetailSheet
import com.giftjobs.app.ui.JobListScreen
import com.giftjobs.app.ui.MoreScreen
import com.giftjobs.app.ui.SavedScreen
import com.giftjobs.app.ui.theme.GiftJobsTheme

class MainActivity : ComponentActivity() {
    private val vm: JobsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GiftJobsTheme { GiftJobsRoot(vm) } }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("Private", Icons.Outlined.Business),
    TabItem("Govt", Icons.Outlined.AccountBalance),
    TabItem("Saved", Icons.Filled.Bookmarks),
    TabItem("More", Icons.Outlined.Menu),
)

@Composable
private fun GiftJobsRoot(vm: JobsViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Job?>(null) }
    var showDisclaimer by remember { mutableStateOf(!vm.prefs.disclaimerAccepted) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                        Text(
                            when (tab) { 0 -> "Private sector jobs"; 1 -> "Government jobs"; 2 -> "Saved jobs"; else -> "Alerts, support & about" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (tab <= 1) IconButton(onClick = vm::refresh) { Icon(Icons.Outlined.Refresh, "Refresh") }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            val savedIds = state.saved.map { it.id }.toSet()
            when (tab) {
                0, 1 -> JobListScreen(
                    isGovt = tab == 1,
                    jobs = state.jobs,
                    newIds = state.newIds,
                    savedIds = savedIds,
                    loading = state.loading,
                    error = state.error,
                    onRefresh = vm::refresh,
                    onOpen = { selected = it },
                    onToggleSave = vm::toggleSaved,
                )
                2 -> SavedScreen(state.saved, onOpen = { selected = it }, onToggleSave = vm::toggleSaved)
                else -> MoreScreen(vm.prefs, state.updatedAt)
            }
        }
    }

    selected?.let { job ->
        JobDetailSheet(
            job = job,
            saved = state.saved.any { it.id == job.id },
            onToggleSave = { vm.toggleSaved(job) },
            onDismiss = { selected = null },
        )
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Welcome to GIFT Jobs Hub") },
            text = {
                Text(
                    "Find private and government jobs, including GIFT City openings, updated every day.\n\n" +
                        "Please note: this is an independent app. It is not a government app and is not affiliated with any " +
                        "government body, GIFT City company or IFSCA. Every job links to its original source — always verify " +
                        "details on the official website, and never pay anyone to get a job.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.prefs.disclaimerAccepted = true
                    showDisclaimer = false
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("I understand") }
            },
        )
    }
}
