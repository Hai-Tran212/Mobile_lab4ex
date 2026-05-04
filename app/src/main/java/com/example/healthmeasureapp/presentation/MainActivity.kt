package com.example.healthmeasureapp.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.*
import androidx.health.services.client.unregisterMeasureCallback
import androidx.wear.compose.material3.*
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.example.healthmeasureapp.presentation.theme.HealthMeasureAppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HealthMeasureApp()
        }
    }
}

@Composable
fun HealthMeasureApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Health Services Clients
    val measureClient = remember { HealthServices.getClient(context).measureClient }
    val exerciseClient = remember { HealthServices.getClient(context).exerciseClient }

    // State variables
    var heartRate by remember { mutableStateOf("0") }
    var calories by remember { mutableStateOf("0") }
    var distance by remember { mutableStateOf("0.0") }
    var timerDisplay by remember { mutableStateOf("00:00:00") }
    var isRunning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Timer logic
    var secondsElapsed by remember { mutableLongStateOf(0L) }
    var timerJob by remember { mutableStateOf<Job?>(null) }

    // Callbacks
    val measureCallback = remember {
        object : MeasureCallback {
            override fun onAvailabilityChanged(
                dataType: DeltaDataType<*, *>,
                availability: Availability
            ) {
                if (availability is DataTypeAvailability && availability == DataTypeAvailability.UNAVAILABLE) {
                    errorMessage = "Exercise not available on this device"
                }
            }

            override fun onDataReceived(data: DataPointContainer) {
                val hrData = data.getData(DataType.HEART_RATE_BPM)
                if (hrData.isNotEmpty()) {
                    heartRate = hrData.last().value.toInt().toString()
                }
            }
        }
    }

    val exerciseCallback = remember {
        object : ExerciseUpdateCallback {
            override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
                val calData = update.latestMetrics.getData(DataType.CALORIES_TOTAL)
                if (calData != null) {
                    calories = calData.total.toInt().toString()
                }
                val distData = update.latestMetrics.getData(DataType.DISTANCE_TOTAL)
                if (distData != null) {
                    distance = "%.2f".format(distData.total)
                }
            }

            override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) {}
            override fun onRegistered() {}
            override fun onRegistrationFailed(throwable: Throwable) {}
            override fun onAvailabilityChanged(
                dataType: DataType<*, *>,
                availability: Availability
            ) {
            }
        }
    }

    // Permission Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            // Permissions granted
        } else {
            errorMessage = "Permissions required"
        }
    }

    fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000)
                secondsElapsed++
                val hours = secondsElapsed / 3600
                val minutes = (secondsElapsed % 3600) / 60
                val seconds = secondsElapsed % 60
                timerDisplay = "%02d:%02d:%02d".format(hours, minutes, seconds)
            }
        }
    }

    fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    HealthMeasureAppTheme {
        AppScaffold {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (errorMessage != null) {
                    Text(
                        errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        "Heart Rate: $heartRate BPM",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Calories: $calories kcal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Distance: $distance m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        timerDisplay,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // START Button (Solid Orange)
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.BODY_SENSORS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BODY_SENSORS,
                                        Manifest.permission.ACTIVITY_RECOGNITION
                                    )
                                )
                            } else {
                                isRunning = true
                                startTimer()
                                scope.launch {
                                    measureClient.registerMeasureCallback(
                                        DataType.HEART_RATE_BPM,
                                        measureCallback
                                    )
                                }
                                val config = ExerciseConfig.builder(ExerciseType.WALKING)
                                    .setDataTypes(
                                        setOf(
                                            DataType.HEART_RATE_BPM,
                                            DataType.CALORIES_TOTAL,
                                            DataType.DISTANCE_TOTAL
                                        )
                                    )
                                    .build()
                                exerciseClient.setUpdateCallback(exerciseCallback)
                                exerciseClient.startExerciseAsync(config)
                            }
                        },
                        enabled = !isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) { Text("START", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold) }

                    // PAUSE Button (Ghost Style / Dark Gray)
                    Button(
                        onClick = {
                            isRunning = false
                            stopTimer()
                            scope.launch {
                                measureClient.unregisterMeasureCallback(
                                    DataType.HEART_RATE_BPM,
                                    measureCallback
                                )
                            }
                            exerciseClient.pauseExerciseAsync()
                        },
                        enabled = isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) { Text("PAUSE", fontSize = 10.sp, fontWeight = FontWeight.Bold) }

                    // END Button (Gray)
                    Button(
                        onClick = {
                            isRunning = false
                            stopTimer()
                            scope.launch {
                                measureClient.unregisterMeasureCallback(
                                    DataType.HEART_RATE_BPM,
                                    measureCallback
                                )
                            }
                            exerciseClient.endExerciseAsync()
                            // Reset UI
                            heartRate = "0"
                            calories = "0"
                            distance = "0.0"
                            timerDisplay = "00:00:00"
                            secondsElapsed = 0
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.DarkGray,
                            contentColor = Color.White
                        )
                    ) { Text("END", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun DefaultPreview() {
    HealthMeasureApp()
}
