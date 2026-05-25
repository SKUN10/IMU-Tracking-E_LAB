package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.TrialEntity
import com.example.sensor.ImuSensorManager
import com.example.sensor.ImuDataSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("IMU_PREFS", Context.MODE_PRIVATE)
    private val trialDao = AppDatabase.getDatabase(application).trialDao()

    val imuSensorManager = ImuSensorManager(application)

    // Observable states
    val usersList = MutableStateFlow<List<String>>(emptyList())
    val selectedUser = MutableStateFlow("user_01")

    val activitiesList = (1..10).map { String.format(Locale.US, "activity_%02d", it) }
    val selectedActivity = MutableStateFlow("activity_01")

    val isRecordingState = MutableStateFlow(false)
    val currentTrialNumber = MutableStateFlow(1)
    val currentFileName = MutableStateFlow("")

    val elapsedTimeText = MutableStateFlow("00:00")
    val rowCount = MutableStateFlow(0)

    val deviceStatusMessage = MutableStateFlow<String?>(null)
    val errorMessage = MutableStateFlow<String?>(null)

    val realTimeTelemetry = MutableStateFlow(ImuDataSnapshot())

    fun showStatusMessage(msg: String) {
        deviceStatusMessage.value = msg
        viewModelScope.launch {
            kotlinx.coroutines.delay(4000L)
            if (deviceStatusMessage.value == msg) {
                deviceStatusMessage.value = null
            }
        }
    }

    fun showErrorMessage(msg: String) {
        errorMessage.value = msg
        viewModelScope.launch {
            kotlinx.coroutines.delay(5000L)
            if (errorMessage.value == msg) {
                errorMessage.value = null
            }
        }
    }

    // Reactive Log list of trials from Room DB
    val trialHistoryList: StateFlow<List<TrialEntity>> = trialDao.getAllTrials()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        loadUserConfig()
        verifyBackupIntegrity()
        refreshTrialTarget()
        startTelemetryPolling()
    }

    private fun startTelemetryPolling() {
        viewModelScope.launch {
            try {
                while (true) {
                    val snapshot = withContext(Dispatchers.Default) {
                        imuSensorManager.getSnapshot()
                    }
                    realTimeTelemetry.value = snapshot
                    kotlinx.coroutines.delay(100L)
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error in telemetry polling", e)
            }
        }
    }

    private fun loadUserConfig() {
        // Load user IDs. Comma separated list is the safest storage strategy.
        val defaultCsvValue = "user_01"
        val csv = sharedPrefs.getString("users_v2", defaultCsvValue) ?: defaultCsvValue
        val parsed = csv.split(",").filter { it.isNotBlank() }
        usersList.value = if (parsed.isEmpty()) listOf("user_01") else parsed

        val lastUser = sharedPrefs.getString("selected_user", "user_01") ?: "user_01"
        selectedUser.value = if (usersList.value.contains(lastUser)) lastUser else usersList.value.first()

        val lastActivity = sharedPrefs.getString("selected_activity", "activity_01") ?: "activity_01"
        selectedActivity.value = lastActivity
    }

    private fun saveUsersList(list: List<String>) {
        usersList.value = list
        val csv = list.joinToString(",")
        sharedPrefs.edit().putString("users_v2", csv).apply()
    }

    fun addNewUser() {
        if (isRecordingState.value) return

        val currentList = usersList.value
        val nextId = currentList.size + 1
        val newUserStr = String.format(Locale.US, "user_%02d", nextId)

        val updatedList = currentList + newUserStr
        saveUsersList(updatedList)
        selectUser(newUserStr)
    }

    fun selectUser(userId: String) {
        if (isRecordingState.value) return
        selectedUser.value = userId
        sharedPrefs.edit().putString("selected_user", userId).apply()
        refreshTrialTarget()
    }

    fun selectActivity(activityId: String) {
        if (isRecordingState.value) return
        selectedActivity.value = activityId
        sharedPrefs.edit().putString("selected_activity", activityId).apply()
        refreshTrialTarget()
    }

    fun refreshTrialTarget() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = imuSensorManager.queryLatestTrialNumber(
                selectedUser.value,
                selectedActivity.value
            )
            withContext(Dispatchers.Main) {
                currentTrialNumber.value = count
                updatePredictedFilename()
            }
        }
    }

    private fun updatePredictedFilename() {
        val trialStr = String.format(Locale.US, "%03d", currentTrialNumber.value)
        currentFileName.value = "${selectedUser.value}_${selectedActivity.value}_trial_${trialStr}.csv"
    }

    fun startRecordingFlow() {
        if (isRecordingState.value) return
        errorMessage.value = null

        viewModelScope.launch {
            val success = imuSensorManager.startRecording(
                userId = selectedUser.value,
                activityId = selectedActivity.value,
                trialNumber = currentTrialNumber.value,
                onTick = { count, elapsedMs ->
                    rowCount.value = count
                    val secCount = elapsedMs / 1000
                    val min = secCount / 60
                    val sec = secCount % 60
                    elapsedTimeText.value = String.format(Locale.US, "%02d:%02d", min, sec)
                },
                onError = { err ->
                    showErrorMessage(err)
                    isRecordingState.value = false
                }
            )

            if (success) {
                isRecordingState.value = true
            }
        }
    }

    fun stopRecordingFlow() {
        if (!isRecordingState.value) return

        viewModelScope.launch {
            val result = imuSensorManager.stopRecording()
            isRecordingState.value = false

            if (result != null) {
                // Update UI with final exact numbers instantly
                rowCount.value = result.rowCount
                val secCount = result.durationMs / 1000
                val min = secCount / 60
                val sec = secCount % 60
                elapsedTimeText.value = String.format(Locale.US, "%02d:%02d", min, sec)

                // Save results metadata to Room Database
                withContext(Dispatchers.IO) {
                    try {
                        val entity = TrialEntity(
                            userId = selectedUser.value,
                            activityId = selectedActivity.value,
                            trialNumber = currentTrialNumber.value,
                            fileName = result.fileName,
                            savedPath = result.absolutePath,
                            timestamp = result.timestamp,
                            durationMs = result.durationMs,
                            rowCount = result.rowCount
                        )
                        trialDao.insertTrial(entity)
                        
                        withContext(Dispatchers.Main) {
                            showStatusMessage("Đã lưu file thành công: ${result.fileName}")
                            refreshTrialTarget()
                        }
                    } catch (e: Exception) {
                        Log.e("MainViewModel", "Error saving trial to DB", e)
                    }
                }
            } else {
                refreshTrialTarget()
            }
        }
    }

    fun stopRecordingSynchronously() {
        val result = imuSensorManager.stopRecordingSynchronously()
        isRecordingState.value = false
        if (result != null) {
            rowCount.value = result.rowCount
            val secCount = result.durationMs / 1000
            val min = secCount / 60
            val sec = secCount % 60
            elapsedTimeText.value = String.format(Locale.US, "%02d:%02d", min, sec)
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                trialDao.clearAllTrials()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error clearing history", e)
            }
        }
    }

    private fun verifyBackupIntegrity() {
        // Log sensor configurations
        val details = buildString {
            append("Cảm biến bản địa: ")
            append(if (imuSensorManager.hasAccelerometer) "✅ Gia tốc" else "❌ Gia tốc")
            append(", ")
            append(if (imuSensorManager.hasGyroscope) "✅ Con quay" else "❌ Con quay")
            append(", ")
            append(if (imuSensorManager.hasMagnetometer) "✅ Từ trường" else "❌ Từ trường")
        }
        showStatusMessage(details)
    }

    fun dismissStatusMessage() {
        deviceStatusMessage.value = null
    }

    fun dismissErrorMessage() {
        errorMessage.value = null
    }

    fun onResume() {
        try {
            imuSensorManager.registerListeners()
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error in onResume registering sensors", e)
        }
    }

    fun onPause() {
        try {
            imuSensorManager.unregisterListeners()
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error in onPause unregistering sensors", e)
        }
    }

    override fun onCleared() {
        super.onCleared()
        imuSensorManager.teardown()
    }
}
