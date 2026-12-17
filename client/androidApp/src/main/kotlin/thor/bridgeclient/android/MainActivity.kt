package thor.bridgeclient.android

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import thor.bridgeclient.BridgeApp
import thor.bridgeclient.BridgeViewModel
import thor.bridgeclient.SERVER_PREFERENCE_KEY
import thor.bridgeclient.androidBridgeApi

private const val DEFAULT_SERVER = "http://10.0.2.2:8080/api"

class MainActivity : ComponentActivity() {
    private val model: BridgeViewModel by viewModels {
        viewModelFactory {
            initializer {
                val preferences: SharedPreferences = applicationContext.getSharedPreferences("bridge", Context.MODE_PRIVATE)
                BridgeViewModel(androidBridgeApi(), preferences.getString(SERVER_PREFERENCE_KEY, DEFAULT_SERVER) ?: DEFAULT_SERVER) {
                    preferences.edit().putString(SERVER_PREFERENCE_KEY, it).apply()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            BridgeApp(model) { enabled, goBack -> BackHandler(enabled, onBack = goBack) }
        }
    }
}
