package thor.bridgeclient

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.ktor.client.engine.cio.CIO
import java.util.prefs.Preferences

private const val DEFAULT_SERVER = "http://localhost:8080/api"

fun main(): Unit =
    application {
        val preferences: Preferences = remember { Preferences.userNodeForPackage(BridgeViewModel::class.java) }
        var darkTheme: Boolean by remember { mutableStateOf(preferences.getBoolean(DARK_THEME_PREFERENCE_KEY, false)) }
        val store: ViewModelStore = remember { ViewModelStore() }
        val model: BridgeViewModel =
            remember {
                val factory: ViewModelProvider.Factory =
                    viewModelFactory {
                        initializer {
                            val configured: String? = System.getenv("BRIDGE_API_URL")?.let(::configuredServerAddress)
                            val address: String = configured ?: preferences.get(SERVER_PREFERENCE_KEY, DEFAULT_SERVER)
                            BridgeViewModel(BridgeApi(bridgeHttpClient(CIO)), address) { preferences.put(SERVER_PREFERENCE_KEY, it) }
                        }
                    }
                ViewModelProvider.create(store, factory)[BridgeViewModel::class]
            }
        Window(
            onCloseRequest = {
                store.clear()
                exitApplication()
            },
            state = rememberWindowState(width = 980.dp, height = 850.dp),
            title = "Протоколы бриджа",
            onPreviewKeyEvent = { event ->
                if (event.key == Key.Escape && event.type == KeyEventType.KeyUp) {
                    model.back()
                    true
                } else {
                    false
                }
            },
        ) {
            BridgeApp(
                model,
                darkTheme,
                onThemeChange = {
                    darkTheme = it
                    preferences.putBoolean(DARK_THEME_PREFERENCE_KEY, it)
                },
            )
        }
    }
