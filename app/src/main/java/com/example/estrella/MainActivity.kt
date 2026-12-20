package com.example.estrella

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.estrella.ui.dashboard.TripDashboard
import com.example.estrella.ui.theme.EstrellaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightBar = SystemBarStyle.light(0, 0x33000000)
        enableEdgeToEdge(statusBarStyle = lightBar, navigationBarStyle = lightBar)
        setContent {
            EstrellaTheme(darkTheme = false, dynamicColor = false) {
                TripDashboard()
            }
        }
    }
}
