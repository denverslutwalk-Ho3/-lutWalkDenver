package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.SlutWalkNavHost
import com.example.ui.theme.SlutWalkTheme
import com.example.ui.viewmodel.HubViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val app = application as SlutWalkApp
        setContent {
            SlutWalkTheme {
                val vm: HubViewModel = viewModel(factory = HubViewModel.Factory(app.repository))
                SlutWalkNavHost(viewModel = vm)
            }
        }
    }
}
