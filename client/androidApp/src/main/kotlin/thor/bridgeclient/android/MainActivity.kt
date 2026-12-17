package thor.bridgeclient.android

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import thor.bridgeclient.BridgeApp
import thor.bridgeclient.BridgeViewModel
import thor.bridgeclient.DARK_THEME_PREFERENCE_KEY
import thor.bridgeclient.SERVER_PREFERENCE_KEY
import thor.bridgeclient.androidBridgeApi

private const val DEFAULT_SERVER = "http://10.0.2.2:8080/api"

class MainActivity : ComponentActivity() {
    private val preferences: SharedPreferences by lazy {
        applicationContext.getSharedPreferences("bridge", Context.MODE_PRIVATE)
    }

    private val model: BridgeViewModel by viewModels {
        viewModelFactory {
            initializer {
                BridgeViewModel(androidBridgeApi(), preferences.getString(SERVER_PREFERENCE_KEY, DEFAULT_SERVER) ?: DEFAULT_SERVER) {
                    preferences.edit().putString(SERVER_PREFERENCE_KEY, it).apply()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val navigationScrim: Int = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) Color.BLACK else Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(navigationScrim),
        )
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        setContent {
            var darkTheme: Boolean by remember { mutableStateOf(preferences.getBoolean(DARK_THEME_PREFERENCE_KEY, false)) }
            SideEffect { insetsController.isAppearanceLightNavigationBars = !darkTheme }
            BridgeApp(
                model,
                darkTheme,
                onThemeChange = {
                    darkTheme = it
                    preferences.edit().putBoolean(DARK_THEME_PREFERENCE_KEY, it).apply()
                },
            ) { enabled, goBack -> BackHandler(enabled, onBack = goBack) }
        }
    }
}
