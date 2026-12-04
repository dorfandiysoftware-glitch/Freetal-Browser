package com.petal.browser.passwords

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.petal.browser.R

/**
 * Freetal does not ship its own password vault: passwords are handled by an Android autofill
 * provider the user picks (Bitwarden or KeePassDX, which opens KeePass/KeePassXC .kdbx files).
 */
object PetalPasswordManagers {
    const val PREF = "freetal_pw_manager"
    const val NONE = "none"

    /** The old built-in vault is disabled; only the system autofill framework is used. */
    const val BUILTIN_VAULT = false

    class Provider(
        val id: String,
        val name: String,
        val descRes: Int,
        val packages: List<String>,
        val playUrl: String,
        val fdroidUrl: String,
    )

    val all = listOf(
        Provider(
            "bitwarden", "Bitwarden", R.string.freetal_pw_bitwarden_desc,
            listOf("com.x8bit.bitwarden", "com.x8bit.bitwarden.beta"),
            "https://play.google.com/store/apps/details?id=com.x8bit.bitwarden",
            "https://f-droid.org/packages/com.x8bit.bitwarden/",
        ),
        Provider(
            "keepassdx", "KeePassDX", R.string.freetal_pw_keepass_desc,
            listOf("com.kunzisoft.keepass.libre", "com.kunzisoft.keepass.free"),
            "https://play.google.com/store/apps/details?id=com.kunzisoft.keepass.free",
            "https://f-droid.org/packages/com.kunzisoft.keepass.libre/",
        ),
    )

    fun installedPackage(ctx: Context, p: Provider): String? = p.packages.firstOrNull {
        runCatching { ctx.packageManager.getPackageInfo(it, 0) }.isSuccess
    }

    fun autofillIntent(pkg: String?): Intent =
        Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, Uri.parse("package:" + (pkg ?: "")))

    fun openAutofillFallback(ctx: Context) {
        val tries = listOf(Intent("android.settings.AUTOFILL_SETTINGS"), Intent(Settings.ACTION_SETTINGS))
        for (i in tries) if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }

    fun isAutofillOn(ctx: Context): Boolean = runCatching {
        ctx.getSystemService(android.view.autofill.AutofillManager::class.java)?.hasEnabledAutofillServices() == true
    }.getOrDefault(false)

    fun openUrl(ctx: Context, url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun selected(sp: SharedPreferences): String = sp.getString(PREF, NONE) ?: NONE
}

@Composable
fun PasswordManagerChooser(sp: SharedPreferences, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(PetalPasswordManagers.selected(sp)) }
    var refresh by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    var started by remember { mutableStateOf(0L) }
    // The system dialog needs a real result-style launch (no NEW_TASK), otherwise it closes at once.
    val autofillLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        if (android.os.SystemClock.elapsedRealtime() - started < 600 && !PetalPasswordManagers.isAutofillOn(ctx)) {
            PetalPasswordManagers.openAutofillFallback(ctx)
        }
        refresh++
    }
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }

    @Composable
    fun Card(id: String, title: String, body: String, extra: @Composable () -> Unit = {}) {
        val on = selected == id
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().clickable {
                selected = id
                sp.edit().putString(PetalPasswordManagers.PREF, id).apply()
            }
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RadioButton(selected = on, onClick = null)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (on) extra()
            }
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PetalPasswordManagers.all.forEach { p ->
            val pkg = remember(refresh) { PetalPasswordManagers.installedPackage(ctx, p) }
            Card(p.id, p.name, stringResource(p.descRes)) {
                if (pkg != null) {
                    FilledTonalButton(
                        onClick = {
                            started = android.os.SystemClock.elapsedRealtime()
                            runCatching { autofillLauncher.launch(PetalPasswordManagers.autofillIntent(pkg)) }
                                .onFailure { PetalPasswordManagers.openAutofillFallback(ctx) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.freetal_pw_enable_autofill)) }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ PetalPasswordManagers.openUrl(ctx, p.playUrl) }) { Text("Google Play") }
                        TextButton({ PetalPasswordManagers.openUrl(ctx, p.fdroidUrl) }) { Text("F-Droid") }
                    }
                }
            }
        }
        Card(PetalPasswordManagers.NONE, stringResource(R.string.freetal_pw_none), stringResource(R.string.freetal_pw_none_desc))
    }
}
