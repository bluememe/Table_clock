package com.timeworld.table_clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private val batteryInfo = mutableStateOf(BatteryInfo(0, false))

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            
            val percentage = if (level != -1 && scale != -1) {
                (level * 100 / scale.toFloat()).roundToInt()
            } else 0
            
            batteryInfo.value = BatteryInfo(percentage, isCharging)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Code to force the screen to stay awake indefinitely while the app is open
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            TableClockApp(batteryInfo.value)
        }
    }

    private fun hideSystemBars() {
        // Immersive Mode: hide status bar and navigation bar
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onResume() {
        super.onResume()
        // Register receiver to update battery percentage dynamically
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        // Unregister to avoid memory leaks
        unregisterReceiver(batteryReceiver)
    }
}

data class BatteryInfo(val percentage: Int, val isCharging: Boolean)

@Composable
fun TableClockApp(batteryInfo: BatteryInfo) {
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var pixelOffset by remember { mutableStateOf(IntOffset(0, 0)) }
    var fontScale by remember { mutableFloatStateOf(1f) }
    var showControls by remember { mutableStateOf(false) }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("hh:mm:ss") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy") }

    // Coroutine to update time every second
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            
            // Pixel shifting burn-in protection: every 60 seconds, subtly shift the position
            if (currentTime.second == 0) {
                pixelOffset = IntOffset(
                    Random.nextInt(-15, 16),
                    Random.nextInt(-15, 16)
                )
            }
            delay(1000)
        }
    }

    // UI Design: Full-screen minimalist layout
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // Pure black background
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null // Remove ripple for cleaner look
            ) {
                showControls = !showControls
            },
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        // Calculate font size to occupy ~80% of width. 
        // For "HH:mm:ss" (8 chars), a rough estimate is maxWidth / 5.5
        val baseFontSize = with(density) { (maxWidth.toPx() / 5.5f).toSp() }
        val scaledFontSize = baseFontSize * fontScale

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset { pixelOffset } // Apply burn-in protection offset
        ) {
            // Large, highly readable digital clock text
            Text(
                text = currentTime.format(timeFormatter),
                color = Color.White,
                fontSize = scaledFontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            // Current date and day
            Text(
                text = currentTime.format(dateFormatter),
                color = Color.LightGray,
                fontSize = (scaledFontSize.value * 0.22f).sp, // Scale date relative to clock
                fontWeight = FontWeight.Normal
            )
            Spacer(modifier = Modifier.height(24.dp))
            // Battery percentage, charging state, and day/night icon
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${batteryInfo.percentage}%${if (batteryInfo.isCharging) " (Charging)" else ""}",
                    color = Color.Gray,
                    fontSize = (scaledFontSize.value * 0.16f).sp, // Scale battery relative to clock
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (currentTime.hour < 12) "☀️" else "🌙",
                    fontSize = (scaledFontSize.value * 0.16f).sp
                )
            }
        }

        // Optional control to adjust font size
        if (showControls) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 64.dp, start = 32.dp, end = 32.dp)
                    .background(Color.Black.copy(alpha = 0.5f)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Adjust Font Size", color = Color.White, fontSize = 14.sp)
                Slider(
                    value = fontScale,
                    onValueChange = { fontScale = it },
                    valueRange = 0.5f..2.0f
                )
            }
        }
    }
}
