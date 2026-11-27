package com.pulseengine.heartmonitor.ui

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pulseengine.heartmonitor.data.ExerciseDao
import com.pulseengine.heartmonitor.data.ExerciseEntity
import com.pulseengine.heartmonitor.data.DiveSplitRecord
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.data.PersonalRecordCategory
import com.pulseengine.heartmonitor.data.PersonalRecordEntity
import com.pulseengine.heartmonitor.data.PersonalRecordRules
import com.pulseengine.heartmonitor.ui.screens.ExerciseRecord
import com.pulseengine.heartmonitor.sync.CloudSyncScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExerciseState {
    IDLE, COUNTDOWN, BREATH_UP, RUNNING, FINISHED
}

enum class Co2Difficulty(val label: String, val startingRecoverySeconds: Long) {
    EASY("Easy", 85L),
    NORMAL("Normal", 80L),
    HARD("Hard", 75L)
}

enum class ApneaTablePhase {
    IDLE, START_COUNTDOWN, BREATH_HOLD, RECOVERY, COMPLETE
}

class ExerciseViewModel(private val dao: ExerciseDao, private val appContext: Context) : ViewModel() {
    private val TAG = "ExerciseViewModel"
    private val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    private val _savedExerciseSummary = MutableStateFlow<ExerciseEntity?>(null)
    val savedExerciseSummary: StateFlow<ExerciseEntity?> = _savedExerciseSummary.asStateFlow()

    fun dismissExerciseSummary() {
        _savedExerciseSummary.value = null
    }

    val allExercises: StateFlow<List<ExerciseRecord>> = dao.getAllExercises()
        .map { entities ->
            entities.map { entity ->
                val hours = entity.durationSeconds / 3600
                val minutes = (entity.durationSeconds % 3600) / 60
                val seconds = entity.durationSeconds % 60
                val durationStr = if (hours > 0) {
                    String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
                } else {
                    String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
                }

                ExerciseRecord(
                    id = entity.id,
                    name = entity.name,
                    date = dateFormatter.format(Date(entity.dateMillis)),
                    dateMillis = entity.dateMillis,
                    duration = durationStr,
                    durationSeconds = entity.durationSeconds,
                    avgHr = entity.avgHr,
                    effort = entity.effort,
                    hrData = entity.hrData,
                    spo2Data = entity.spo2Data,
                    recoveryHrData = entity.recoveryHrData,
                    recoverySpo2Data = entity.recoverySpo2Data,
                    recoveryDurationSeconds = entity.recoveryDurationSeconds,
                    breathUpHrData = entity.breathUpHrData,
                    breathUpSpo2Data = entity.breathUpSpo2Data,
                    apneaTableBreathHoldSplitsSeconds = entity.apneaTableBreathHoldSplitsSeconds,
                    type = entity.exerciseType,
                    isFavorite = entity.isFavorite,
                    favoriteOrder = entity.favoriteOrder,
                    breathUpDurationSeconds = entity.breathUpDurationSeconds,
                    actualBreathHoldSeconds = entity.actualBreathHoldSeconds,
                    sessionStartTimestamp = entity.sessionStartTimestamp,
                    sessionEndTimestamp = entity.sessionEndTimestamp,
                    diveLengthMeters = entity.diveLengthMeters,
                    estimatedDiveLengthMeters = entity.estimatedDiveLengthMeters,
                    divePoolLengthMeters = entity.divePoolLengthMeters,
                    diveSplits = entity.diveSplits
                )
            }
        }
        .onEach { list -> Log.d(TAG, "SESSION_LOAD: Loaded ${list.size} exercises") }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val favoriteExercises: StateFlow<List<ExerciseRecord>> = dao.getFavoriteExercises()
        .map { entities ->
            entities.map { entity ->
                val hours = entity.durationSeconds / 3600
                val minutes = (entity.durationSeconds % 3600) / 60
                val seconds = entity.durationSeconds % 60
                val durationStr = if (hours > 0) {
                    String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
                } else {
                    String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
                }

                ExerciseRecord(
                    id = entity.id,
                    name = entity.name,
                    date = dateFormatter.format(Date(entity.dateMillis)),
                    dateMillis = entity.dateMillis,
                    duration = durationStr,
                    durationSeconds = entity.durationSeconds,
                    avgHr = entity.avgHr,
                    effort = entity.effort,
                    hrData = entity.hrData,
                    spo2Data = entity.spo2Data,
                    recoveryHrData = entity.recoveryHrData,
                    recoverySpo2Data = entity.recoverySpo2Data,
                    recoveryDurationSeconds = entity.recoveryDurationSeconds,
                    breathUpHrData = entity.breathUpHrData,
                    breathUpSpo2Data = entity.breathUpSpo2Data,
                    apneaTableBreathHoldSplitsSeconds = entity.apneaTableBreathHoldSplitsSeconds,
                    type = entity.exerciseType,
                    isFavorite = entity.isFavorite,
                    favoriteOrder = entity.favoriteOrder,
                    breathUpDurationSeconds = entity.breathUpDurationSeconds,
                    actualBreathHoldSeconds = entity.actualBreathHoldSeconds,
                    sessionStartTimestamp = entity.sessionStartTimestamp,
                    sessionEndTimestamp = entity.sessionEndTimestamp,
                    diveLengthMeters = entity.diveLengthMeters,
                    estimatedDiveLengthMeters = entity.estimatedDiveLengthMeters,
                    divePoolLengthMeters = entity.divePoolLengthMeters,
                    diveSplits = entity.diveSplits
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val personalRecords: StateFlow<List<PersonalRecordEntity>> = dao.getPersonalRecords()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _selectedType = MutableStateFlow(ExerciseType.STANDARD)
    val selectedType: StateFlow<ExerciseType> = _selectedType.asStateFlow()

    private val filteredData = combine(dao.getAllExercises(), _selectedType) { entities, type ->
        entities.filter { it.exerciseType == type }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val totalWorkouts: StateFlow<Int> = filteredData
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val avgHr: StateFlow<Int> = filteredData
        .map { if (it.isEmpty()) 0 else it.map { e -> e.avgHr }.average().toInt() }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val avgEffort: StateFlow<Float> = filteredData
        .map { if (it.isEmpty()) 0f else it.map { e -> e.effort }.average().toFloat() }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0f)

    val avgLengthSeconds: StateFlow<Long> = filteredData
        .map { if (it.isEmpty()) 0L else it.map { e -> e.durationSeconds }.average().toLong() }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    val averageDiveSwimSpeedMetersPerSecond: StateFlow<Double?> = filteredData
        .map { sessions ->
            val completedSplits = sessions.flatMap { exercise ->
                val poolLengthMeters = exercise.divePoolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
                exercise.diveSplits
                    .filter { it.endedAtWallTouch && it.swimDurationMillis > 0L }
                    .map { split -> poolLengthMeters to split.swimDurationMillis }
            }
            val totalDistanceMeters = completedSplits.sumOf { (lengthMeters, _) -> lengthMeters.toDouble() }
            val totalSwimSeconds = completedSplits.sumOf { (_, durationMillis) -> durationMillis / 1000.0 }
            (totalDistanceMeters / totalSwimSeconds).takeIf { totalSwimSeconds > 0.0 }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val averageDiveWallRotationSeconds: StateFlow<Double?> = filteredData
        .map { sessions ->
            sessions.flatMap { it.diveSplits }
                .mapNotNull { it.wallRotationMillis?.takeIf { duration -> duration >= 0L } }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.div(1000.0)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val averageDiveLengthMeters: StateFlow<Double?> = filteredData
        .map { sessions ->
            sessions.map { it.diveLengthMeters }.filter { it > 0 }
                .takeIf { it.isNotEmpty() }
                ?.average()
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    private val _exerciseState = MutableStateFlow(ExerciseState.IDLE)
    val exerciseState: StateFlow<ExerciseState> = _exerciseState.asStateFlow()

    private val _timeElapsed = MutableStateFlow(0L)
    val timeElapsed: StateFlow<Long> = _timeElapsed.asStateFlow()

    private val _staBreathHoldElapsed = MutableStateFlow(0L)
    val staBreathHoldElapsed: StateFlow<Long> = _staBreathHoldElapsed.asStateFlow()

    private val _staBreathHoldActive = MutableStateFlow(false)
    val staBreathHoldActive: StateFlow<Boolean> = _staBreathHoldActive.asStateFlow()

    private val _staRecoveryElapsed = MutableStateFlow(0L)
    val staRecoveryElapsed: StateFlow<Long> = _staRecoveryElapsed.asStateFlow()

    private val _staRecoveryActive = MutableStateFlow(false)
    val staRecoveryActive: StateFlow<Boolean> = _staRecoveryActive.asStateFlow()

    private val _apneaTableRound = MutableStateFlow(0)
    val apneaTableRound: StateFlow<Int> = _apneaTableRound.asStateFlow()

    private val _apneaTableBreathHoldSplitsSeconds = MutableStateFlow<List<Long>>(emptyList())

    private val _apneaTablePhase = MutableStateFlow(ApneaTablePhase.IDLE)
    val apneaTablePhase: StateFlow<ApneaTablePhase> = _apneaTablePhase.asStateFlow()

    private val _apneaTableCountdownRemaining = MutableStateFlow(0)
    val apneaTableCountdownRemaining: StateFlow<Int> = _apneaTableCountdownRemaining.asStateFlow()

    private val _apneaTableBreathHoldSeconds = MutableStateFlow(60L)
    val apneaTableBreathHoldSeconds: StateFlow<Long> = _apneaTableBreathHoldSeconds.asStateFlow()

    private val _apneaTableBreathUpSeconds = MutableStateFlow(120L)
    val apneaTableBreathUpSeconds: StateFlow<Long> = _apneaTableBreathUpSeconds.asStateFlow()

    private val _o2RecoverySeconds = MutableStateFlow(120L)
    val o2RecoverySeconds: StateFlow<Long> = _o2RecoverySeconds.asStateFlow()

    private val _co2Difficulty = MutableStateFlow(Co2Difficulty.NORMAL)
    val co2Difficulty: StateFlow<Co2Difficulty> = _co2Difficulty.asStateFlow()

    private val _hrHistory = MutableStateFlow<List<Int>>(emptyList())
    val hrHistory: StateFlow<List<Int>> = _hrHistory.asStateFlow()

    private val _spo2History = MutableStateFlow<List<Int>>(emptyList())
    val spo2History: StateFlow<List<Int>> = _spo2History.asStateFlow()

    private val _recoveryHrHistory = MutableStateFlow<List<Int>>(emptyList())
    private val _recoverySpo2History = MutableStateFlow<List<Int>>(emptyList())
    private val _breathUpHrHistory = MutableStateFlow<List<Int>>(emptyList())
    private val _breathUpSpo2History = MutableStateFlow<List<Int>>(emptyList())

    private val _staBreathHoldStartPromptVisible = MutableStateFlow(false)
    val staBreathHoldStartPromptVisible: StateFlow<Boolean> = _staBreathHoldStartPromptVisible.asStateFlow()

    private val _staBreathHoldStopVisible = MutableStateFlow(false)
    val staBreathHoldStopVisible: StateFlow<Boolean> = _staBreathHoldStopVisible.asStateFlow()

    private val _exerciseName = MutableStateFlow("")
    val exerciseName: StateFlow<String> = _exerciseName.asStateFlow()

    private val _effortScale = MutableStateFlow(5f)
    val effortScale: StateFlow<Float> = _effortScale.asStateFlow()
    
    // STA Enhancements
    private val _breathUpTimer = MutableStateFlow(0L)
    val breathUpTimer: StateFlow<Long> = _breathUpTimer.asStateFlow()

    private val _countdownRemaining = MutableStateFlow(0)
    val countdownRemaining: StateFlow<Int> = _countdownRemaining.asStateFlow()
    
    private val _breathUpSettingSeconds = MutableStateFlow(120L) // Default 2m
    val breathUpSettingSeconds: StateFlow<Long> = _breathUpSettingSeconds.asStateFlow()

    private val _diveAwaitingPushOff = MutableStateFlow(false)
    val diveAwaitingPushOff: StateFlow<Boolean> = _diveAwaitingPushOff.asStateFlow()

    private val _diveLastSplitDurationSeconds = MutableStateFlow<Double?>(null)
    val diveLastSplitDurationSeconds: StateFlow<Double?> = _diveLastSplitDurationSeconds.asStateFlow()

    private val _diveEstimatedSpeedMetersPerSecond = MutableStateFlow<Double?>(null)
    val diveEstimatedSpeedMetersPerSecond: StateFlow<Double?> = _diveEstimatedSpeedMetersPerSecond.asStateFlow()

    private val _diveTotalAverageSpeedMetersPerSecond = MutableStateFlow<Double?>(null)
    val diveTotalAverageSpeedMetersPerSecond: StateFlow<Double?> = _diveTotalAverageSpeedMetersPerSecond.asStateFlow()

    private val _diveLastWallRotationSeconds = MutableStateFlow<Double?>(null)
    val diveLastWallRotationSeconds: StateFlow<Double?> = _diveLastWallRotationSeconds.asStateFlow()

    private val _diveSplits = MutableStateFlow<List<DiveSplitRecord>>(emptyList())
    val diveSplits: StateFlow<List<DiveSplitRecord>> = _diveSplits.asStateFlow()

    private val _diveLengthMeters = MutableStateFlow(0)
    val diveLengthMeters: StateFlow<Int> = _diveLengthMeters.asStateFlow()

    private val _divePoolLengthMeters = MutableStateFlow(25)
    val divePoolLengthMeters: StateFlow<Int> = _divePoolLengthMeters.asStateFlow()

    private val _estimatedDiveLengthMeters = MutableStateFlow(0)
    val estimatedDiveLengthMeters: StateFlow<Int> = _estimatedDiveLengthMeters.asStateFlow()
    
    private var breathUpDurationUsed: Long = 0
    private var actualBreathHoldStart: Long = 0
    private var staBreathHoldStartElapsedRealtime = 0L
    private var staBreathHoldDurationSeconds = 0L
    private var staRecoveryStartElapsedRealtime = 0L
    private var staRecoveryDurationSeconds = 0L
    private var pendingBreathUpAfterCountdown = false

    private var timerJob: Job? = null
    private var tableJob: Job? = null
    private var startTimeMillis = 0L
    private var exerciseStartElapsedRealtime = 0L
    private var diveSegmentStartElapsedRealtime = 0L
    private var diveWallTouchElapsedRealtime = 0L

    fun setBreathUpDuration(seconds: Long) {
        _breathUpSettingSeconds.value = seconds
    }

    fun configureApneaTable(
        breathUpSeconds: Long,
        breathHoldSeconds: Long,
        o2RecoveryDurationSeconds: Long,
        difficulty: Co2Difficulty
    ) {
        _apneaTableBreathUpSeconds.value = breathUpSeconds.coerceIn(0L, 300L)
        _apneaTableBreathHoldSeconds.value = breathHoldSeconds.coerceIn(5L, 300L)
        _o2RecoverySeconds.value = o2RecoveryDurationSeconds.coerceIn(5L, 300L)
        _co2Difficulty.value = difficulty
    }

    fun startExercise(countdownEnabled: Boolean = true) {
        _breathUpHrHistory.value = emptyList()
        _breathUpSpo2History.value = emptyList()
        val selectedType = _selectedType.value
        val breathUpSeconds = if (selectedType == ExerciseType.STA) {
            _breathUpSettingSeconds.value
        } else if (isApneaTableType(selectedType)) {
            _apneaTableBreathUpSeconds.value
        } else {
            0L
        }
        val isApnea = selectedType == ExerciseType.STA || isApneaTableType(selectedType)
        val hasBreathUp = isApnea && breathUpSeconds > 0L
        pendingBreathUpAfterCountdown = hasBreathUp && countdownEnabled
        if (countdownEnabled && !hasBreathUp && !isApnea) {
            startPreExerciseCountdown()
        } else {
            startConfiguredSession()
        }
    }

    private fun startPreExerciseCountdown() {
        Log.i(TAG, "SESSION_START: Pre-exercise countdown")
        _exerciseState.value = ExerciseState.COUNTDOWN
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (remaining in 3 downTo 1) {
                _countdownRemaining.value = remaining
                delay(1000L)
            }
            startConfiguredSession()
        }
    }

    private fun startConfiguredSession() {
        if (pendingBreathUpAfterCountdown) {
            startBreathUp()
        } else if (isApneaTableType(_selectedType.value)) {
            breathUpDurationUsed = 0L
            startApneaTable()
        } else {
            if (_selectedType.value in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2)) breathUpDurationUsed = 0L
            startActiveRecording()
        }
    }

    fun cancelCountdown() {
        timerJob?.cancel()
        _countdownRemaining.value = 0
        _exerciseState.value = ExerciseState.IDLE
    }
    
    private fun startBreathUp() {
        Log.i(TAG, "SESSION_START: Breath-Up Countdown")
        _exerciseState.value = ExerciseState.BREATH_UP
        val configuredBreathUpSeconds = if (isApneaTableType(_selectedType.value)) {
            _apneaTableBreathUpSeconds.value
        } else {
            _breathUpSettingSeconds.value
        }
        _breathUpTimer.value = configuredBreathUpSeconds
        breathUpDurationUsed = configuredBreathUpSeconds
        
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_breathUpTimer.value > 0) {
                delay(1000L)
                _breathUpTimer.value -= 1
            }
            if (isApneaTableType(_selectedType.value)) startApneaTable() else startActiveRecording()
        }
    }

    private fun startApneaTable() {
        if (!isApneaTableType(_selectedType.value)) return
        val breathUpFinished = breathUpDurationUsed > 0L
        startActiveRecording()
        tableJob?.cancel()
        tableJob = viewModelScope.launch {
            val holdDurationSeconds = _apneaTableBreathHoldSeconds.value.coerceAtLeast(5L)
            for (round in 1..7) {
                _apneaTableRound.value = round
                val needsStartCountdown = shouldApneaTableUseStartCountdown(round, breathUpFinished)
                if (needsStartCountdown) {
                    _apneaTablePhase.value = ApneaTablePhase.START_COUNTDOWN
                    for (remaining in 5 downTo 1) {
                        _apneaTableCountdownRemaining.value = remaining
                        delay(1000L)
                    }
                } else {
                    _apneaTableCountdownRemaining.value = 0
                }
                _apneaTableCountdownRemaining.value = 0

                _apneaTablePhase.value = ApneaTablePhase.BREATH_HOLD
                _staBreathHoldElapsed.value = 0L
                val holdStart = SystemClock.elapsedRealtime()
                while (_staBreathHoldElapsed.value < holdDurationSeconds) {
                    _staBreathHoldElapsed.value = ((SystemClock.elapsedRealtime() - holdStart) / 1000L)
                        .coerceIn(0L, holdDurationSeconds)
                    if (_staBreathHoldElapsed.value < holdDurationSeconds) delay(250L)
                }

                apneaTableSplitSecondsAtHoldEnd(
                    round = round,
                    elapsedSeconds = elapsedSecondsSince(exerciseStartElapsedRealtime, SystemClock.elapsedRealtime())
                )?.let { splitSeconds ->
                    _apneaTableBreathHoldSplitsSeconds.value = _apneaTableBreathHoldSplitsSeconds.value + splitSeconds
                }

                if (round < 7) {
                    val recoveryDurationSeconds = apneaTableRecoveryDurationSeconds(
                        type = _selectedType.value,
                        round = round,
                        o2RecoverySeconds = _o2RecoverySeconds.value,
                        co2Difficulty = _co2Difficulty.value
                    ) ?: continue
                    _apneaTablePhase.value = ApneaTablePhase.RECOVERY
                    _staRecoveryElapsed.value = 0L
                    _staRecoveryActive.value = true
                    val recoveryStart = SystemClock.elapsedRealtime()
                    while (_staRecoveryElapsed.value < recoveryDurationSeconds) {
                        _staRecoveryElapsed.value = ((SystemClock.elapsedRealtime() - recoveryStart) / 1000L)
                            .coerceIn(0L, recoveryDurationSeconds)
                        if (_staRecoveryElapsed.value < recoveryDurationSeconds) delay(250L)
                    }
                    _staRecoveryActive.value = false
                }
            }
            _apneaTablePhase.value = ApneaTablePhase.COMPLETE
            stopExercise()
        }
    }

    private fun startActiveRecording() {
        Log.i(TAG, "SESSION_START: Active Recording Mode=${_selectedType.value}")
        _exerciseState.value = ExerciseState.RUNNING
        _timeElapsed.value = 0L
        _staBreathHoldElapsed.value = 0L
        _staBreathHoldActive.value = false
        _staRecoveryElapsed.value = 0L
        _staRecoveryActive.value = false
        _apneaTableRound.value = 0
        _apneaTableBreathHoldSplitsSeconds.value = emptyList()
        _apneaTablePhase.value = ApneaTablePhase.IDLE
        _apneaTableCountdownRemaining.value = 0
        _hrHistory.value = emptyList()
        _spo2History.value = emptyList()
        _recoveryHrHistory.value = emptyList()
        _recoverySpo2History.value = emptyList()
        _exerciseName.value = ""
        _effortScale.value = 5f
        startTimeMillis = System.currentTimeMillis()
        exerciseStartElapsedRealtime = SystemClock.elapsedRealtime()
        actualBreathHoldStart = startTimeMillis
        staBreathHoldStartElapsedRealtime = SystemClock.elapsedRealtime()
        staBreathHoldDurationSeconds = 0L
        staRecoveryStartElapsedRealtime = 0L
        staRecoveryDurationSeconds = 0L
        _staBreathHoldStartPromptVisible.value = _selectedType.value == ExerciseType.STA
        _staBreathHoldStopVisible.value = _selectedType.value == ExerciseType.STA
        diveSegmentStartElapsedRealtime = SystemClock.elapsedRealtime()
        diveWallTouchElapsedRealtime = 0L
        _diveAwaitingPushOff.value = false
        _diveLastSplitDurationSeconds.value = null
        _diveEstimatedSpeedMetersPerSecond.value = null
        _diveTotalAverageSpeedMetersPerSecond.value = null
        _diveLastWallRotationSeconds.value = null
        _diveSplits.value = emptyList()
        _diveLengthMeters.value = 0
        _estimatedDiveLengthMeters.value = 0
        
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _timeElapsed.value = (System.currentTimeMillis() - startTimeMillis) / 1000L
                if (_selectedType.value == ExerciseType.STA) {
                    val nowElapsedRealtime = SystemClock.elapsedRealtime()
                    if (staRecoveryStartElapsedRealtime > 0L) {
                        _staRecoveryElapsed.value = ((nowElapsedRealtime - staRecoveryStartElapsedRealtime) / 1000L).coerceAtLeast(0L)
                    } else {
                        _staBreathHoldElapsed.value = elapsedSecondsSince(staBreathHoldStartElapsedRealtime, nowElapsedRealtime)
                        if (_timeElapsed.value >= 10L) _staBreathHoldStartPromptVisible.value = false
                    }
                }
            }
        }
    }

    fun stopExercise() {
        Log.i(TAG, "SESSION_STOP: HR Samples=${_hrHistory.value.size}, SpO2 Samples=${_spo2History.value.size}")
        if (_selectedType.value == ExerciseType.STA && staRecoveryStartElapsedRealtime == 0L) {
            finishStaBreathHold(SystemClock.elapsedRealtime())
        } else if (_selectedType.value == ExerciseType.STA) {
            staRecoveryDurationSeconds = ((SystemClock.elapsedRealtime() - staRecoveryStartElapsedRealtime) / 1000L).coerceAtLeast(0L)
            _staRecoveryElapsed.value = staRecoveryDurationSeconds
        }
        _staRecoveryActive.value = false
        _staBreathHoldStartPromptVisible.value = false
        _staBreathHoldStopVisible.value = false
        if (isApneaTableType(_selectedType.value)) {
            _apneaTablePhase.value = ApneaTablePhase.COMPLETE
            _apneaTableCountdownRemaining.value = 0
            _staRecoveryActive.value = false
            tableJob?.cancel()
            tableJob = null
        }
        if (_selectedType.value == ExerciseType.DIVE) {
            if (!_diveAwaitingPushOff.value) {
                val finalSplitMillis = (SystemClock.elapsedRealtime() - diveSegmentStartElapsedRealtime).coerceAtLeast(0L)
                if (finalSplitMillis > 0L) {
                    _diveSplits.value = _diveSplits.value + DiveSplitRecord(
                        swimDurationMillis = finalSplitMillis,
                        wallRotationMillis = null,
                        endedAtWallTouch = false
                    )
                }
            }
            val elapsedMillis = (SystemClock.elapsedRealtime() - exerciseStartElapsedRealtime).coerceAtLeast(0L)
            val estimatedLengthMeters = PersonalRecordRules.estimateDiveDistanceMeters(
                elapsedMillis = elapsedMillis,
                splits = _diveSplits.value,
                poolLengthMeters = _divePoolLengthMeters.value
            )
            _estimatedDiveLengthMeters.value = estimatedLengthMeters
            _diveLengthMeters.value = estimatedLengthMeters
        }
        _timeElapsed.value = ((System.currentTimeMillis() - startTimeMillis) / 1000L).coerceAtLeast(0L)
        _exerciseState.value = ExerciseState.FINISHED
        timerJob?.cancel()
    }

    fun addHeartRate(hr: Int) {
        if (_exerciseState.value == ExerciseState.RUNNING && _selectedType.value != ExerciseType.STA && hr > 0) {
            val currentList = _hrHistory.value
            if (currentList.isEmpty() || currentList.last() != hr) _hrHistory.value = currentList + hr
        }
    }

    fun addSpO2(spo2: Int) {
        if (_exerciseState.value == ExerciseState.RUNNING && _selectedType.value != ExerciseType.STA && spo2 > 0) {
            val currentList = _spo2History.value
            if (currentList.isEmpty() || currentList.last() != spo2) _spo2History.value = currentList + spo2
        }
    }

    fun recordStaSample(heartRate: Int, spo2: Int?) {
        if (_selectedType.value != ExerciseType.STA) return
        when (_exerciseState.value) {
            ExerciseState.BREATH_UP -> {
                if (heartRate > 0) _breathUpHrHistory.value = _breathUpHrHistory.value + heartRate
                if (spo2 != null && spo2 in 50..100) _breathUpSpo2History.value = _breathUpSpo2History.value + spo2
            }
            ExerciseState.RUNNING -> {
                val inRecovery = staRecoveryStartElapsedRealtime > 0L
                if (heartRate > 0) {
                    if (inRecovery) _recoveryHrHistory.value = _recoveryHrHistory.value + heartRate
                    else _hrHistory.value = _hrHistory.value + heartRate
                }
                if (spo2 != null && spo2 in 50..100) {
                    if (inRecovery) _recoverySpo2History.value = _recoverySpo2History.value + spo2
                    else _spo2History.value = _spo2History.value + spo2
                }
            }
            else -> Unit
        }
    }

    fun setExerciseName(name: String) {
        _exerciseName.value = name
    }

    fun setEffortScale(scale: Float) {
        _effortScale.value = scale
    }

    fun setSelectedType(type: ExerciseType) {
        _selectedType.value = type
    }

    private fun isApneaTableType(type: ExerciseType): Boolean =
        type == ExerciseType.CO2 || type == ExerciseType.O2

    fun markStaBreathHoldStart(currentHeartRate: Int = 0, currentSpO2: Int? = null) {
        if (_exerciseState.value != ExerciseState.RUNNING || _selectedType.value != ExerciseType.STA || !_staBreathHoldStartPromptVisible.value) return
        staBreathHoldStartElapsedRealtime = SystemClock.elapsedRealtime()
        actualBreathHoldStart = System.currentTimeMillis()
        staBreathHoldDurationSeconds = 0L
        _staBreathHoldElapsed.value = 0L
        _staBreathHoldActive.value = true
        _hrHistory.value = emptyList()
        _spo2History.value = emptyList()
        _staBreathHoldStartPromptVisible.value = false
        recordStaSample(currentHeartRate, currentSpO2)
    }

    fun stopStaBreathHold(currentHeartRate: Int = 0, currentSpO2: Int? = null) {
        if (_exerciseState.value != ExerciseState.RUNNING || _selectedType.value != ExerciseType.STA || staRecoveryStartElapsedRealtime > 0L) return
        recordStaSample(currentHeartRate, currentSpO2)
        finishStaBreathHold(SystemClock.elapsedRealtime())
        recordStaSample(currentHeartRate, currentSpO2)
    }

    private fun finishStaBreathHold(nowElapsedRealtime: Long) {
        if (staBreathHoldStartElapsedRealtime == 0L) {
            staBreathHoldStartElapsedRealtime = nowElapsedRealtime
        }
        val breathHoldMillis = (nowElapsedRealtime - staBreathHoldStartElapsedRealtime).coerceAtLeast(0L)
        staBreathHoldDurationSeconds = ((breathHoldMillis + 999L) / 1000L).coerceAtLeast(1L)
        _staBreathHoldElapsed.value = staBreathHoldDurationSeconds
        _staBreathHoldActive.value = false
        staRecoveryStartElapsedRealtime = nowElapsedRealtime
        _staRecoveryElapsed.value = 0L
        _staRecoveryActive.value = true
        _staBreathHoldStartPromptVisible.value = false
        _staBreathHoldStopVisible.value = false
    }

    fun setDivePoolLengthMeters(lengthMeters: Int) {
        if (lengthMeters == 25 || lengthMeters == 50) _divePoolLengthMeters.value = lengthMeters
    }

    fun setDiveLengthMeters(lengthMeters: Int) {
        _diveLengthMeters.value = lengthMeters.coerceIn(0, 100_000)
    }

    fun markDiveWallAction() {
        if (_exerciseState.value != ExerciseState.RUNNING || _selectedType.value != ExerciseType.DIVE) return

        val actionTimeMillis = SystemClock.elapsedRealtime()
        if (!_diveAwaitingPushOff.value) {
            val splitDurationMillis = (actionTimeMillis - diveSegmentStartElapsedRealtime).coerceAtLeast(1L)
            val splitDurationSeconds = splitDurationMillis / 1000.0
            _diveLastSplitDurationSeconds.value = splitDurationSeconds
            _diveEstimatedSpeedMetersPerSecond.value = _divePoolLengthMeters.value / splitDurationSeconds
            diveWallTouchElapsedRealtime = actionTimeMillis
            _diveSplits.value = _diveSplits.value + DiveSplitRecord(
                swimDurationMillis = splitDurationMillis,
                wallRotationMillis = null,
                endedAtWallTouch = true
            )
            _diveAwaitingPushOff.value = true
        } else {
            val rotationDurationMillis = (actionTimeMillis - diveWallTouchElapsedRealtime).coerceAtLeast(0L)
            _diveLastWallRotationSeconds.value = rotationDurationMillis / 1000.0
            val currentSplits = _diveSplits.value
            if (currentSplits.isNotEmpty()) {
                val updatedSplits = currentSplits.dropLast(1) + currentSplits.last().copy(wallRotationMillis = rotationDurationMillis)
                _diveSplits.value = updatedSplits
                _diveTotalAverageSpeedMetersPerSecond.value = PersonalRecordRules
                    .divePerformance(updatedSplits, _divePoolLengthMeters.value)
                    ?.totalAverageSpeedMetersPerSecond
            }
            diveSegmentStartElapsedRealtime = actionTimeMillis
            _diveAwaitingPushOff.value = false
        }
    }

    fun finalizeExercise(currentHeartRate: Int, currentSpO2: Int?) {
        if (_exerciseState.value != ExerciseState.FINISHED) return
        _savedExerciseSummary.value = null
        val nameToSave = if (_exerciseName.value.isBlank()) {
            when(_selectedType.value) {
                ExerciseType.STANDARD -> "Workout"
                ExerciseType.SLEEP -> "Sleep"
                ExerciseType.STA -> "STA Session"
                ExerciseType.CO2 -> "CO2 Session"
                ExerciseType.O2 -> "O2 Session"
                ExerciseType.DIVE -> "Dive"
            }
        } else _exerciseName.value
        
        Log.i(TAG, "SESSION_SAVE: HR=${_hrHistory.value.size}, SpO2=${_spo2History.value.size}")
        
        val endTime = System.currentTimeMillis()
        
        saveExercise(
            name = nameToSave,
            durationSeconds = _timeElapsed.value,
            avgHr = (_hrHistory.value + _recoveryHrHistory.value).takeIf { it.isNotEmpty() }?.average()?.toInt() ?: currentHeartRate,
            effort = _effortScale.value.toInt(),
            hrData = _hrHistory.value,
            spo2Data = _spo2History.value,
            type = _selectedType.value,
            breathUpDuration = if (_selectedType.value in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2)) breathUpDurationUsed else 0,
            actualBreathHold = if (_selectedType.value == ExerciseType.STA) staBreathHoldDurationSeconds else 0,
            startTime = actualBreathHoldStart,
            endTime = endTime,
            diveLengthMeters = if (_selectedType.value == ExerciseType.DIVE) _diveLengthMeters.value else 0,
            estimatedDiveLengthMeters = if (_selectedType.value == ExerciseType.DIVE) _estimatedDiveLengthMeters.value else 0,
            divePoolLengthMeters = if (_selectedType.value == ExerciseType.DIVE) _divePoolLengthMeters.value else 25,
            diveSplits = if (_selectedType.value == ExerciseType.DIVE) _diveSplits.value.toList() else emptyList(),
            recoveryHrData = if (_selectedType.value == ExerciseType.STA) _recoveryHrHistory.value.toList() else emptyList(),
            recoverySpo2Data = if (_selectedType.value == ExerciseType.STA) _recoverySpo2History.value.toList() else emptyList(),
            recoveryDuration = if (_selectedType.value == ExerciseType.STA) staRecoveryDurationSeconds else 0L,
            breathUpHrData = if (_selectedType.value == ExerciseType.STA) _breathUpHrHistory.value.toList() else emptyList(),
            breathUpSpo2Data = if (_selectedType.value == ExerciseType.STA) _breathUpSpo2History.value.toList() else emptyList(),
            apneaTableBreathHoldSplitsSeconds = if (isApneaTableType(_selectedType.value)) {
                _apneaTableBreathHoldSplitsSeconds.value.toList()
            } else emptyList(),
            onSaved = { saved -> _savedExerciseSummary.value = saved }
        )
        _exerciseState.value = ExerciseState.IDLE
        _exerciseName.value = ""
        _effortScale.value = 5f
        _hrHistory.value = emptyList()
        _spo2History.value = emptyList()
        _recoveryHrHistory.value = emptyList()
        _recoverySpo2History.value = emptyList()
        _breathUpHrHistory.value = emptyList()
        _breathUpSpo2History.value = emptyList()
        _apneaTableBreathHoldSplitsSeconds.value = emptyList()
    }

    fun saveExercise(
        name: String, 
        durationSeconds: Long, 
        avgHr: Int, 
        effort: Int, 
        hrData: List<Int> = emptyList(), 
        spo2Data: List<Int> = emptyList(), 
        type: ExerciseType = ExerciseType.STANDARD,
        breathUpDuration: Long = 0,
        actualBreathHold: Long = 0,
        startTime: Long = 0,
        endTime: Long = 0,
        diveLengthMeters: Int = 0,
        estimatedDiveLengthMeters: Int = 0,
        divePoolLengthMeters: Int = 25,
        diveSplits: List<DiveSplitRecord> = emptyList(),
        recoveryHrData: List<Int> = emptyList(),
        recoverySpo2Data: List<Int> = emptyList(),
        recoveryDuration: Long = 0,
        breathUpHrData: List<Int> = emptyList(),
        breathUpSpo2Data: List<Int> = emptyList(),
        apneaTableBreathHoldSplitsSeconds: List<Long> = emptyList(),
        onSaved: ((ExerciseEntity) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = ExerciseEntity(
                name = name,
                syncUpdatedAtMillis = now,
                dateMillis = System.currentTimeMillis(),
                durationSeconds = durationSeconds,
                avgHr = avgHr,
                effort = effort,
                hrData = hrData,
                spo2Data = spo2Data,
                exerciseType = type,
                breathUpDurationSeconds = breathUpDuration,
                actualBreathHoldSeconds = actualBreathHold,
                sessionStartTimestamp = startTime,
                sessionEndTimestamp = endTime,
                diveLengthMeters = diveLengthMeters,
                estimatedDiveLengthMeters = estimatedDiveLengthMeters,
                divePoolLengthMeters = divePoolLengthMeters,
                diveSplits = diveSplits,
                recoveryHrData = recoveryHrData,
                recoverySpo2Data = recoverySpo2Data,
                recoveryDurationSeconds = recoveryDuration,
                breathUpHrData = breathUpHrData,
                breathUpSpo2Data = breathUpSpo2Data,
                apneaTableBreathHoldSplitsSeconds = apneaTableBreathHoldSplitsSeconds
            )
            val insertedId = dao.insertExercise(entity)
            onSaved?.invoke(entity.copy(id = insertedId.toInt()))
            CloudSyncScheduler.enqueue(appContext)
        }
    }

    fun deleteExercise(id: Int) {
        viewModelScope.launch {
            dao.deleteExerciseById(id)
            CloudSyncScheduler.enqueue(appContext)
        }
    }

    fun savePersonalRecord(
        category: PersonalRecordCategory,
        value: Long,
        recordedAtMillis: Long = System.currentTimeMillis(),
        exerciseId: Int? = null,
        notes: String = "",
        diveTimeSeconds: Long? = null
    ) {
        if (value <= 0L) return
        viewModelScope.launch {
            dao.replacePersonalRecord(
                PersonalRecordEntity(
                    category = category,
                    value = value,
                    recordedAtMillis = recordedAtMillis,
                    exerciseId = exerciseId,
                    notes = notes.trim(),
                    diveTimeSeconds = diveTimeSeconds?.takeIf { it > 0L }
                )
            )
        }
    }

    fun deletePersonalRecord(category: PersonalRecordCategory) {
        viewModelScope.launch { dao.deletePersonalRecord(category) }
    }

    fun updateExercise(id: Int, name: String, effort: Int, type: ExerciseType) {
        viewModelScope.launch {
            dao.updateExerciseDetails(id, name, effort, type, System.currentTimeMillis())
            CloudSyncScheduler.enqueue(appContext)
        }
    }

    fun toggleFavorite(id: Int, isFavorite: Boolean) {
        viewModelScope.launch {
            if (isFavorite) {
                val maxOrder = dao.getMaxFavoriteOrder() ?: -1
                dao.updateFavoriteOrder(id, maxOrder + 1, System.currentTimeMillis())
            }
            dao.updateFavoriteStatus(id, isFavorite, System.currentTimeMillis())
            CloudSyncScheduler.enqueue(appContext)
        }
    }

    fun updateFavoriteOrder(id: Int, newOrder: Int) {
        viewModelScope.launch {
            dao.updateFavoriteOrder(id, newOrder, System.currentTimeMillis())
            CloudSyncScheduler.enqueue(appContext)
        }
    }
}

class ExerciseViewModelFactory(
    private val dao: ExerciseDao,
    private val appContext: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExerciseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ExerciseViewModel(dao, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
