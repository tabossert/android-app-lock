package dev.al.applock

import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Full-screen lock over a locked app; finishing it reveals the app underneath. */
class LockActivity : ComponentActivity() {
    private var target by mutableStateOf<String?>(null)
    private var error by mutableStateOf<CharSequence?>(null)
    private var signal: CancellationSignal? = null
    private var done = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        target = intent.getStringExtra(EXTRA_PACKAGE)
        onBackPressedDispatcher.addCallback(this) { leave() }
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) {
                    LockScreen(target, error, onUnlock = ::authenticate, onClose = ::leave)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        target = intent.getStringExtra(EXTRA_PACKAGE)
        error = null
        done = false
    }

    override fun onResume() {
        super.onResume()
        LockService.instance?.hideShield()
        if (signal == null) authenticate()
    }

    override fun onStop() {
        super.onStop()
        signal?.cancel()
        signal = null
        if (!done) LockService.instance?.dismissed()
    }

    private fun authenticate() {
        val pkg = target ?: return leave()
        if (signal != null) return
        error = null
        lateinit var mine: CancellationSignal
        mine = Fingerprint.prompt(
            this,
            getString(R.string.unlock_title, labelOf(pkg)),
            onSuccess = {
                done = true
                LockService.instance?.unlocked(pkg)
                finish()
            },
            onCancel = ::leave,
            onError = {
                if (signal === mine) signal = null
                error = it
            },
        )
        signal = mine
    }

    private fun leave() {
        done = true
        signal?.cancel()
        signal = null
        LockService.instance?.cancelled()
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}

@androidx.compose.runtime.Composable
private fun LockScreen(pkg: String?, error: CharSequence?, onUnlock: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val context = LocalContext.current
        pkg?.let { context.iconOf(it) }?.let { Image(it, contentDescription = null, modifier = Modifier.size(72.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(pkg?.let { context.labelOf(it) } ?: "", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(error?.toString() ?: "Locked", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onUnlock) { Text("Unlock with fingerprint") }
        TextButton(onClick = onClose) { Text("Close") }
    }
}
