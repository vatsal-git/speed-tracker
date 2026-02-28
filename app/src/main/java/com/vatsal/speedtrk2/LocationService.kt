package com.vatsal.speedtrk2

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocationService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val locationCallback = object : LocationCallback() {
        val MIN_ACCURACY_METERS = 10
        override fun onLocationResult(locationResult: LocationResult) {
            locationResult.lastLocation?.let {
                if (it.hasAccuracy() && it.accuracy < MIN_ACCURACY_METERS) {
                    _location.value = it
                    _locationLogs.tryEmit(
                        LocationLog(
                            it.latitude,
                            it.longitude,
                            it.speed,
                            System.currentTimeMillis()
                        )
                    )

                    if (it.speed * 3.6 > SPEED_LIMIT_KMPH) {
                        sendSpeedAlertNotification(it.speed)
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannels()
        val notification = NotificationCompat.Builder(this, "location_service_channel")
            .setContentTitle("SpeedTrk 2 is running")
            .setContentText("Tracking your location in the background")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000).build()

        if (ActivityCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
        }

        startForeground(1, notification)

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val locationChannel = NotificationChannel(
                "location_service_channel",
                "Location Service Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val speedAlertChannel = NotificationChannel(
                "speed_alert_channel",
                "Speed Alert Channel",
                NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(locationChannel)
            manager.createNotificationChannel(speedAlertChannel)
        }
    }

    private fun sendSpeedAlertNotification(speed: Float) {
        val speedKmph = speed * 3.6
        val notification = NotificationCompat.Builder(this, "speed_alert_channel")
            .setContentTitle("Speed Alert")
            .setContentText("You have exceeded the speed limit. Your current speed is ${String.format("%.2f", speedKmph)} km/h")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(2, notification)
    }

    companion object {
        const val SPEED_LIMIT_KMPH = 20
        private val _location = MutableStateFlow<android.location.Location?>(null)
        val location = _location.asStateFlow()

        private val _locationLogs = MutableStateFlow<LocationLog?>(null)
        val locationLogs = _locationLogs.asStateFlow()
    }
}