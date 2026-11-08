package com.pulseengine.heartmonitor.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pulseengine.heartmonitor.data.ExerciseDao
import com.pulseengine.heartmonitor.data.ExerciseEntity
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.ui.screens.ExerciseRecord
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExerciseState {
    IDLE, BREATH_UP, RUNNING, FINISHED
}

class ExerciseViewModel(private val dao: ExerciseDao) : ViewModel() {
    private val TAG = "ExerciseViewModel"
    private val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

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
                    duration = durationStr,
                    durationSeconds = entity.durationSeconds,
                    avgHr = entity.avgHr,
                    effort = entity.effort,
                    hrData = entity.hrData,
                    spo2Data = entity.spo2Data,
                    type = entity.exerciseType,
                    isFavorite = entity.isFavorite,
                    favoriteOrder = entity.favoriteOrder,
                    breathUpDurationSeconds = entity.breathUpDurationSeconds,
                    actualBreathHoldSeconds = entity.actualBreathHoldSeconds,
                    sessionStartTimestamp = entity.sessionStartTimestamp,
                    sessionEndTimestamp = entity.sessionEndTimestamp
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
                    duration = durationStr,
                    durationSeconds = entity.durationSeconds,
                    avgHr = entity.avgHr,
                    effort = entity.effort,
                    hrData = entity.hrData,
                    spo2Data = entity.spo2Data,
                    type = entity.exerciseType,
                    isFavorite = entity.isFavorite,
                    favoriteOrder = entity.favoriteOrder,
                    breathUpDurationSeconds = entity.breathUpDurationSeconds,
                    actualBreathHoldSeconds = entity.actualBreathHoldSeconds,
                    sessionStartTimestamp = entity.sessionStartTimestamp,
                    sessionEndTimestamp = entity.sessionEndTimestamp
                )
            }
        }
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

    private val _exerciseState = MutableStateFlow(ExerciseState.IDLE)
    val exerciseState: StateFlow<ExerciseState> = _exerciseState.asStateFlow()

    private val _timeElapsed = MutableStateFlow(0L)
    val timeElapsed: StateFlow<Long> = _timeElapsed.asStateFlow()

    private val _hrHistory = MutableStateFlow<List<Int>>(emptyList())
    val hrHistory: StateFlow<List<Int>> = _hrHistory.asStateFlow()

    private val _spo2History = MutableStateFlow<List<Int>>(emptyList())
    val spo2History: StateFlow<List<Int>> = _spo2History.asStateFlow()

    private val _exerciseName = MutableStateFlow("")
    val exerciseName: StateFlow<String> = _exerciseName.asStateFlow()

    private val _effortScale = MutableStateFlow(5f)
    val effortScale: StateFlow<Float> = _effortScale.asStateFlow()
    
    // STA Enhancements
    private val _breathUpTimer = MutableStateFlow(0L)
    val breathUpTimer: StateFlow<Long> = _breathUpTimer.asStateFlow()
    
    private val _breathUpSettingSeconds = MutableStateFlow(120L) // Default 2m
    val breathUpSettingSeconds: StateFlow<Long> = _breathUpSettingSeconds.asStateFlow()
    
    private var breathUpDurationUsed: Long = 0
    private var actualBreathHoldStart: Long = 0

    private var timerJob: Job? = null
    private var startTimeMillis = 0L

    fun setBreathUpDuration(seconds: Long) {
        _breathUpSettingSeconds.value = seconds
    }

    fun startExercise() {
        if (_selectedType.value == ExerciseType.STA) {
            startBreathUp()
        } else {
            startActiveRecording()
        }
    }
    
    private fun startBreathUp() {
        Log.i(TAG, "SESSION_START: Breath-Up Countdown")
        _exerciseState.value = ExerciseState.BREATH_UP
        _breathUpTimer.value = _breathUpSettingSeconds.value
        breathUpDurationUsed = _breathUpSettingSeconds.value
        
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_breathUpTimer.value > 0) {
                delay(1000L)
                _breathUpTimer.value -= 1
            }
            startActiveRecording()
        }
    }

    private fun startActiveRecording() {
        Log.i(TAG, "SESSION_START: Active Recording Mode=${_selectedType.value}")
        _exerciseState.value = ExerciseState.RUNNING
        _timeElapsed.value = 0L
        _hrHistory.value = emptyList()
        _spo2History.value = emptyList()
        _exerciseName.value = ""
        _effortScale.value = 5f
        startTimeMillis = System.currentTimeMillis()
        actualBreathHoldStart = startTimeMillis
        
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _timeElapsed.value = (System.currentTimeMillis() - startTimeMillis) / 1000L
            }
        }
    }

    fun stopExercise() {
        Log.i(TAG, "SESSION_STOP: HR Samples=${_hrHistory.value.size}, SpO2 Samples=${_spo2History.value.size}")
        _exerciseState.value = ExerciseState.FINISHED
        timerJob?.cancel()
    }

    fun addHeartRate(hr: Int) {
        if (_exerciseState.value == ExerciseState.RUNNING && hr > 0) {
            val currentList = _hrHistory.value
            if (currentList.isEmpty() || currentList.last() != hr) {
                _hrHistory.value = currentList + hr
                
                // If in STA mode, we need to keep SpO2 list in sync
                if (_selectedType.value == ExerciseType.STA) {
                    val currentSpo2List = _spo2History.value
                    if (currentSpo2List.isNotEmpty()) {
                        val lastSpo2 = currentSpo2List.last()
                        _spo2History.value = currentSpo2List + lastSpo2
                    }
                }
            }
        }
    }

    fun addSpO2(spo2: Int) {
        if (_exerciseState.value == ExerciseState.RUNNING && spo2 > 0) {
            val currentList = _spo2History.value
            if (currentList.isEmpty() || currentList.last() != spo2) {
                _spo2History.value = currentList + spo2
                Log.v(TAG, "SP02_SAMPLE_ADDED: value=$spo2 totalSamples=${_spo2History.value.size}")
                
                // Keep HR list in sync for STA mode
                if (_selectedType.value == ExerciseType.STA) {
                    val currentHrList = _hrHistory.value
                    if (currentHrList.isNotEmpty()) {
                        val lastHr = currentHrList.last()
                        _hrHistory.value = currentHrList + lastHr
                    }
                }
            }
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

    fun finalizeExercise(currentHeartRate: Int, currentSpO2: Int?) {
        val nameToSave = if (_exerciseName.value.isBlank()) {
            when(_selectedType.value) {
                ExerciseType.STANDARD -> "Workout"
                ExerciseType.SLEEP -> "Sleep"
                ExerciseType.STA -> "STA Session"
            }
        } else _exerciseName.value
        
        Log.i(TAG, "SESSION_SAVE: HR=${_hrHistory.value.size}, SpO2=${_spo2History.value.size}")
        
        val endTime = System.currentTimeMillis()
        
        saveExercise(
            name = nameToSave,
            durationSeconds = _timeElapsed.value,
            avgHr = if (_hrHistory.value.isNotEmpty()) _hrHistory.value.average().toInt() else currentHeartRate,
            effort = _effortScale.value.toInt(),
            hrData = _hrHistory.value,
            spo2Data = _spo2History.value,
            type = _selectedType.value,
            breathUpDuration = if (_selectedType.value == ExerciseType.STA) breathUpDurationUsed else 0,
            actualBreathHold = if (_selectedType.value == ExerciseType.STA) _timeElapsed.value else 0,
            startTime = actualBreathHoldStart,
            endTime = endTime
        )
        _exerciseState.value = ExerciseState.IDLE
        _exerciseName.value = ""
        _effortScale.value = 5f
        _hrHistory.value = emptyList()
        _spo2History.value = emptyList()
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
        endTime: Long = 0
    ) {
        viewModelScope.launch {
            val entity = ExerciseEntity(
                name = name,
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
                sessionEndTimestamp = endTime
            )
            dao.insertExercise(entity)
        }
    }

    fun deleteExercise(id: Int) {
        viewModelScope.launch {
            dao.deleteExerciseById(id)
        }
    }

    fun updateExercise(id: Int, name: String, effort: Int, type: ExerciseType) {
        viewModelScope.launch {
            dao.updateExerciseDetails(id, name, effort, type)
        }
    }

    fun toggleFavorite(id: Int, isFavorite: Boolean) {
        viewModelScope.launch {
            if (isFavorite) {
                val maxOrder = dao.getMaxFavoriteOrder() ?: -1
                dao.updateFavoriteOrder(id, maxOrder + 1)
            }
            dao.updateFavoriteStatus(id, isFavorite)
        }
    }

    fun updateFavoriteOrder(id: Int, newOrder: Int) {
        viewModelScope.launch {
            dao.updateFavoriteOrder(id, newOrder)
        }
    }
}

class ExerciseViewModelFactory(private val dao: ExerciseDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExerciseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ExerciseViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
