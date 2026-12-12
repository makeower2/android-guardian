package cz.guardian.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import cz.guardian.android.ui.GuardianRoot
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.theme.GuardianTheme
import cz.guardian.android.work.Notifier

class MainActivity : ComponentActivity() {
    private val vm: GuardianViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent { GuardianTheme { GuardianRoot(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    internal fun handle(i: Intent?) {
        if (i == null) return
        vm.openTarget(i.getStringExtra(Notifier.EXTRA_TARGET))
        // Odkaz sdílený z prohlížeče – jen text, nic se nestahuje.
        if (i.action == Intent.ACTION_SEND && i.type == "text/plain") vm.onSharedText(i.getStringExtra(Intent.EXTRA_TEXT))
    }
}
