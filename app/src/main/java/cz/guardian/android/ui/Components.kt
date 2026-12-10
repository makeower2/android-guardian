package cz.guardian.android.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import cz.guardian.android.scan.CheckResult
import cz.guardian.android.scan.CheckStatus
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.scan.Severity
import cz.guardian.android.ui.theme.G

fun severityColor(s: Severity): Color = when (s) {
    Severity.INFO -> G.blue
    Severity.LOW, Severity.MEDIUM -> G.orange
    Severity.HIGH, Severity.CRITICAL -> G.red
}

/** Barva výsledku dle bodu 6 zadání: zelená/oranžová/červená/šedá/modrá. */
fun resultColor(r: CheckResult): Color = when {
    r.status != CheckStatus.DONE -> G.grey
    else -> when (r.maxSeverity) {
        null -> G.green
        Severity.INFO -> G.blue
        else -> severityColor(r.maxSeverity!!)
    }
}

fun resultWord(r: CheckResult): String = when {
    r.status != CheckStatus.DONE -> "Neověřeno"
    r.maxSeverity == null -> "Bez zjištěného problému"
    r.maxSeverity == Severity.INFO -> "Informace"
    r.maxSeverity == Severity.HIGH || r.maxSeverity == Severity.CRITICAL -> "Závažné riziko"
    else -> "Vyžaduje pozornost"
}

@Composable
fun Dot(color: Color, label: String, size: Dp = 12.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color)
            .semantics { contentDescription = label }
    )
}

@Composable
fun Pill(text: String, color: Color) {
    Text(
        text, color = color, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun GCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, accent: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 5.dp).let { m -> if (onClick != null) m.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick) else m },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row {
            if (accent != null) Box(Modifier.padding(top = 16.dp, start = 10.dp).width(4.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            Column(Modifier.padding(14.dp), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
fun Dim(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
fun AppIcon(pkg: String?, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        pkg?.let { runCatching { ctx.packageManager.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    if (bmp != null) Image(bmp, contentDescription = null, modifier = Modifier.size(size))
    else Box(Modifier.size(size).clip(CircleShape).background(G.grey.copy(alpha = 0.25f)))
}

@Composable
fun DetailHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět") }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
    }
}

/** Tlačítko pro bezpečné otevření nastavení. Pokud se nepovede, řekne uživateli proč. */
@Composable
fun ActionButton(a: SettingsAction, onOpened: (SettingsAction) -> Unit) {
    val ctx = LocalContext.current
    OutlinedButton(onClick = {
        if (Actions.open(ctx, a)) onOpened(a)
        else Toast.makeText(ctx, "Tuto obrazovku nelze na tomto zařízení otevřít přímo. Najdi ji ručně v Nastavení.", Toast.LENGTH_LONG).show()
    }, modifier = Modifier.padding(top = 6.dp)) { Text(a.label) }
}

@Composable
fun KeyValue(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Dim(k)
        Spacer(Modifier.width(12.dp))
        Text(v, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f, fill = false))
    }
}
