package com.vatsal.speedtrk2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.location.Location
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vatsal.speedtrk2.ui.theme.SpeedTrk2Theme
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpeedTrk2Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LocationTracker(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

data class LocationLog(
    val latitude: Double,
    val longitude: Double,
    val speed: Float,
    val timestamp: Long
)

@Composable
fun LocationTracker(modifier: Modifier = Modifier) {
    val locationInfo by LocationService.location.collectAsState()
    val locationLogs by LocationService.locationLogs.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            val intent = Intent(context, LocationService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            val intent = Intent(context, LocationService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
    val logs = remember { mutableStateListOf<LocationLog>() }
    LaunchedEffect(locationLogs) {
        locationLogs?.let {
            logs.add(0, it)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val speedKmph = (locationInfo?.speed ?: 0f) * 3.6f
                Speedometer(speed = speedKmph, speedLimit = LocationService.SPEED_LIMIT_KMPH)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Latitude", fontWeight = FontWeight.Bold)
                        Text(text = String.format("%.4f", locationInfo?.latitude ?: 0.0))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Longitude", fontWeight = FontWeight.Bold)
                        Text(text = String.format("%.4f", locationInfo?.longitude ?: 0.0))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(text = "Time", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(text = "Lat", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(text = "Lon", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(text = "Speed", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                }
            }
            items(logs) { log ->
                val speedKmph = log.speed * 3.6
                val rowColor = if (speedKmph < LocationService.SPEED_LIMIT_KMPH) Color.Green.copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color.LightGray),
                    colors = CardDefaults.cardColors(containerColor = rowColor)
                ) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Text(text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp)), modifier = Modifier.weight(1f))
                        Text(text = String.format("%.4f", log.latitude), modifier = Modifier.weight(1f))
                        Text(text = String.format("%.4f", log.longitude), modifier = Modifier.weight(1f))
                        Text(text = "${String.format("%.2f", speedKmph)} km/h", modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun Speedometer(speed: Float, speedLimit: Int, modifier: Modifier = Modifier) {
    val maxSpeed = (speedLimit * 2).toFloat()
    val animatedSpeed by animateFloatAsState(targetValue = speed, animationSpec = tween(1000))

    val speedAngle = (animatedSpeed / maxSpeed) * 180f
    val speedLimitAngle = (speedLimit / maxSpeed) * 180f

    Box(modifier = modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) { 
            drawArc(
                color = Color.LightGray,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                style = Stroke(width = 12f, cap = StrokeCap.Round)
            )
            drawArc(
                color = if (speed < speedLimit) Color.Green else Color.Red,
                startAngle = 180f,
                sweepAngle = speedAngle,
                useCenter = false,
                style = Stroke(width = 12f, cap = StrokeCap.Round)
            )

            // Speed Limit line
            val x = center.x + (size.width / 2) * kotlin.math.cos(Math.toRadians(180.0 + speedLimitAngle)).toFloat()
            val y = center.y + (size.height / 2) * kotlin.math.sin(Math.toRadians(180.0 + speedLimitAngle)).toFloat()
            drawLine(
                color = Color.DarkGray,
                start = center,
                end = Offset(x, y),
                strokeWidth = 2f
            )

            drawIntoCanvas { canvas ->
                val paint = Paint().apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 20.sp.toPx()
                    color = 0xFF000000.toInt()
                }
                for (i in 0..maxSpeed.toInt() step 20) {
                    val angle = (i / maxSpeed) * 180f
                    val xPos = center.x + (size.width / 2.2f) * kotlin.math.cos(Math.toRadians(180.0 + angle)).toFloat()
                    val yPos = center.y + (size.height / 2.2f) * kotlin.math.sin(Math.toRadians(180.0 + angle)).toFloat()
                    canvas.nativeCanvas.drawText(i.toString(), xPos, yPos, paint)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = String.format("%.1f", speed), fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(text = "km/h", fontSize = 20.sp)
        }
    }
}
