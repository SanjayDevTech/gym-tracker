package com.example.gymtracker.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import com.example.gymtracker.data.Equipment
import com.example.gymtracker.data.GymRepository
import com.example.gymtracker.data.MovementType
import com.example.gymtracker.data.Muscle
import com.example.gymtracker.data.PreferencesStore
import com.example.gymtracker.data.SetType
import com.example.gymtracker.data.ThemeMode
import com.example.gymtracker.data.VolumeMetric
import com.example.gymtracker.data.WeightUnit
import com.example.gymtracker.data.db.AppDatabase
import com.example.gymtracker.data.db.ExerciseEntity
import com.example.gymtracker.data.db.LoggedSetEntity
import com.example.gymtracker.data.db.PlanEntity
import com.example.gymtracker.data.db.PlannedExerciseEntity
import com.example.gymtracker.data.db.SessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val repository: GymRepository,
    private val prefs: PreferencesStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    suspend fun exportTo(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = snapshotAll()
            val text = json.encodeToString(BackupPayload.serializer(), payload)
            context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Could not open output stream for backup uri")
        }
    }

    suspend fun importFrom(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader().readText()
            } ?: error("Could not open input stream for backup uri")
            val payload = json.decodeFromString(BackupPayload.serializer(), text)
            applyPayload(payload)
        }
    }

    // ---- Automatic backups ------------------------------------------------------------------
    //
    // Timestamped snapshots in Downloads/LiftUp/ (MediaStore: any file manager sees them and they
    // outlive an uninstall) or, once picked, a folder of the user's own (SAF — e.g. Google Drive).
    // The same JSON as a manual export, so either kind restores through [importFrom].

    /** Writes one snapshot and prunes to the newest [MAX_LOCAL_BACKUPS]. */
    suspend fun saveLocalBackup(): Result<LocalBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = json.encodeToString(BackupPayload.serializer(), snapshotAll()).toByteArray(Charsets.UTF_8)
            val name = "$LOCAL_PREFIX${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.json"
            val folder = usableFolder()
            val saved = if (folder != null) writeToFolder(folder, name, bytes) else writeToDownloads(name, bytes)
            // Already written; a failed prune only leaves an extra file.
            runCatching {
                listBackups().drop(MAX_LOCAL_BACKUPS).forEach { deleteLocalBackup(it) }
            }
            saved
        }
    }

    /** Snapshots in the current folder, newest first — only this app's own, by name. */
    suspend fun listBackups(): List<LocalBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val folder = usableFolder()
            (if (folder != null) listFolder(folder) else listDownloads())
                // A picked folder may hold other JSON (manual exports included): never touch it.
                .filter { it.displayName.startsWith(LOCAL_PREFIX) }
                .sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    suspend fun restoreFrom(backup: LocalBackup): Result<Unit> = importFrom(backup.uri)

    suspend fun deleteLocalBackup(backup: LocalBackup): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = if (backup.inFolder) DocumentFile.fromSingleUri(context, backup.uri)?.delete() == true
            else context.contentResolver.delete(backup.uri, null, null) > 0
            if (!ok) error("Couldn't delete ${backup.displayName}")
        }
    }

    /** Keeps read/write access to [treeUri] across restarts and sends future backups there. */
    suspend fun setBackupFolder(treeUri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(treeUri, FOLDER_FLAGS) }
        prefs.setBackupFolderUri(treeUri.toString())
    }

    /** Back to Downloads/LiftUp. */
    suspend fun clearBackupFolder() {
        prefs.backupFolderUri.first()?.let { uri ->
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), FOLDER_FLAGS) }
        }
        prefs.setBackupFolderUri(null)
    }

    /** The picked folder's name for the UI; null while backups go to Downloads/LiftUp. */
    suspend fun backupFolderLabel(): String? {
        val tree = usableFolder() ?: return null
        return runCatching { DocumentsContract.getTreeDocumentId(tree).substringAfter(':') }
            .getOrNull()?.ifBlank { null } ?: "Chosen folder"
    }

    /**
     * The picked folder while this install still holds access to it. A restored setting from
     * another phone (or a revoked grant) falls back to Downloads rather than failing every run.
     */
    private suspend fun usableFolder(): Uri? {
        val uri = prefs.backupFolderUri.first()?.let(Uri::parse) ?: return null
        val held = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        return uri.takeIf { held }
    }

    private fun writeToFolder(tree: Uri, name: String, bytes: ByteArray): LocalBackup {
        val dir = DocumentFile.fromTreeUri(context, tree) ?: error("The backup folder can't be opened")
        val file = dir.createFile("application/json", name) ?: error("Couldn't create $name")
        try {
            context.contentResolver.openOutputStream(file.uri, "w")?.use { it.write(bytes) }
                ?: error("Couldn't write $name")
        } catch (e: Exception) {
            runCatching { file.delete() }
            throw e
        }
        return LocalBackup(file.uri, file.name ?: name, System.currentTimeMillis(), bytes.size.toLong(), inFolder = true)
    }

    private fun writeToDownloads(name: String, bytes: ByteArray): LocalBackup {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, DOWNLOADS_DIR)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Downloads refused the backup")
        try {
            resolver.openOutputStream(uri, "w")?.use { it.write(bytes) } ?: error("Couldn't write $name")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return LocalBackup(uri, name, System.currentTimeMillis(), bytes.size.toLong(), inFolder = false)
    }

    private fun listFolder(tree: Uri): List<LocalBackup> {
        val dir = DocumentFile.fromTreeUri(context, tree)?.takeIf { it.isDirectory } ?: return emptyList()
        return dir.listFiles().filter { it.isFile && it.name?.endsWith(".json") == true }.map {
            LocalBackup(it.uri, it.name.orEmpty(), it.lastModified(), it.length(), inFolder = true)
        }
    }

    private fun listDownloads(): List<LocalBackup> {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
        )
        val out = mutableListOf<LocalBackup>()
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(DOWNLOADS_DIR),
            null,
        )?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val name = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val date = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val size = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            while (c.moveToNext()) {
                out += LocalBackup(
                    uri = ContentUris.withAppendedId(collection, c.getLong(id)),
                    displayName = c.getString(name).orEmpty(),
                    // MediaStore keeps seconds.
                    createdAtMillis = c.getLong(date) * 1000L,
                    sizeBytes = c.getLong(size),
                    inFolder = false,
                )
            }
        }
        return out
    }

    private suspend fun snapshotAll(): BackupPayload {
        val exercises = repository.observeExercises().first() +
            repository.observeDeletedExercises().first()
        val byId = exercises.associateBy { it.id }
        val plans = repository.observePlans().first()
        // One relation read for every plan, and one for every session below, instead of a query
        // per plan / per session (hundreds of round-trips on a long history).
        val plansWithExercises = repository.allPlansWithExercises().associateBy { it.plan.id }
        val planSnapshots = plans.map { p ->
            val withExercises = plansWithExercises[p.id]
            PlanSnapshot(
                clientUuid = p.clientUuid,
                name = p.name,
                notes = p.notes,
                createdAtMillis = p.createdAtMillis,
                planned = withExercises?.planned
                    ?.sortedBy { it.planned.sortIndex }
                    ?.map { pe ->
                        PlannedSnapshot(
                            exerciseClientUuid = byId[pe.planned.exerciseId]?.clientUuid ?: pe.exercise.clientUuid,
                            sortIndex = pe.planned.sortIndex,
                            targetSets = pe.planned.targetSets,
                            targetRepsLow = pe.planned.targetRepsLow,
                            targetRepsHigh = pe.planned.targetRepsHigh,
                            notes = pe.planned.notes,
                        )
                    }
                    .orEmpty(),
            )
        }

        val sessionsAll = repository.observeSessions().first()
        val setsBySession = repository.observeAllSessionsWithSets().first().associateBy { it.session.id }
        val planByIdLocal = plans.associateBy { it.id }
        val sessionSnapshots = sessionsAll.map { s ->
            val withSets = setsBySession[s.id]
            val planClientUuid = s.planId?.let { planByIdLocal[it]?.clientUuid }
            SessionSnapshot(
                clientUuid = s.clientUuid,
                planClientUuid = planClientUuid,
                dateEpochDay = s.dateEpochDay,
                loggedAtMillis = s.loggedAtMillis,
                notes = s.notes,
                startedAtMillis = s.startedAtMillis,
                sets = withSets?.sets?.sortedBy { it.setIndex }?.map { st ->
                    SetSnapshot(
                        exerciseClientUuid = byId[st.exerciseId]?.clientUuid ?: "",
                        setIndex = st.setIndex,
                        repsDone = st.repsDone,
                        weightKg = st.weightKg,
                        isCompleted = st.isCompleted,
                        rpe = st.rpe,
                        setType = st.setType.name,
                    )
                } ?: emptyList(),
            )
        }

        val customs = exercises.filter { it.isCustom }.map {
            ExerciseSnapshot(
                clientUuid = it.clientUuid,
                name = it.name,
                movementType = it.movementType.name,
                primaryMuscles = it.primaryMuscles.map { m -> m.name },
                secondaryMuscles = it.secondaryMuscles.map { m -> m.name },
                equipment = it.equipment.name,
                cues = it.cues,
                isDeleted = it.isDeleted,
            )
        }

        return BackupPayload(
            version = 3,
            exportedAtMillis = System.currentTimeMillis(),
            prefs = PrefsSnapshot(
                haptics = prefs.hapticsEnabled.first(),
                weightUnit = prefs.weightUnit.first().name,
                seedVersion = prefs.seedVersion.first(),
                volumeMetric = prefs.volumeMetric.first().name,
                weeklyTargetSessions = prefs.weeklyTargetSessions.first(),
                theme = prefs.themeMode.first().name,
                userName = prefs.userName.first(),
                defaultRestSeconds = prefs.defaultRestSeconds.first(),
            ),
            customExercises = customs,
            plans = planSnapshots,
            sessions = sessionSnapshots,
        )
    }

    /** Deletes all history (and a workout in progress); plans, exercises and settings stay. */
    suspend fun clearHistory(): Result<Unit> = withContext(Dispatchers.IO) { runCatching { repository.clearHistory() } }

    /**
     * Restore replaces: what's here is cleared first, in the same transaction, so the app ends up
     * exactly as the backup was — and a bad file changes nothing.
     */
    private suspend fun applyPayload(payload: BackupPayload) {
        database.withTransaction {
            repository.clearForRestore()
            // 1) Restore custom exercises: onto the same clientUuid if present (deleted rows
            //    included — history restored in step 3 refers to them by that id), else onto a
            //    live exercise of the same name, else as a new row. See [RestoreMatch].
            //    A match on a built-in is never rewritten: the backup's id is aliased to it instead.
            val builtInAliases = mutableMapOf<String, ExerciseEntity>()
            for (ce in payload.customExercises) {
                val existing = RestoreMatch.customTarget(
                    snapshot = ce,
                    sameUuid = repository.findExerciseByClientUuid(ce.clientUuid),
                    liveSameName = repository.findActiveExerciseByName(ce.name),
                )
                val builtIn = RestoreMatch.builtInAlias(existing)
                if (builtIn != null) {
                    builtInAliases[ce.clientUuid] = builtIn
                    continue
                }
                val row = ExerciseEntity(
                    id = existing?.id ?: 0,
                    clientUuid = ce.clientUuid,
                    name = ce.name,
                    movementType = parseEnum(ce.movementType, MovementType.Compound),
                    primaryMuscles = ce.primaryMuscles.mapNotNull { parseEnumOrNull<Muscle>(it) },
                    secondaryMuscles = ce.secondaryMuscles.mapNotNull { parseEnumOrNull<Muscle>(it) },
                    equipment = parseEnum(ce.equipment, Equipment.Other),
                    cues = ce.cues,
                    isCustom = true,
                    isDeleted = ce.isDeleted,
                )
                // UPDATE in place, never REPLACE: REPLACE deletes first, which the RESTRICT keys on
                // logged_sets / planned_exercises reject once the exercise has been used.
                if (existing != null) repository.updateExercise(row) else repository.insertExercise(row)
            }

            // 2) Plans + planned exercises (resolve exercise refs by clientUuid).
            val allExercises = repository.observeExercises().first() + repository.observeDeletedExercises().first()
            val exerciseByUuid = allExercises.associateBy { it.clientUuid } + builtInAliases

            for (p in payload.plans) {
                if (p.isDeleted) continue   // v1 backups may carry archived plans; skip them.
                val planId = repository.insertPlan(
                    PlanEntity(
                        clientUuid = p.clientUuid,
                        name = p.name,
                        notes = p.notes,
                        createdAtMillis = p.createdAtMillis,
                    )
                )
                val plannedRows = p.planned.mapNotNull { pl ->
                    val ex = RestoreMatch.plannedTarget(exerciseByUuid[pl.exerciseClientUuid]) ?: return@mapNotNull null
                    PlannedExerciseEntity(
                        planId = planId,
                        exerciseId = ex.id,
                        sortIndex = pl.sortIndex,
                        targetSets = pl.targetSets,
                        targetRepsLow = pl.targetRepsLow,
                        targetRepsHigh = pl.targetRepsHigh,
                        notes = pl.notes,
                    )
                }
                if (plannedRows.isNotEmpty()) repository.insertPlannedAll(plannedRows)
            }

            // Plans already on the device may hold an exercise the backup restored as deleted.
            repository.removeDeletedExercisesFromPlans()

            // 3) Sessions + sets — by clientUuid over every row, deleted included, so history
            //    of a deleted exercise comes back attached to it.
            val allPlans = repository.observePlans().first()
            val planByUuid = allPlans.associateBy { it.clientUuid }
            val refreshedExercises = repository.observeExercises().first() + repository.observeDeletedExercises().first()
            val exerciseByUuid2 = refreshedExercises.associateBy { it.clientUuid } + builtInAliases

            for (s in payload.sessions) {
                val planId = s.planClientUuid?.let { planByUuid[it]?.id }
                val session = SessionEntity(
                    clientUuid = s.clientUuid.ifBlank { UUID.randomUUID().toString() },
                    planId = planId,
                    dateEpochDay = s.dateEpochDay,
                    loggedAtMillis = s.loggedAtMillis,
                    notes = s.notes,
                    startedAtMillis = s.startedAtMillis,
                )
                repository.saveSession(session) { sid ->
                    s.sets.mapNotNull { snap ->
                        val ex = exerciseByUuid2[snap.exerciseClientUuid] ?: return@mapNotNull null
                        LoggedSetEntity(
                            sessionId = sid,
                            exerciseId = ex.id,
                            setIndex = snap.setIndex,
                            repsDone = snap.repsDone,
                            weightKg = snap.weightKg,
                            isCompleted = snap.isCompleted,
                            rpe = snap.rpe,
                            setType = snap.setType?.let { parseEnumOrNull<SetType>(it) } ?: SetType.Working,
                        )
                    }
                }
            }
        }

        // Restore preferences last (outside the DB transaction).
        prefs.setHapticsEnabled(payload.prefs.haptics)
        prefs.setWeightUnit(parseEnum(payload.prefs.weightUnit, WeightUnit.Kg))
        prefs.setSeedVersion(payload.prefs.seedVersion)
        payload.prefs.volumeMetric?.let { name ->
            parseEnumOrNull<VolumeMetric>(name)?.let { prefs.setVolumeMetric(it) }
        }
        payload.prefs.weeklyTargetSessions?.let { prefs.setWeeklyTargetSessions(it) }
        payload.prefs.theme?.let { name -> parseEnumOrNull<ThemeMode>(name)?.let { prefs.setThemeMode(it) } }
        payload.prefs.userName?.let { prefs.setUserName(it) }
        payload.prefs.defaultRestSeconds?.takeIf { it > 0 }?.let { prefs.setDefaultRestSeconds(it) }
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String, fallback: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)

    private inline fun <reified T : Enum<T>> parseEnumOrNull(value: String): T? =
        runCatching { enumValueOf<T>(value) }.getOrNull()

    companion object {
        /** Automatic snapshots kept; older ones are deleted after each new one. */
        const val MAX_LOCAL_BACKUPS = 5
        private const val LOCAL_PREFIX = "liftup-backup-"
        private val DOWNLOADS_DIR = "${Environment.DIRECTORY_DOWNLOADS}/LiftUp/"
        private const val FOLDER_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        fun suggestedFileName(): String {
            val ts = System.currentTimeMillis()
            return "gym-tracker-backup-$ts.json"
        }
    }
}

/** How restore maps backed-up exercises onto local rows. Pure, so it can be unit-tested. */
internal object RestoreMatch {
    /**
     * The local row a backed-up custom exercise is written onto, or null to insert it new.
     * The same clientUuid wins — deleted rows included, since it is the same exercise and restored
     * history points at it. Failing that, a live backup row merges onto a live exercise of the same
     * name. Deleted rows never take part in name matching on either side: a deleted local row
     * would be revived or hijacked, and a deleted backup row would delete the user's live one.
     */
    fun customTarget(
        snapshot: ExerciseSnapshot,
        sameUuid: ExerciseEntity?,
        liveSameName: ExerciseEntity?,
    ): ExerciseEntity? =
        sameUuid ?: liveSameName?.takeIf { !snapshot.isDeleted && !it.isDeleted }

    /**
     * The built-in a backed-up custom exercise resolved to, or null. Built-ins are never rewritten
     * (the seed owns their ids and fields, and they must stay non-editable), so restore points the
     * backup's id at the built-in and its plans and history attach there.
     */
    fun builtInAlias(target: ExerciseEntity?): ExerciseEntity? = target?.takeIf { !it.isCustom }

    /** A plan row's exercise, or null to drop the row: plans never hold a deleted exercise. */
    fun plannedTarget(exercise: ExerciseEntity?): ExerciseEntity? = exercise?.takeIf { !it.isDeleted }
}

/** One automatic snapshot, in Downloads/LiftUp or (when [inFolder]) the user's picked folder. */
data class LocalBackup(
    val uri: Uri,
    val displayName: String,
    val createdAtMillis: Long,
    val sizeBytes: Long,
    val inFolder: Boolean,
)
