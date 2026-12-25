package com.rohitlko.swasthly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rohitlko.swasthly.ui.SwasthlyApp
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwasthlyTheme {
                SwasthlyApp()
            }
        }
    }
}
