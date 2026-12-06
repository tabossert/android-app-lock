package dev.al.applock

import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Picks which apps are locked. Asks for a fingerprint every time it comes to the front. */
class MainActivity : ComponentActivity() {
    private val store by lazy { LockedApps(this) }
    private var authed by mutableStateOf(false)
    private var enrolled by mutableStateOf(false)
    private var serviceOn by mutableStateOf(false)
    private var locked by mutableStateOf(emptySet<String>())
    private var signal: CancellationSignal? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                Scaffold { padding ->
                    Column(Modifier.padding(padding).fillMaxSize()) {
                        when {
                            !enrolled -> Message("Add a fingerprint to use App Lock.", "Add fingerprint") {
                                startActivity(
                                    Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                                        .putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_STRONG)
                                )
                            }
                            !authed -> Message("App Lock is locked.", "Unlock with fingerprint", ::authenticate)
                            else -> Picker()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enrolled = Fingerprint.status(this) == BiometricManager.BIOMETRIC_SUCCESS
        serviceOn = LockService.instance != null
        locked = store.get()
        if (enrolled && !authed) authenticate()
    }

    override fun onStop() {
        super.onStop()
        signal?.cancel()
        signal = null
        authed = false
    }

    private fun authenticate() {
        if (signal != null) return
        lateinit var mine: CancellationSignal
        mine = Fingerprint.prompt(
            this,
            getString(R.string.unlock_title, getString(R.string.app_name)),
            onSuccess = {
                signal = null
                authed = true
            },
            onCancel = ::finish,
            onError = { if (signal === mine) signal = null },
        )
        signal = mine
    }

    private fun toggle(packages: Collection<String>, on: Boolean) {
        store.set(packages, on)
        locked = store.get()
    }

    @Composable
    private fun Picker() {
        val context = LocalContext.current
        val apps = remember { context.lockableApps() }
        var query by rememberSaveable { mutableStateOf("") }
        val shown = remember(apps, query) { filterApps(apps, query) }
        LazyColumn(Modifier.fillMaxSize()) {
            if (!serviceOn) item {
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Locking is off", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Turn on App Lock under Accessibility. If the switch is greyed out, open " +
                                "App info for App Lock, tap the three-dot menu, then Allow restricted settings."
                        )
                        Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text("Open Accessibility settings")
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Protect App Lock", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Locks Settings and the package installer, so App Lock can't be force-stopped, " +
                                "turned off or uninstalled without your fingerprint.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = locked.containsAll(LockedApps.GUARD),
                        onCheckedChange = { toggle(LockedApps.GUARD, it) },
                    )
                }
            }
            stickyHeader {
                Surface(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { Text("Search apps") },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
                        },
                    )
                }
            }
            if (shown.isEmpty()) item {
                Text("No apps match \"$query\"", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(shown, key = { it.pkg }) { app ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = remember(app.pkg) { context.iconOf(app.pkg) }
                    icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) }
                    Spacer(Modifier.width(16.dp))
                    Text(app.label, Modifier.weight(1f))
                    Switch(checked = app.pkg in locked, onCheckedChange = { toggle(listOf(app.pkg), it) })
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, action: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(24.dp))
        Button(onClick = onClick) { Text(action) }
    }
}
