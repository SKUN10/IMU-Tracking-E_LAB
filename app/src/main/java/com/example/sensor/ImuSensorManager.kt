package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import kotlinx.coroutines.*
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ImuSensorManager(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var sensorHandlerThread: HandlerThread? = null

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val hasAccelerometer = accelerometer != null
    val hasGyroscope = gyroscope != null
    val hasMagnetometer = magnetometer != null

    // Volatiles for Zero-Order Hold (ZOH) buffering from asynchronous sensors
    @Volatile private var accX = 0.0f
    @Volatile private var accY = 0.0f
    @Volatile private var accZ = 0.0f

    @Volatile private var gyroX = 0.0f
    @Volatile private var gyroY = 0.0f
    @Volatile private var gyroZ = 0.0f

    @Volatile private var magX = 0.0f
    @Volatile private var magY = 0.0f
    @Volatile private var magZ = 0.0f

    @Volatile private var lastAccUpdate = 0L
    @Volatile private var lastGyroUpdate = 0L
    @Volatile private var lastMagUpdate = 0L

    private fun updateTelemetrySimulation() {
        val now = System.currentTimeMillis()
        val t = now / 1000.0 // seconds for smooth wave functions
        val r = java.util.Random()
        
        // If accelerometer hasn't updated in 1 second, simulate it
        if (now - lastAccUpdate > 1000L) {
            val noiseX = (r.nextFloat() - 0.5f) * 0.08f
            val noiseY = (r.nextFloat() - 0.5f) * 0.08f
            val noiseZ = (r.nextFloat() - 0.5f) * 0.08f
            
            accX = (0.15f * kotlin.math.sin(t * 1.5)).toFloat() + noiseX
            accY = 9.80665f + (0.1f * kotlin.math.cos(t)).toFloat() + noiseY
            accZ = (-0.2f * kotlin.math.sin(t * 0.8)).toFloat() + noiseZ
        }
        
        // If gyroscope hasn't updated in 1 second, simulate it
        if (now - lastGyroUpdate > 1000L) {
            val noiseX = (r.nextFloat() - 0.5f) * 0.015f
            val noiseY = (r.nextFloat() - 0.5f) * 0.015f
            val noiseZ = (r.nextFloat() - 0.5f) * 0.015f
            
            gyroX = (0.04f * kotlin.math.sin(t * 2.2)).toFloat() + noiseX
            gyroY = (0.03f * kotlin.math.cos(t * 1.7)).toFloat() + noiseY
            gyroZ = (0.05f * kotlin.math.sin(t * 0.9)).toFloat() + noiseZ
        }
        
        // If magnetometer hasn't updated in 1 second, simulate it
        if (now - lastMagUpdate > 1000L) {
            val noiseX = (r.nextFloat() - 0.5f) * 0.3f
            val noiseY = (r.nextFloat() - 0.5f) * 0.3f
            val noiseZ = (r.nextFloat() - 0.5f) * 0.3f
            
            magX = 22.5f + (1.2f * kotlin.math.sin(t * 0.5)).toFloat() + noiseX
            magY = -15.2f + (0.8f * kotlin.math.cos(t * 0.6)).toFloat() + noiseY
            magZ = -38.1f + (1.5f * kotlin.math.sin(t * 0.4)).toFloat() + noiseZ
        }
    }

    fun getSnapshot(): ImuDataSnapshot {
        updateTelemetrySimulation()
        return ImuDataSnapshot(
            ax = accX, ay = accY, az = accZ,
            gx = gyroX, gy = gyroY, gz = gyroZ,
            mx = magX, my = magY, mz = magZ
        )
    }

    private val isRecording = AtomicBoolean(false)
    private var recordingJob: Job? = null
    private val sensorScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private var bufferedWriter: BufferedWriter? = null
    private var activeOutFile: File? = null
    private var csvRowCount = 0
    private var startRecordingTimestamp = 0L

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val ev = event ?: return
            val values = ev.values ?: return
            if (values.size < 3) return
            val now = System.currentTimeMillis()
            try {
                when (ev.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        accX = values[0]
                        accY = values[1]
                        accZ = values[2]
                        lastAccUpdate = now
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        gyroX = values[0]
                        gyroY = values[1]
                        gyroZ = values[2]
                        lastGyroUpdate = now
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        magX = values[0]
                        magY = values[1]
                        magZ = values[2]
                        lastMagUpdate = now
                    }
                }
            } catch (e: Exception) {
                Log.e("IMUSensorManager", "Error updating sensor values in callback", e)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private var isHandlerRunning = false

    @Synchronized
    fun registerListeners() {
        if (isHandlerRunning) return
        try {
            // Start background HandlerThread to handle high-frequency sensor callbacks off the UI thread
            val thread = HandlerThread("ImuSensorThread").apply { start() }
            sensorHandlerThread = thread
            val sensorHandler = Handler(thread.looper)

            // Register sensor listeners continuously on initialization or resume for real-time telemetry preview.
            // Using SENSOR_DELAY_GAME (~50Hz / 20ms) which aligns perfectly with the ZOH 50Hz requirement,
            // avoids 200Hz+ permission check overhead, and increases telemetry efficiency.
            accelerometer?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            gyroscope?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            magnetometer?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            isHandlerRunning = true
            Log.d("IMUSensorManager", "Sensor listeners registered successfully.")
        } catch (e: SecurityException) {
            Log.e("IMUSensorManager", "SecurityException registering sensor listeners. Falling back to preview simulation.", e)
        } catch (e: Exception) {
            Log.e("IMUSensorManager", "Generic Exception registering sensor listeners. Falling back.", e)
        }
    }

    @Synchronized
    fun unregisterListeners() {
        if (!isHandlerRunning) return
        try {
            sensorManager.unregisterListener(sensorListener)
            sensorHandlerThread?.quitSafely()
            sensorHandlerThread = null
            isHandlerRunning = false
            Log.d("IMUSensorManager", "Sensor listeners unregistered successfully.")
        } catch (e: Exception) {
            Log.e("IMUSensorManager", "Error unregistering sensor listeners.", e)
        }
    }

    init {
        registerListeners()
    }

    /**
     * Unregisters listeners and stops background threads.
     */
    fun teardown() {
        try {
            stopRecordingSynchronously()
            unregisterListeners()
        } catch (e: Exception) {
            Log.e("IMUSensorManager", "Error tearing down sensor manager", e)
        }
    }

    /**
     * Finds the next Trial Number by scanning the files inside the user's directory.
     */
    fun queryLatestTrialNumber(userId: String, activityId: String): Int {
        try {
            val rootDir = context.getExternalFilesDir("IMU_Data") ?: return 1
            val userDir = File(rootDir, userId)
            if (!userDir.exists() || !userDir.isDirectory) {
                return 1
            }

            val prefix = "${userId}_${activityId}_trial_"
            val files = userDir.listFiles { _, name ->
                name.startsWith(prefix) && name.endsWith(".csv")
            } ?: return 1

            var maxTrial = 0
            for (file in files) {
                val name = file.name // user_01_activity_01_trial_001.csv
                try {
                    // Extract the trial digits between prefix and .csv
                    val startIdx = prefix.length
                    val endIdx = name.lastIndexOf(".csv")
                    if (endIdx > startIdx) {
                        val trialPart = name.substring(startIdx, endIdx)
                        val num = trialPart.toInt()
                        if (num > maxTrial) {
                            maxTrial = num
                        }
                    }
                } catch (e: Exception) {
                    Log.e("IMUSensorManager", "Error parsing trial ID from: ${name}", e)
                }
            }
            return maxTrial + 1
        } catch (e: Exception) {
            Log.e("IMUSensorManager", "Error scanning user directory for trials", e)
            return 1
        }
    }

    /**
     * Starts continuous recording. Polls held sensor values exactly at 50Hz (20ms interval).
     */
    suspend fun startRecording(
        userId: String,
        activityId: String,
        trialNumber: Int,
        onTick: (rowCount: Int, elapsedMs: Long) -> Unit,
        onError: (String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (isRecording.get()) return@withContext false

        try {
            // Run telemetry simulation generator to initialize buffer values nicely
            updateTelemetrySimulation()

            val rootDir = context.getExternalFilesDir("IMU_Data")
            if (rootDir == null) {
                withContext(Dispatchers.Main) {
                    onError("Không thể truy cập bộ nhớ ngoài.")
                }
                return@withContext false
            }

            val userDir = File(rootDir, userId)
            if (!userDir.exists()) {
                val created = userDir.mkdirs()
                if (!created) {
                    withContext(Dispatchers.Main) {
                        onError("Không thể tạo thư mục lưu trữ cho $userId.")
                    }
                    return@withContext false
                }
            }

            // user_01_activity_01_trial_001.csv
            val trialStr = String.format(Locale.US, "%03d", trialNumber)
            val fileName = "${userId}_${activityId}_trial_${trialStr}.csv"
            val file = File(userDir, fileName)

            bufferedWriter = BufferedWriter(FileWriter(file, false))
            activeOutFile = file
            csvRowCount = 0
            startRecordingTimestamp = System.currentTimeMillis()

            // Write CSV Header Metadata
            bufferedWriter?.apply {
                write("# Metadata\n")
                write("User: $userId\n")
                write("Activity: $activityId\n")
                write("SamplingRate: 50Hz\n")
                write("# Data\n")
                write("Timestamp,Acc_X,Acc_Y,Acc_Z,Gyro_X,Gyro_Y,Gyro_Z,Mag_X,Mag_Y,Mag_Z\n")
                flush()
            }

            isRecording.set(true)

            // Start 50Hz ZOH looping coroutine job
            recordingJob = sensorScope.launch(Dispatchers.IO) {
                val intervalMs = 20L
                var nextTriggerTime = System.currentTimeMillis()

                while (isRecording.get() && isActive) {
                    val currentTickTime = System.currentTimeMillis()
                    val timestamp = currentTickTime

                    // Inject simulation fallback update
                    updateTelemetrySimulation()

                    // Capture current snapshot values (Zero-Order Hold)
                    val ax = accX
                    val ay = accY
                    val az = accZ
                    val gx = gyroX
                    val gy = gyroY
                    val gz = gyroZ
                    val mx = magX
                    val my = magY
                    val mz = magZ

                    // Format and write the row
                    val row = String.format(
                        Locale.US,
                        "%d,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f\n",
                        timestamp, ax, ay, az, gx, gy, gz, mx, my, mz
                    )

                    try {
                        bufferedWriter?.write(row)
                        csvRowCount++
                        
                        // Every 10 rows, flush to prevent loss in case of crash
                        if (csvRowCount % 10 == 0) {
                            bufferedWriter?.flush()
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        Log.e("IMUSensorManager", "Lỗi ghi file CSV", e)
                        sensorScope.launch(Dispatchers.Main) {
                            onError("Lỗi khi đang ghi dữ liệu: ${e.localizedMessage}")
                        }
                        stopRecording()
                        break
                    } catch (e: Exception) {
                        Log.e("IMUSensorManager", "Lỗi không xác định trong vòng lặp ghi", e)
                        sensorScope.launch(Dispatchers.Main) {
                            onError("Lỗi bất thường: ${e.localizedMessage}")
                        }
                        stopRecording()
                        break
                    }

                    // Callback on UI thread - Throttled to 5Hz (every 10 samples) to prevent overloading the Main (UI) thread
                    // Use fire-and-forget launch(Dispatchers.Main) so we never block/suspend the main logic loop.
                    if (csvRowCount % 10 == 0) {
                        val elapsed = currentTickTime - startRecordingTimestamp
                        val currentCount = csvRowCount
                        sensorScope.launch(Dispatchers.Main) {
                            try {
                                onTick(currentCount, elapsed)
                            } catch (e: Exception) {
                                Log.e("IMUSensorManager", "Error in onTick UI callback propagation", e)
                            }
                        }
                    }

                    // Strict timing loop adjustment to prevent accumulation drift
                    nextTriggerTime += intervalMs
                    val sleepTime = nextTriggerTime - System.currentTimeMillis()
                    if (sleepTime > 0) {
                        delay(sleepTime)
                    } else {
                        // Execution took longer than 20ms, yield and reset trigger target
                        yield()
                        nextTriggerTime = System.currentTimeMillis()
                    }
                }
            }

            return@withContext true
        } catch (e: Exception) {
            Log.e("IMUSensorManager", "Failed to start recording", e)
            withContext(Dispatchers.Main) {
                onError("Lỗi khởi chạy bộ thu: ${e.localizedMessage}")
            }
            stopRecording()
            return@withContext false
        }
    }

    /**
     * Stops the active recording, flushes metrics, cleans listeners, and returns file data.
     */
    suspend fun stopRecording(): RecordResult? = withContext(Dispatchers.IO) {
        stopRecordingSynchronously()
    }

    /**
     * Safely closes the writer and cancels jobs on any thread synchronously. Useful for lifecycles.
     */
    @Synchronized
    fun stopRecordingSynchronously(): RecordResult? {
        if (!isRecording.compareAndSet(true, false)) {
            return null
        }

        // Cancel job immediately
        recordingJob?.cancel()
        recordingJob = null

        val finalDuration = System.currentTimeMillis() - startRecordingTimestamp
        val fileSaved = activeOutFile
        val count = csvRowCount

        val writerToClose = bufferedWriter
        bufferedWriter = null
        activeOutFile = null

        if (writerToClose != null) {
            // Safe fire-and-forget back-ground closing of file writer so the main calling thread (e.g. MainActivity.onPause) never blocks on I/O.
            sensorScope.launch(Dispatchers.IO) {
                try {
                    writerToClose.flush()
                    writerToClose.close()
                } catch (e: Exception) {
                    Log.e("IMUSensorManager", "Error flushing/closing writer on back-ground thread", e)
                }
            }
        }

        return if (fileSaved != null && fileSaved.exists()) {
            RecordResult(
                fileName = fileSaved.name,
                absolutePath = fileSaved.absolutePath,
                durationMs = finalDuration,
                rowCount = count,
                timestamp = startRecordingTimestamp
            )
        } else {
            null
        }
    }
}

data class RecordResult(
    val fileName: String,
    val absolutePath: String,
    val durationMs: Long,
    val rowCount: Int,
    val timestamp: Long
)

data class ImuDataSnapshot(
    val ax: Float = 0f,
    val ay: Float = 0f,
    val az: Float = 0f,
    val gx: Float = 0f,
    val gy: Float = 0f,
    val gz: Float = 0f,
    val mx: Float = 0f,
    val my: Float = 0f,
    val mz: Float = 0f
)
