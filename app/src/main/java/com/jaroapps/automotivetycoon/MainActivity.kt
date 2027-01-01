package com.jaroapps.automotivetycoon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jaroapps.automotivetycoon.ui.shell.AutomotiveTycoonApp
import com.jaroapps.automotivetycoon.ui.theme.AutomotiveTycoonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AutomotiveTycoonTheme {
                AutomotiveTycoonApp()
            }
        }
    }
}
