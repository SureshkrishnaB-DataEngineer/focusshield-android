package io.github.sureshkrishnab.focusshield

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.sureshkrishnab.focusshield.navigation.FocusShieldApp
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusShieldTheme {
                FocusShieldApp()
            }
        }
    }
}