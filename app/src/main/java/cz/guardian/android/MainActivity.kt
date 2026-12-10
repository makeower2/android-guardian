package cz.guardian.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import cz.guardian.android.ui.GuardianRoot
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.theme.GuardianTheme

class MainActivity : ComponentActivity() {
    private val vm: GuardianViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GuardianTheme { GuardianRoot(vm) } }
    }
}
