package sk.perun.weather

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import sk.perun.weather.ui.PerunApp
import sk.perun.weather.ui.publishAppShortcuts
import sk.perun.weather.ui.theme.PerunTheme

class MainActivity : ComponentActivity() {
    private var notificationIntent by mutableStateOf<Intent?>(null)
    private var notificationToken by mutableLongStateOf(0L)
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationIntent=intent
        notificationToken++
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only a fresh launch carries a target: after a rotation or process restart (saved state) or a launch from the
        // recent apps (the old extras of the last notification) the screen stays where it was.
        val fromHistory=intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY!=0
        notificationIntent=intent.takeIf { savedInstanceState==null && !fromHistory }
        publishAppShortcuts(this)
        enableEdgeToEdge()
        setContent {
            PerunTheme { PerunApp(notificationIntent?.getStringExtra("perun_route"),notificationIntent?.getStringExtra("perun_location"),notificationToken,notificationIntent?.getStringExtra("perun_alert")) }
        }
    }
}
