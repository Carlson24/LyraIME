/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import android.os.SystemClock
import androidx.room.withTransaction
import com.carlson.lyraime.data.backup.InstallationId
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.util.appContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/**
 * In-memory aggregator for input statistics.
 *
 * Events are collected cheaply on the caller thread and periodically flushed to
 * [InputStatsDatabase] in batched transactions, so committing text never blocks on disk.
 */
object InputStatsRepository {
    private const val FLUSH_DELAY_MS = 2_000L
    private const val MAX_PENDING_ROWS = 64
    private const val MAX_ACTIVE_GAP_MS = 10_000L
    private const val MIN_PEAK_SPEED_CHARS = 5L

    data class ActiveSchema(
        val id: String = "",
        val name: String = "",
    )

    private data class DailyKey(
        val day: String,
        val origin: String,
        val dimension: String,
        val bucket: Int,
    )

    private data class KeyUsageKey(
        val day: String,
        val keyId: String,
    )

    private data class SpeedEvent(
        val at: Long,
        val chars: Int,
    )

    private class DailyDelta(
        var entries: Long = 0,
        var chars: Long = 0,
        var activeMs: Long = 0,
        var timedChars: Long = 0,
        var durationMs: Long = 0,
        var keystrokes: Long = 0,
        var keyPresses: Long = 0,
        var keyActiveMs: Long = 0,
        var codingKeys: Long = 0,
        var codingChars: Long = 0,
        var peakSpeed: Long = 0,
    )

    private class SchemaDelta(
        var name: String,
        var entries: Long = 0,
        var chars: Long = 0,
        var lastUsedAt: Long,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private val externalRefreshMutex = Mutex()
    private val lock = Any()
    private val pendingDaily = HashMap<DailyKey, DailyDelta>()
    private val pendingSchemas = HashMap<String, SchemaDelta>()
    private val pendingKeys = HashMap<KeyUsageKey, Long>()
    private val externalStats = MutableStateFlow<List<InputStatsMerger.DeviceStats>>(emptyList())
    private val activeSchema = MutableStateFlow(ActiveSchema())

    @Volatile
    private var flushJob: Job? = null

    private var lastKeyActivityAt: Long = 0L
    private var lastCompactedDay: String? = null
    private var sessionActiveMs: Long = 0L
    private var sessionKeyActiveMs: Long = 0L
    private var sessionCodingKeys: Long = 0L
    private val recentCommits = ArrayDeque<SpeedEvent>()

    private val database: InputStatsDatabase by lazy {
        InputStatsDatabase.get(appContext)
    }

    fun recordRimeCommit(
        text: String,
        schemaId: String,
        schemaName: String,
        candidateType: String? = null,
    ) {
        if (!isEnabled()) return
        val commitAt = SystemClock.elapsedRealtime()
        val sample = InputStatsClassifier.classify(text, candidateType)
        if (sample == null) {
            lastKeyActivityAt = 0L
            return
        }
        val day = LocalDate.now().toString()
        val dimension = schemaId.ifEmpty { InputStats.UNKNOWN_SCHEMA_ID }
        val displayName = schemaName.ifEmpty { dimension }
        val now = System.currentTimeMillis()

        val shouldFlush = synchronized(lock) {
            val gap = commitAt - lastKeyActivityAt
            if (lastKeyActivityAt > 0L && gap in 1..MAX_ACTIVE_GAP_MS) {
                sessionActiveMs += gap
                sessionKeyActiveMs += gap
            }
            lastKeyActivityAt = 0L

            val activeMs = sessionActiveMs
            val keyActiveMs = sessionKeyActiveMs
            val codingKeys = sessionCodingKeys
            sessionActiveMs = 0L
            sessionKeyActiveMs = 0L
            sessionCodingKeys = 0L

            recentCommits.addLast(SpeedEvent(commitAt, sample.hanCount))
            while (recentCommits.isNotEmpty() && commitAt - recentCommits.first().at > MAX_ACTIVE_GAP_MS) {
                recentCommits.removeFirst()
            }
            val windowChars = recentCommits.sumOf { it.chars.toLong() }
            val peakSpeed = if (windowChars >= MIN_PEAK_SPEED_CHARS) {
                windowChars * 60_000L / MAX_ACTIVE_GAP_MS
            } else {
                0L
            }

            val key = DailyKey(day, InputStats.ORIGIN_RIME, dimension, sample.bucket)
            pendingDaily.getOrPut(key) { DailyDelta() }.apply {
                entries += 1
                chars += sample.hanCount
                this.activeMs += activeMs
                this.keyActiveMs += keyActiveMs
                if (activeMs > 0L) {
                    timedChars += sample.hanCount
                }
                this.codingKeys += codingKeys
                if (codingKeys > 0L) {
                    codingChars += sample.hanCount
                }
                this.peakSpeed = maxOf(this.peakSpeed, peakSpeed)
            }
            if (dimension != InputStats.UNKNOWN_SCHEMA_ID) {
                val schema = pendingSchemas.getOrPut(dimension) {
                    SchemaDelta(name = displayName, lastUsedAt = now)
                }
                if (schemaName.isNotEmpty()) {
                    schema.name = schemaName
                }
                schema.entries += 1
                schema.chars += sample.hanCount
                schema.lastUsedAt = now
                activeSchema.value = ActiveSchema(dimension, displayName)
            }
            pendingDaily.size + pendingSchemas.size + pendingKeys.size >= MAX_PENDING_ROWS
        }
        scheduleFlush()
        if (shouldFlush) flushAsync()
    }

    fun recordKey(
        code: Int,
        text: String?,
        keyXlit: String?,
        schemaId: String,
        schemaName: String,
        asciiMode: Boolean,
        hasMenu: Boolean,
    ) {
        if (!isEnabled()) return
        val spec = InputStatsKeys.classify(code, text, keyXlit) ?: return
        val day = LocalDate.now().toString()
        val now = SystemClock.elapsedRealtime()
        val dimension = schemaId.ifEmpty { InputStats.UNKNOWN_SCHEMA_ID }
        val digit = spec.keyIds.singleOrNull()?.singleOrNull()?.isDigit() == true
        val isCodingKey = spec.isCodeCandidate && !asciiMode && !(digit && hasMenu)
        val isShift = spec.keyIds == listOf(InputStatsKeys.SHIFT)
        val isKeyPress = spec.isTypingKey || isShift

        val shouldFlush = synchronized(lock) {
            if (isKeyPress) {
                val gap = now - lastKeyActivityAt
                if (lastKeyActivityAt > 0L && gap in 1..MAX_ACTIVE_GAP_MS) {
                    sessionActiveMs += gap
                    sessionKeyActiveMs += gap
                }
                lastKeyActivityAt = now
                if (isCodingKey) sessionCodingKeys += 1

                val key = DailyKey(day, InputStats.ORIGIN_RIME, dimension, 0)
                pendingDaily.getOrPut(key) { DailyDelta() }.apply {
                    keyPresses += 1
                    if (spec.isTypingKey) {
                        keystrokes += 1
                    }
                }
            }
            spec.keyIds.forEach { keyId ->
                val key = KeyUsageKey(day, keyId)
                pendingKeys[key] = (pendingKeys[key] ?: 0L) + 1L
            }
            pendingDaily.size + pendingSchemas.size + pendingKeys.size >= MAX_PENDING_ROWS
        }
        scheduleFlush()
        if (shouldFlush) flushAsync()
    }

    fun recordVoice(
        text: String,
        source: InputStatsVoiceSource,
        durationMs: Long,
    ) {
        if (!isEnabled()) return
        if (text.isBlank()) return
        val hanCount = InputStatsClassifier.countHan(text)
        val bucket = hanCount.coerceAtMost(InputStatsClassifier.LONG_BUCKET)
        val day = LocalDate.now().toString()
        val normalizedDuration = durationMs.coerceAtLeast(0L)

        val shouldFlush = synchronized(lock) {
            val key = DailyKey(day, source.origin, source.origin, bucket)
            pendingDaily.getOrPut(key) { DailyDelta() }.apply {
                entries += 1
                chars += hanCount
                this.durationMs += normalizedDuration
            }
            pendingDaily.size + pendingSchemas.size >= MAX_PENDING_ROWS
        }
        scheduleFlush()
        if (shouldFlush) flushAsync()
    }

    fun markSchemaUsed(
        schemaId: String,
        schemaName: String,
    ) {
        if (schemaId.isEmpty()) return
        activeSchema.value = ActiveSchema(schemaId, schemaName.ifEmpty { schemaId })
        if (!isEnabled()) return
        val now = System.currentTimeMillis()

        synchronized(lock) {
            val schema = pendingSchemas.getOrPut(schemaId) {
                SchemaDelta(name = schemaName.ifEmpty { schemaId }, lastUsedAt = now)
            }
            schema.name = schemaName.ifEmpty { schema.name }
            schema.lastUsedAt = now
        }
        scheduleFlush()
    }

    fun flushAsync() {
        scope.launch { flush() }
    }

    fun clear() {
        scope.launch {
            flushMutex.withLock {
                synchronized(lock) {
                    pendingDaily.clear()
                    pendingSchemas.clear()
                    pendingKeys.clear()
                    lastCompactedDay = null
                    resetSessionLocked()
                }
                try {
                    val dao = database.inputStatsDao()
                    database.withTransaction {
                        dao.deleteAllDaily()
                        dao.deleteAllSchemas()
                        dao.deleteAllKeyUsage()
                        dao.deleteAllActiveDays()
                    }
                } catch (t: Throwable) {
                    Timber.e(t, "Failed to clear input statistics")
                }
            }
        }
    }

    fun observeSnapshot(): Flow<InputStatsSnapshot> {
        val dao = database.inputStatsDao()
        scope.launch { ensureCompacted() }
        val local =
            combine(
                dao.observeDailyStats(),
                dao.observeSchemaUsage(),
                dao.observeKeyUsage(),
                dao.observeActiveDays(),
            ) { daily, schemas, keys, activeDays ->
                InputStatsMerger.DeviceStats(
                    daily = daily,
                    schemas = schemas,
                    keys = keys,
                    activeDays = activeDays.map { it.day },
                )
            }
        return combine(local, externalStats, activeSchema) { localStats, external, active ->
            val merged = InputStatsMerger.merge(listOf(localStats) + external)
            val snapshot =
                InputStatsSnapshot.build(
                    daily = merged.daily,
                    schemas = merged.schemas,
                    today = LocalDate.now().toString(),
                    keys = merged.keys,
                    activeDays = merged.activeDays,
                )
            snapshot.copy(
                activeSchemaId = active.id,
                activeSchemaName = active.name.ifBlank {
                    snapshot.schemas.maxByOrNull { it.lastUsedAt }?.schemaName.orEmpty()
                },
            )
        }.distinctUntilChanged()
    }

    private suspend fun ensureCompacted() {
        val today = LocalDate.now()
        val todayString = today.toString()
        synchronized(lock) {
            if (lastCompactedDay == todayString) return
        }
        flushMutex.withLock {
            synchronized(lock) {
                if (lastCompactedDay == todayString) return
            }
            try {
                val dao = database.inputStatsDao()
                database.withTransaction {
                    val daily = dao.getAllDaily()
                    val keys = dao.getAllKeyUsage()
                    (daily.map { it.day } + keys.map { it.day })
                        .filter { it.isNotBlank() && it != InputStats.ARCHIVE_DAY }
                        .distinct()
                        .forEach { day -> dao.insertActiveDay(InputStatsActiveDayEntity(day)) }
                    val compacted = InputStatsCompactor.compact(daily, keys, today)
                    dao.deleteAllDaily()
                    dao.deleteAllKeyUsage()
                    compacted.daily.forEach { dao.insertDaily(it) }
                    compacted.keys.forEach { dao.insertKeyUsage(it) }
                }
                synchronized(lock) { lastCompactedDay = todayString }
            } catch (t: Throwable) {
                Timber.e(t, "Failed to compact input statistics")
            }
        }
    }

    private fun resetSessionLocked() {
        lastKeyActivityAt = 0L
        sessionActiveMs = 0L
        sessionKeyActiveMs = 0L
        sessionCodingKeys = 0L
        recentCommits.clear()
    }

    /**
     * Reloads the snapshots written by other devices in the sync directory.
     *
     * Devices are identified by their installation id; snapshots cannot be merged
     * when the local installation id is unknown, because every such device would
     * share the same sync directory.
     */
    suspend fun refreshExternalStats() {
        val installationId = InstallationId.read()
        if (installationId == InstallationId.UNKNOWN) {
            Timber.w("Installation id unavailable, skip merging external input statistics")
            externalStats.value = emptyList()
            return
        }
        externalRefreshMutex.withLock {
            val stats = withContext(Dispatchers.IO) {
                InputStatsSyncStore.readExternalStats(installationId)
            }
            externalStats.value = stats
        }
    }

    /**
     * Writes this device's snapshot to `sync/<installation id>/input_stats.json`.
     */
    suspend fun writeSyncFile(): Result<Unit> {
        val installationId = InstallationId.read()
        if (installationId == InstallationId.UNKNOWN) {
            Timber.w("Installation id unavailable, skip writing input statistics file")
            return Result.failure(IllegalStateException("Installation id unavailable"))
        }
        return runCatching {
            InputStatsSyncStore.writeStatsFile(
                file = InputStatsSyncStore.ownStatsFile(installationId),
                installationId = installationId,
                data = exportBackupData(),
            ).getOrThrow()
        }.onFailure {
            Timber.e(it, "Failed to write input statistics file")
        }
    }

    /**
     * Exports this device's statistics to an arbitrary file, e.g. picked by the user.
     */
    suspend fun exportToFile(file: File): Result<Unit> = runCatching {
        InputStatsSyncStore.writeStatsFile(
            file = file,
            installationId = InstallationId.read(),
            data = exportBackupData(),
        ).getOrThrow()
    }.onFailure {
        Timber.e(it, "Failed to export input statistics")
    }

    /**
     * Replaces this device's statistics with the given statistics file and updates
     * the sync file so that the imported data propagates to other devices.
     */
    suspend fun importFromFile(file: File): Result<Unit> = runCatching {
        val parsed = InputStatsSyncStore.readStatsFile(file).getOrThrow()
        importBackupData(
            InputStatsBackupData(
                daily = parsed.daily,
                schemas = parsed.schemas,
            ),
        )
        writeSyncFile().onFailure {
            Timber.w(it, "Imported input statistics but failed to update sync file")
        }
        Unit
    }.onFailure {
        Timber.e(it, "Failed to import input statistics")
    }

    suspend fun exportBackupData(): InputStatsBackupData {
        flush()
        val dao = database.inputStatsDao()
        return InputStatsBackupData(
            daily = dao.getAllDaily().map { row ->
                InputStatsBackupDaily(
                    day = row.day,
                    origin = row.origin,
                    dimension = row.dimension,
                    bucket = row.bucket,
                    entryCount = row.entryCount,
                    charCount = row.charCount,
                    activeMs = row.activeMs,
                    timedChars = row.timedChars,
                    durationMs = row.durationMs,
                    keystrokeCount = row.keystrokeCount,
                    keyPressCount = row.keyPressCount,
                    keyActiveMs = row.keyActiveMs,
                    codingKeyCount = row.codingKeyCount,
                    codingCharCount = row.codingCharCount,
                    peakSpeedCharsPerMinute = row.peakSpeedCharsPerMinute,
                )
            },
            schemas = dao.getAllSchemas().map { row ->
                InputStatsBackupSchema(
                    schemaId = row.schemaId,
                    schemaName = row.schemaName,
                    entryCount = row.entryCount,
                    charCount = row.charCount,
                    lastUsedAt = row.lastUsedAt,
                )
            },
            keys = dao.getAllKeyUsage().map { row ->
                InputStatsBackupKey(
                    day = row.day,
                    keyId = row.keyId,
                    count = row.count,
                )
            },
            activeDays = dao.getAllActiveDays().map { it.day }.sorted(),
        )
    }

    suspend fun importBackupData(data: InputStatsBackupData) {
        flushMutex.withLock {
            synchronized(lock) {
                pendingDaily.clear()
                pendingSchemas.clear()
                pendingKeys.clear()
                resetSessionLocked()
            }
            val today = LocalDate.now()
            val activeDays =
                (data.activeDays + data.daily.map { it.day } + data.keys.map { it.day })
                    .filter { it.isNotBlank() && it != InputStats.ARCHIVE_DAY }
                    .distinct()
            val compacted =
                InputStatsCompactor.compact(
                    daily =
                    data.daily.map { row ->
                        InputStatsDailyEntity(
                            day = row.day,
                            origin = row.origin,
                            dimension = row.dimension,
                            bucket = row.bucket,
                            entryCount = row.entryCount,
                            charCount = row.charCount,
                            activeMs = row.activeMs,
                            timedChars = row.timedChars,
                            durationMs = row.durationMs,
                            keystrokeCount = row.keystrokeCount,
                            keyPressCount = row.keyPressCount,
                            keyActiveMs = row.keyActiveMs,
                            codingKeyCount = row.codingKeyCount,
                            codingCharCount = row.codingCharCount,
                            peakSpeedCharsPerMinute = row.peakSpeedCharsPerMinute,
                        )
                    },
                    keys =
                    data.keys.map { row ->
                        InputStatsKeyEntity(
                            day = row.day,
                            keyId = row.keyId,
                            count = row.count,
                        )
                    },
                    today = today,
                )
            val dao = database.inputStatsDao()
            database.withTransaction {
                dao.deleteAllDaily()
                dao.deleteAllSchemas()
                dao.deleteAllKeyUsage()
                dao.deleteAllActiveDays()
                compacted.daily.forEach { dao.insertDaily(it) }
                data.schemas.forEach { row ->
                    dao.insertSchema(
                        InputStatsSchemaEntity(
                            schemaId = row.schemaId,
                            schemaName = row.schemaName,
                            entryCount = row.entryCount,
                            charCount = row.charCount,
                            lastUsedAt = row.lastUsedAt,
                        ),
                    )
                }
                compacted.keys.forEach { dao.insertKeyUsage(it) }
                activeDays.forEach { dao.insertActiveDay(InputStatsActiveDayEntity(it)) }
            }
            synchronized(lock) { lastCompactedDay = today.toString() }
        }
    }

    suspend fun computeFingerprint(): String {
        val data = exportBackupData()
        val content = StringBuilder()
        data.daily
            .sortedWith(
                compareBy<InputStatsBackupDaily> { it.day }
                    .thenBy { it.origin }
                    .thenBy { it.dimension }
                    .thenBy { it.bucket },
            )
            .forEach { row ->
                content
                    .append(row.day).append('\t')
                    .append(row.origin).append('\t')
                    .append(row.dimension).append('\t')
                    .append(row.bucket).append('\t')
                    .append(row.entryCount).append('\t')
                    .append(row.charCount).append('\t')
                    .append(row.activeMs).append('\t')
                    .append(row.timedChars).append('\t')
                    .append(row.durationMs).append('\t')
                    .append(row.keystrokeCount).append('\t')
                    .append(row.keyPressCount).append('\t')
                    .append(row.keyActiveMs).append('\t')
                    .append(row.codingKeyCount).append('\t')
                    .append(row.codingCharCount).append('\t')
                    .append(row.peakSpeedCharsPerMinute).append('\n')
            }
        data.schemas
            .sortedBy { it.schemaId }
            .forEach { row ->
                content
                    .append(row.schemaId).append('\t')
                    .append(row.schemaName).append('\t')
                    .append(row.entryCount).append('\t')
                    .append(row.charCount).append('\t')
                    .append(row.lastUsedAt).append('\n')
            }
        data.keys
            .sortedWith(compareBy<InputStatsBackupKey> { it.day }.thenBy { it.keyId })
            .forEach { row ->
                content
                    .append(row.day).append('\t')
                    .append(row.keyId).append('\t')
                    .append(row.count).append('\n')
            }
        data.activeDays.sorted().forEach { day ->
            content.append('\t').append(day).append('\n')
        }
        return MessageDigest
            .getInstance("SHA-256")
            .digest(content.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun isEnabled(): Boolean = runCatching {
        AppPrefs.defaultInstance().general.inputStatistics.getValue()
    }.getOrDefault(true)

    private fun scheduleFlush() {
        synchronized(lock) {
            if (flushJob?.isActive == true) return
            flushJob = scope.launch {
                delay(FLUSH_DELAY_MS)
                flush()
            }
        }
    }

    private fun hasPending(): Boolean = synchronized(lock) {
        pendingDaily.isNotEmpty() || pendingSchemas.isNotEmpty() || pendingKeys.isNotEmpty()
    }

    private suspend fun flush() {
        flushMutex.withLock {
            val snapshot = synchronized(lock) {
                if (pendingDaily.isEmpty() && pendingSchemas.isEmpty() && pendingKeys.isEmpty()) {
                    flushJob = null
                    return@withLock
                }
                val dailySnapshot = pendingDaily.mapValues { (_, delta) ->
                    DailyDelta(
                        entries = delta.entries,
                        chars = delta.chars,
                        activeMs = delta.activeMs,
                        timedChars = delta.timedChars,
                        durationMs = delta.durationMs,
                        keystrokes = delta.keystrokes,
                        keyPresses = delta.keyPresses,
                        keyActiveMs = delta.keyActiveMs,
                        codingKeys = delta.codingKeys,
                        codingChars = delta.codingChars,
                        peakSpeed = delta.peakSpeed,
                    )
                }
                val schemaSnapshot = pendingSchemas.mapValues { (_, delta) ->
                    SchemaDelta(
                        name = delta.name,
                        entries = delta.entries,
                        chars = delta.chars,
                        lastUsedAt = delta.lastUsedAt,
                    )
                }
                val keySnapshot = pendingKeys.toMap()
                pendingDaily.clear()
                pendingSchemas.clear()
                pendingKeys.clear()
                Triple(dailySnapshot, schemaSnapshot, keySnapshot)
            }
            val (daily, schemas, keys) = snapshot

            try {
                val dao = database.inputStatsDao()
                database.withTransaction {
                    daily.keys
                        .map { it.day }
                        .filter { it.isNotBlank() && it != InputStats.ARCHIVE_DAY }
                        .distinct()
                        .forEach { day -> dao.insertActiveDay(InputStatsActiveDayEntity(day)) }
                    daily.forEach { (key, delta) ->
                        val updated = dao.updateDaily(
                            day = key.day,
                            origin = key.origin,
                            dimension = key.dimension,
                            bucket = key.bucket,
                            entryCount = delta.entries,
                            charCount = delta.chars,
                            activeMs = delta.activeMs,
                            timedChars = delta.timedChars,
                            durationMs = delta.durationMs,
                            keystrokeCount = delta.keystrokes,
                            keyPressCount = delta.keyPresses,
                            keyActiveMs = delta.keyActiveMs,
                            codingKeyCount = delta.codingKeys,
                            codingCharCount = delta.codingChars,
                            peakSpeed = delta.peakSpeed,
                        )
                        if (updated == 0) {
                            dao.insertDaily(
                                InputStatsDailyEntity(
                                    day = key.day,
                                    origin = key.origin,
                                    dimension = key.dimension,
                                    bucket = key.bucket,
                                    entryCount = delta.entries,
                                    charCount = delta.chars,
                                    activeMs = delta.activeMs,
                                    timedChars = delta.timedChars,
                                    durationMs = delta.durationMs,
                                    keystrokeCount = delta.keystrokes,
                                    keyPressCount = delta.keyPresses,
                                    keyActiveMs = delta.keyActiveMs,
                                    codingKeyCount = delta.codingKeys,
                                    codingCharCount = delta.codingChars,
                                    peakSpeedCharsPerMinute = delta.peakSpeed,
                                ),
                            )
                        }
                    }
                    schemas.forEach { (schemaId, delta) ->
                        val updated = dao.updateSchema(
                            schemaId = schemaId,
                            schemaName = delta.name,
                            entryCount = delta.entries,
                            charCount = delta.chars,
                            lastUsedAt = delta.lastUsedAt,
                        )
                        if (updated == 0) {
                            dao.insertSchema(
                                InputStatsSchemaEntity(
                                    schemaId = schemaId,
                                    schemaName = delta.name,
                                    entryCount = delta.entries,
                                    charCount = delta.chars,
                                    lastUsedAt = delta.lastUsedAt,
                                ),
                            )
                        }
                    }
                    keys.forEach { (key, count) ->
                        val updated = dao.updateKeyUsage(key.day, key.keyId, count)
                        if (updated == 0) {
                            dao.insertKeyUsage(
                                InputStatsKeyEntity(
                                    day = key.day,
                                    keyId = key.keyId,
                                    count = count,
                                ),
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                Timber.e(t, "Failed to flush input statistics")
                synchronized(lock) {
                    daily.forEach { (key, delta) ->
                        pendingDaily.getOrPut(key) { DailyDelta() }.apply {
                            entries += delta.entries
                            chars += delta.chars
                            activeMs += delta.activeMs
                            timedChars += delta.timedChars
                            durationMs += delta.durationMs
                            keystrokes += delta.keystrokes
                            keyPresses += delta.keyPresses
                            keyActiveMs += delta.keyActiveMs
                            codingKeys += delta.codingKeys
                            codingChars += delta.codingChars
                            peakSpeed = maxOf(peakSpeed, delta.peakSpeed)
                        }
                    }
                    schemas.forEach { (schemaId, delta) ->
                        pendingSchemas.getOrPut(schemaId) {
                            SchemaDelta(name = delta.name, lastUsedAt = delta.lastUsedAt)
                        }.apply {
                            name = delta.name
                            entries += delta.entries
                            chars += delta.chars
                            lastUsedAt = maxOf(lastUsedAt, delta.lastUsedAt)
                        }
                    }
                    keys.forEach { (key, count) ->
                        pendingKeys[key] = (pendingKeys[key] ?: 0L) + count
                    }
                }
            } finally {
                synchronized(lock) { flushJob = null }
            }
        }

        ensureCompacted()
        if (hasPending()) scheduleFlush()
    }
}
