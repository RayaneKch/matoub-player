package io.github.rayanekch.matoub

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.rayanekch.matoub.play.PlayerViewModel
import io.github.rayanekch.matoub.ui.MatoubTheme
import io.github.rayanekch.matoub.ui.MatoubApp

class MainActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        setContent {
            val themeId by viewModel.theme.collectAsState()
            MatoubTheme(themeId) {
                MatoubApp(viewModel)
            }
        }
    }

    override fun onStop() {
        viewModel.persistState()
        super.onStop()
    }
}
