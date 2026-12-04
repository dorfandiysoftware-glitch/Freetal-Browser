package com.petal.browser.compose.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petal.browser.privacy.PetalProxyConfig
import com.petal.browser.privacy.PetalProxyMode
import com.petal.browser.privacy.PetalTorManager
import com.petal.browser.privacy.PetalTorState

/** Direct / SOCKS5 / Tor routing. Mode changes apply to the next request (the router extension polls the app). */
@Composable
fun PetalProxySettingsBody() {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(PetalProxyConfig.mode(ctx)) }
    var host by remember { mutableStateOf(PetalProxyConfig.host(ctx)) }
    var port by remember { mutableStateOf(PetalProxyConfig.port(ctx).toString()) }
    val tor = PetalTorManager.get(ctx)
    val torState by tor.state.collectAsState()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val modes = listOf(
            PetalProxyMode.DIRECT to androidx.compose.ui.res.stringResource(com.petal.browser.R.string.proxy_mode_direct),
            PetalProxyMode.SOCKS5 to "SOCKS5",
            PetalProxyMode.TOR to "Tor",
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, (m, label) ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m; PetalProxyConfig.setMode(ctx, m) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                ) { Text(label) }
            }
        }
        when (mode) {
            PetalProxyMode.DIRECT -> Text(
                "Traffic goes out normally.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PetalProxyMode.SOCKS5 -> {
                Text(
                    "Routes all web traffic and DNS through your SOCKS5 proxy. If it is unreachable, pages fail instead of leaking your real IP.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextField(
                    value = host, onValueChange = { host = it; PetalProxyConfig.setCustom(ctx, it, port.toIntOrNull() ?: 1080) },
                    label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = port,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }.take(5)
                        port = digits
                        digits.toIntOrNull()?.let { PetalProxyConfig.setCustom(ctx, host, it) }
                    },
                    label = { Text("Port") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (host.isBlank()) Text(
                    "Enter a host to start routing; until then traffic goes direct.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
            }
            PetalProxyMode.TOR -> {
                val status = when (val s = torState) {
                    is PetalTorState.Connected -> "Connected to Tor"
                    is PetalTorState.Bootstrap -> "Connecting… ${s.percent}%"
                    is PetalTorState.Connecting -> "Starting Tor…"
                    is PetalTorState.Error -> "Error: ${s.message}"
                    PetalTorState.Disconnected -> "Not running"
                }
                Text(
                    "Built-in Tor daemon (no Orbot needed). Pages will not load until it reaches 100% — that is intentional, so nothing leaks.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(status, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { tor.startTor() }) { Text("Retry") }
                    TextButton(
                        onClick = { tor.requestNewCircuit() },
                        enabled = torState is PetalTorState.Connected
                    ) { Text("New circuit") }
                }
            }
        }
    }
}
