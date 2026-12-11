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
        vm.openTarget(intent?.getStringExtra(Notifier.EXTRA_TARGET))
        setContent { GuardianTheme { GuardianRoot(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.openTarget(intent.getStringExtra(Notifier.EXTRA_TARGET))
    }
}
