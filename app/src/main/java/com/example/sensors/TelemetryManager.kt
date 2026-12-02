package com.example.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.sqrt

enum class HandStabilityState {
    HUMAN_HAND_VERIFIED,
    HIGH_MOTION,
    STATIC_CALIBRATING
}

data class TelemetryState(
    val utcTimeFormatted: String = "--:--:-- UTC",
    val utcIsoTimestamp: String = "",
    val localTimeFormatted: String = "--:--:--",
    val epochMs: Long = 0L,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val locationStatus: String = "GPS STANDBY",
    val hasLocationPermission: Boolean = false,
    val gyroRmsRadSec: Float = 0f,
    val gyroWaveform: List<Float> = List(24) { 0f },
    val handStability: HandStabilityState = HandStabilityState.STATIC_CALIBRATING,
    val gyroStatusLabel: String = "CALIBRATING",
    val hasHardwareGyro: Boolean = true
)

class TelemetryManager(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _state = MutableStateFlow(TelemetryState())
    val state: StateFlow<TelemetryState> = _state.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Default)
    private var clockJob: Job? = null
    private var sensorsRegistered = false
    private var locationRegistered = false

    private val rmsWindow = ArrayDeque<Float>(30)
    private val waveformWindow = ArrayDeque<Float>(24)
    private var lastAccelMag: Float? = null

    private val utcFormat = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val utcIsoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val localFormat = SimpleDateFormat("HH:mm:ss z", Locale.getDefault())

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val mag = when (event.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    sqrt(x * x + y * y + z * z)
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val curr = sqrt(x * x + y * y + z * z)
                    val delta = lastAccelMag?.let { kotlin.math.abs(curr - it) } ?: 0f
                    lastAccelMag = curr
                    delta * 0.35f
                }
                else -> return
            }
            pushMotionSample(mag)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            updateLocation(location)
        }
    }

    fun start() {
        startClock()
        startMotionSensors()
        refreshLocationTracking()
    }

    fun stop() {
        clockJob?.cancel()
        clockJob = null
        if (sensorsRegistered) {
            sensorManager.unregisterListener(sensorListener)
            sensorsRegistered = false
        }
        if (locationRegistered) {
            try {
                locationManager.removeUpdates(locationListener)
            } catch (_: SecurityException) {
            }
            locationRegistered = false
        }
    }

    private fun startClock() {
        if (clockJob?.isActive == true) return
        clockJob = scope.launch {
            while (isActive) {
                val nowMs = System.currentTimeMillis()
                val now = Date(nowMs)
                _state.update {
                    it.copy(
                        utcTimeFormatted = utcFormat.format(now),
                        utcIsoTimestamp = utcIsoFormat.format(now),
                        localTimeFormatted = localFormat.format(now),
                        epochMs = nowMs
                    )
                }
                delay(250L)
            }
        }
    }

    private fun startMotionSensors() {
        if (sensorsRegistered) return
        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val activeSensor = gyro ?: accel
        _state.update { it.copy(hasHardwareGyro = gyro != null) }
        if (activeSensor != null) {
            sensorManager.registerListener(
                sensorListener,
                activeSensor,
                SensorManager.SENSOR_DELAY_UI
            )
            sensorsRegistered = true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshLocationTracking() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            _state.update {
                it.copy(
                    hasLocationPermission = false,
                    locationStatus = "GPS PERMISSION DENIED"
                )
            }
            return
        }

        _state.update { it.copy(hasLocationPermission = true) }

        val providers = buildList {
            if (fineGranted && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
        }

        var latestKnown: Location? = null
        for (provider in providers) {
            try {
                val last = locationManager.getLastKnownLocation(provider)
                if (last != null && (latestKnown == null || last.time > latestKnown.time)) {
                    latestKnown = last
                }
            } catch (_: Exception) {
            }
        }
        if (latestKnown != null) {
            updateLocation(latestKnown)
        } else {
            _state.update {
                it.copy(
                    locationStatus = if (fineGranted) "ACQUIRING GPS LOCK..." else "COARSE LOCK..."
                )
            }
        }

        if (!locationRegistered) {
            for (provider in providers) {
                try {
                    locationManager.requestLocationUpdates(
                        provider,
                        3000L,
                        2f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                    locationRegistered = true
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun updateLocation(location: Location) {
        val alt = if (location.hasAltitude()) location.altitude else null
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        _state.update {
            it.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = alt,
                locationStatus = if (fineGranted) "GPS LOCKED" else "COARSE LOCK"
            )
        }
    }

    private fun pushMotionSample(mag: Float) {
        if (rmsWindow.size >= 30) rmsWindow.removeFirst()
        rmsWindow.addLast(mag)

        if (waveformWindow.size >= 24) waveformWindow.removeFirst()
        waveformWindow.addLast(mag.coerceIn(0f, 1.0f))

        var sumSq = 0f
        for (v in rmsWindow) sumSq += v * v
        val rms = sqrt(sumSq / rmsWindow.size.coerceAtLeast(1))

        val stability: HandStabilityState
        val label: String
        when {
            rms < 0.004f -> {
                stability = HandStabilityState.STATIC_CALIBRATING
                label = "STATIC / CALIBRATING"
            }
            rms <= 0.45f -> {
                stability = HandStabilityState.HUMAN_HAND_VERIFIED
                label = "HUMAN HAND VERIFIED"
            }
            else -> {
                stability = HandStabilityState.HIGH_MOTION
                label = "HIGH MOTION"
            }
        }

        _state.update {
            it.copy(
                gyroRmsRadSec = rms,
                gyroWaveform = waveformWindow.toList(),
                handStability = stability,
                gyroStatusLabel = label
            )
        }
    }
}
