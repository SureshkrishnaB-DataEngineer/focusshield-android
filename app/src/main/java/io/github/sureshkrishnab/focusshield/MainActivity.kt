package io.github.sureshkrishnab.focusshield

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.ui.screens.StartupScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusShieldTheme {
                StartupScreen()
            }
        }
    }
}