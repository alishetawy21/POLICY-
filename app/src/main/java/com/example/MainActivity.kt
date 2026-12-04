package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.engine.PolicyEngine
import com.example.ui.PolicySearchScreen
import com.example.ui.theme.PolicySearchTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    PolicyEngine.initialize(applicationContext)
    enableEdgeToEdge()
    setContent {
      PolicySearchTheme {
        PolicySearchScreen()
      }
    }
  }
}
