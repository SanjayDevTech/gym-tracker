package com.example.gymtracker.ui.screens.data

import android.app.ActivityManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.ClipboardList
import com.composables.icons.lucide.Cloud
import com.composables.icons.lucide.Eraser
import com.composables.icons.lucide.FileJson
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import com.example.gymtracker.data.backup.BackupCadence
import com.example.gymtracker.data.backup.BackupManager
import com.example.gymtracker.data.backup.LocalBackup
import com.example.gymtracker.data.plan.PlansTransferManager
import com.example.gymtracker.ui.LocalAppContainer
import com.example.gymtracker.ui.components.ExclusiveButtonGroup
import com.example.gymtracker.ui.components.atoms.AppButton
import com.example.gymtracker.ui.components.atoms.AppDivider
import com.example.gymtracker.ui.components.atoms.AppOutlinedButton
import com.example.gymtracker.ui.components.atoms.AppSnackbarHost
import com.example.gymtracker.ui.components.atoms.AppTextButton
import com.example.gymtracker.ui.components.atoms.AppTopBar
import com.example.gymtracker.ui.components.atoms.PastelIcon
import com.example.gymtracker.ui.components.atoms.Section
import com.example.gymtracker.ui.format.plural
import com.example.gymtracker.ui.rememberAppHaptics
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Pastel
import com.example.gymtracker.ui.theme.Radius
import com.example.gymtracker.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The confirmations this page asks for: each replaces or erases something. */
private sealed interface DataConfirm {
    data object Import : DataConfirm
    data class Restore(val backup: LocalBackup) : DataConfirm
    data object PlansImport : DataConfirm
    data object ClearHistory : DataConfirm
    data object Reset : DataConfirm
}

/**
 * Data & backup, laid out and behaving as Foodprint's:
 *  - **Google Drive** — Export a full backup, or Import one, which replaces everything here.
 *  - **Automatic backup** — Off / Daily / Weekly, the folder (Downloads/LiftUp or one you pick),
 *    the last run, Save now, and the snapshots, each restorable (also replacing everything).
 *  - **Plans** — Lift Up's own: import one plan, or every plan as one file.
 *  - **Delete data** — Clear history, or Reset app (Android's "Clear storage").
 * One file operation runs at a time; results arrive by snackbar.
 */
@Composable
fun DataScreen(
    onBack: () -> Unit,
    onImportPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val backup = container.backup
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val hours by container.prefs.backupIntervalHours.collectAsStateWithLifecycle(initialValue = 0)
    val folderUri by container.prefs.backupFolderUri.collectAsStateWithLifecycle(initialValue = null)
    var backups by remember { mutableStateOf<List<LocalBackup>>(emptyList()) }
    var folderLabel by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<DataConfirm?>(null) }

    suspend fun refresh() {
        backups = backup.listBackups()
        folderLabel = backup.backupFolderLabel()
    }
    LaunchedEffect(folderUri) { refresh() }

    /** Runs [block], then refreshes the snapshot list and shows its message. One at a time. */
    fun run(block: suspend () -> String) {
        scope.launch {
            busy = true
            val message = try { block() } finally { busy = false }
            refresh()
            snackbar.showSnackbar(message)
        }
    }

    fun failure(e: Throwable?) = e?.message ?: "unknown error"

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run { backup.exportTo(uri).fold({ "Exported snapshot." }, { "Export failed: ${failure(it)}" }) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run { backup.importFrom(uri).fold({ "Imported snapshot — all data replaced." }, { "Import failed: ${failure(it)}" }) }
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run { backup.setBackupFolder(uri); "Backups will now go to your chosen folder." }
    }
    val plansExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run {
            val result = container.plansTransfer.exportTo(uri)
            result.getOrNull()?.let { "Exported $it ${plural(it, "plan")}." } ?: "Export failed: ${failure(result.exceptionOrNull())}"
        }
    }
    val plansImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run {
            val result = container.plansTransfer.importFrom(uri)
            val r = result.getOrNull() ?: return@run "Import failed: ${failure(result.exceptionOrNull())}"
            buildString {
                append("Imported ${r.plansTotal} ${plural(r.plansTotal, "plan")}")
                if (r.plansUpdated > 0) append(" (${r.plansUpdated} updated)")
                if (r.exercisesCreated > 0) append(" · ${r.exercisesCreated} new ${plural(r.exercisesCreated, "exercise")}")
                append('.')
            }
        }
    }

    val idle = !busy

    Scaffold(
        topBar = { AppTopBar(title = "Data & backup", onBack = onBack) },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = scheme.background,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.l, bottom = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item("drive") {
                Section("Google Drive") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PastelIcon(Lucide.Cloud, Pastel.Sky)
                        Spacer(Modifier.width(Spacing.m))
                        Text(
                            "Save a full copy — plans, history, custom exercises and settings — to " +
                                "Google Drive, or bring one back. In the picker, choose Drive (or any folder).",
                            style = AppText.bodyS,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Spacing.l))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        AppButton(
                            text = "Export",
                            onClick = { haptics.light(); exportLauncher.launch(exportFileName()) },
                            enabled = idle,
                            modifier = Modifier.weight(1f),
                        )
                        AppOutlinedButton(
                            text = "Import",
                            onClick = { haptics.light(); confirm = DataConfirm.Import },
                            enabled = idle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Spacing.s))
                    Text(
                        "Import replaces everything here with the file's contents. The file is plain " +
                            "JSON you can open and read; nothing is sent anywhere but where you save it.",
                        style = AppText.bodyS,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            item("auto") {
                Section(
                    title = "Automatic backup",
                    trailing = {
                        Text(
                            when (backups.size) {
                                0 -> "No snapshots"
                                1 -> "1 snapshot"
                                else -> "${backups.size} snapshots"
                            },
                            style = AppText.bodyS,
                            color = scheme.onSurfaceVariant,
                        )
                    },
                ) {
                    ExclusiveButtonGroup(
                        options = BackupCadence.entries,
                        selected = BackupCadence.fromHours(hours),
                        onSelect = { cadence ->
                            scope.launch {
                                container.prefs.setBackupIntervalHours(cadence.hours)
                                container.backupScheduler.apply(cadence.hours)
                                snackbar.showSnackbar(
                                    if (cadence == BackupCadence.Off) "Recurring backup turned off."
                                    else "Recurring backup set to ${cadence.label.lowercase()}.",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { it.label },
                    )

                    Spacer(Modifier.height(Spacing.xl))
                    FolderRow(
                        folderLabel = folderLabel,
                        enabled = idle,
                        onPick = { haptics.light(); folderLauncher.launch(null) },
                        onReset = { run { backup.clearBackupFolder(); "Reverted to Downloads/LiftUp." } },
                    )

                    Spacer(Modifier.height(Spacing.m))
                    val latest = backups.firstOrNull()
                    Text(
                        if (latest == null) "No snapshot written yet."
                        else "Last run ${timestamp(latest.createdAtMillis)} · ${size(latest.sizeBytes)}",
                        style = AppText.bodyS,
                        color = scheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(Spacing.l))
                    AppOutlinedButton(
                        text = if (folderLabel != null) "Save backup now" else "Save backup to Downloads",
                        onClick = {
                            haptics.light()
                            run {
                                backup.saveLocalBackup().fold(
                                    { saved -> "Saved to ${folderLabel ?: "Downloads/LiftUp"}/${saved.displayName}" },
                                    { "Backup failed: ${failure(it)}" },
                                )
                            }
                        },
                        enabled = idle,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (backups.isNotEmpty()) {
                        // A ruled list and nothing else: the count is already in the head.
                        Spacer(Modifier.height(Spacing.l))
                        backups.forEachIndexed { i, b ->
                            if (i > 0) AppDivider()
                            BackupRow(
                                backup = b,
                                enabled = idle,
                                onRestore = { confirm = DataConfirm.Restore(b) },
                                onDelete = { run { backup.deleteLocalBackup(b); "Deleted ${b.displayName}." } },
                            )
                        }
                    }
                }
            }

            item("plans") {
                Section("Plans") {
                    PlanRow(
                        icon = Lucide.FileJson,
                        pastel = Pastel.Lavender,
                        title = "Import a plan",
                        body = "Review one plan from a JSON file, matching its exercises to your library. Always adds a new plan.",
                    ) {
                        AppOutlinedButton("Choose file", onClick = { haptics.light(); onImportPlan() }, enabled = idle, modifier = Modifier.weight(1f))
                    }
                    AppDivider()
                    PlanRow(
                        icon = Lucide.ClipboardList,
                        pastel = Pastel.Peach,
                        title = "All plans",
                        body = "Every plan in one file — no history or settings. Importing updates plans with the same name and adds the rest.",
                    ) {
                        AppOutlinedButton(
                            "Export",
                            onClick = { haptics.light(); plansExportLauncher.launch(PlansTransferManager.suggestedFileName()) },
                            enabled = idle,
                            modifier = Modifier.weight(1f),
                        )
                        AppOutlinedButton(
                            "Import",
                            onClick = { haptics.light(); confirm = DataConfirm.PlansImport },
                            enabled = idle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item("delete") {
                Section("Delete data") {
                    DangerRow(
                        icon = Lucide.Eraser,
                        title = "Clear history",
                        body = "Delete every logged workout. Keeps your plans, exercises and settings.",
                        enabled = idle,
                        onClick = { confirm = DataConfirm.ClearHistory },
                    )
                    AppDivider()
                    DangerRow(
                        icon = Lucide.RotateCcw,
                        title = "Reset app",
                        body = "Erase everything on this phone and start over.",
                        enabled = idle,
                        onClick = { confirm = DataConfirm.Reset },
                    )
                }
            }
        }
    }

    when (val c = confirm) {
        DataConfirm.Import -> ConfirmDialog(
            title = "Import a snapshot?",
            body = "Choose a JSON file you previously exported. All current data will be replaced — there is no undo.",
            confirmLabel = "Pick file",
            onConfirm = { confirm = null; importLauncher.launch(arrayOf("application/json")) },
            onDismiss = { confirm = null },
        )
        is DataConfirm.Restore -> ConfirmDialog(
            title = "Restore this backup?",
            body = "All current data will be replaced with the contents of ${c.backup.displayName}. This can't be undone.",
            confirmLabel = "Restore",
            onConfirm = {
                confirm = null
                run { backup.restoreFrom(c.backup).fold({ "Restored ${c.backup.displayName}." }, { "Restore failed: ${failure(it)}" }) }
            },
            onDismiss = { confirm = null },
        )
        DataConfirm.PlansImport -> ConfirmDialog(
            title = "Import plans?",
            body = "A plan whose name matches one of yours is updated — its exercises replaced. New names are " +
                "added, and exercises missing from your library are recreated as custom. History and settings aren't touched.",
            confirmLabel = "Pick file",
            destructive = false,
            onConfirm = { confirm = null; plansImportLauncher.launch(arrayOf("application/json")) },
            onDismiss = { confirm = null },
        )
        DataConfirm.ClearHistory -> ConfirmDialog(
            title = "Clear your history?",
            body = "Every logged workout will be deleted, along with one in progress. Your plans, exercises and " +
                "settings stay. This can't be undone — export first to keep a copy.",
            confirmLabel = "Clear history",
            onConfirm = {
                confirm = null
                run { backup.clearHistory().fold({ "History cleared. Your plans and exercises are untouched." }, { "Couldn't clear history: ${failure(it)}" }) }
            },
            onDismiss = { confirm = null },
        )
        DataConfirm.Reset -> ConfirmDialog(
            title = "Reset the app?",
            body = "Everything on this phone is erased — history, plans, custom exercises and settings — and the " +
                "app closes. Open it again to start fresh. Backups you saved to Drive or a folder are not touched.",
            confirmLabel = "Erase everything",
            onConfirm = {
                confirm = null
                // Android's own "Clear storage": wipes the database, settings and files, cancels
                // scheduled work, and stops the app.
                context.getSystemService(ActivityManager::class.java).clearApplicationUserData()
            },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

/** Where snapshots land: eyebrow over the path, and the two ways to change it. */
@Composable
private fun FolderRow(folderLabel: String?, enabled: Boolean, onPick: () -> Unit, onReset: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Folder", style = AppText.eyebrow, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xs))
            Text(folderLabel ?: "Downloads/LiftUp", style = AppText.body, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppTextButton(if (folderLabel == null) "Choose" else "Change", onPick, enabled = enabled)
        if (folderLabel != null) AppTextButton("Reset", onReset, enabled = enabled)
    }
}

/**
 * One snapshot. Restore is a text button and delete an icon, deliberately asymmetric: restoring
 * is why you're looking at the list; deleting is housekeeping that shouldn't be as easy to hit.
 */
@Composable
private fun BackupRow(backup: LocalBackup, enabled: Boolean, onRestore: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(backup.displayName, style = AppText.body, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${timestamp(backup.createdAtMillis)} · ${size(backup.sizeBytes)}", style = AppText.bodyS, color = scheme.onSurfaceVariant)
        }
        AppTextButton("Restore", onRestore, enabled = enabled)
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(Lucide.Trash2, contentDescription = "Delete backup", tint = scheme.onSurfaceVariant)
        }
    }
}

/** A plan transfer: icon disc, title and one line, then its buttons. */
@Composable
private fun PlanRow(
    icon: ImageVector,
    pastel: Pastel,
    title: String,
    body: String,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.m)) {
        Row(verticalAlignment = Alignment.Top) {
            PastelIcon(icon, pastel, size = 36.dp)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(title, style = AppText.titleM, color = scheme.onSurface)
                Text(body, style = AppText.bodyS, color = scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s), content = actions)
    }
}

@Composable
private fun DangerRow(icon: ImageVector, title: String, body: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PastelIcon(icon, Pastel.Rose, size = 36.dp)
        Spacer(Modifier.width(Spacing.m))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppText.titleM, color = scheme.error)
            Text(body, style = AppText.bodyS, color = scheme.onSurfaceVariant)
        }
    }
}

/** The guard on replacing or erasing data: the confirm is error-coloured unless it's additive. */
@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = AppText.titleL) },
        text = { Text(body, style = AppText.body) },
        confirmButton = {
            AppTextButton(confirmLabel, onConfirm, color = if (destructive) scheme.error else scheme.onSurface)
        },
        dismissButton = { AppTextButton("Cancel", onDismiss, color = scheme.onSurfaceVariant) },
        shape = RoundedCornerShape(Radius.lg),
        containerColor = scheme.surfaceContainer,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        tonalElevation = 0.dp,
    )
}

private fun timestamp(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

private fun size(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "%.1f MB".format(Locale.US, bytes / (1024.0 * 1024.0))
}

private fun exportFileName(): String =
    "liftup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.json"
