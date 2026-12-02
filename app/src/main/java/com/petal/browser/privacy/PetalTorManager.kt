/*
 * Freetal Browser - embedded Tor daemon (kmp-tor).
 * Adapted from Omni Browser's EmbeddedTorManager (GPL-3.0), https://github.com/REBEL-ROOT/omni-browser
 * Copyright (C) 2026 RebelRoot Ltd; modifications by the Freetal Browser authors. GPL-3.0-or-later.
 */
package com.petal.browser.privacy

import android.content.Context
import android.util.Log
import io.matthewnelson.kmp.tor.resource.noexec.tor.ResourceLoaderTorNoExec
import io.matthewnelson.kmp.tor.runtime.Action
import io.matthewnelson.kmp.tor.runtime.RuntimeEvent
import io.matthewnelson.kmp.tor.runtime.TorRuntime
import io.matthewnelson.kmp.tor.runtime.core.OnEvent
import io.matthewnelson.kmp.tor.runtime.core.TorEvent as KmpTorEvent
import io.matthewnelson.kmp.tor.runtime.core.config.TorOption
import io.matthewnelson.kmp.tor.runtime.core.ctrl.TorCmd
import io.matthewnelson.kmp.tor.runtime.core.net.Port.Ephemeral.Companion.toPortEphemeral
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.regex.Pattern

sealed class PetalTorState {
    object Disconnected : PetalTorState()
    object Connecting : PetalTorState()
    data class Bootstrap(val percent: Int) : PetalTorState()
    object Connected : PetalTorState()
    data class Error(val message: String) : PetalTorState()
}

class PetalTorManager private constructor(context: Context) {
    private val appContext = context.applicationContext

    companion object {
        private const val TAG = "PetalTorManager"
        /** Tor Browser's SOCKS port convention. */
        const val SOCKS_PORT = 9150
        private val BOOTSTRAP_PROGRESS = Pattern.compile("BOOTSTRAP PROGRESS=(\\d+)")

        @Volatile private var instance: PetalTorManager? = null
        fun get(ctx: Context): PetalTorManager =
            instance ?: synchronized(this) { instance ?: PetalTorManager(ctx).also { instance = it } }
    }

    private val _state = MutableStateFlow<PetalTorState>(PetalTorState.Disconnected)
    val state: StateFlow<PetalTorState> = _state.asStateFlow()

    private val environment: TorRuntime.Environment by lazy {
        TorRuntime.Environment.Builder(
            workDirectory = File(appContext.filesDir, "torservice"),
            cacheDirectory = File(appContext.cacheDir, "torservice"),
            loader = ResourceLoaderTorNoExec::getOrCreate,
        )
    }

    private val runtime: TorRuntime by lazy {
        TorRuntime.Builder(environment) {
            val executor = OnEvent.Executor.Immediate
            observerStatic(RuntimeEvent.ERROR, executor) { data -> Log.e(TAG, "Tor runtime error: $data", data) }

            val parseProgress: (String) -> Unit = { data ->
                val percent = BOOTSTRAP_PROGRESS.matcher(data).let { m -> if (m.find()) m.group(1)?.toIntOrNull() else null }
                if (percent != null) {
                    _state.value = if (percent >= 100) PetalTorState.Connected else PetalTorState.Bootstrap(percent)
                }
            }
            observerStatic(KmpTorEvent.STATUS_CLIENT, executor, parseProgress)
            observerStatic(KmpTorEvent.NOTICE, executor, parseProgress)

            config { _ ->
                TorOption.__SocksPort.configure {
                    port(SOCKS_PORT.toPortEphemeral())
                    reassignable(false)
                }
            }
            required(KmpTorEvent.STATUS_CLIENT)
            required(KmpTorEvent.NOTICE)
        }
    }

    fun startTor() {
        if (_state.value is PetalTorState.Connecting || _state.value is PetalTorState.Connected ||
            _state.value is PetalTorState.Bootstrap) return
        _state.value = PetalTorState.Connecting
        try {
            runtime.enqueue(
                action = Action.StartDaemon,
                onFailure = { t ->
                    Log.e(TAG, "Failed to start Tor", t)
                    _state.value = PetalTorState.Error(t.message ?: "Failed to start Tor")
                },
                onSuccess = { Log.i(TAG, "Tor start enqueued") },
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error starting Tor", e)
            _state.value = PetalTorState.Error(e.message ?: "Unexpected error starting Tor")
        }
    }

    fun stopTor() {
        // Never touch the lazy runtime if Tor was never started (avoids loading native code for nothing).
        if (_state.value is PetalTorState.Disconnected) return
        try {
            runtime.enqueue(
                action = Action.StopDaemon,
                onFailure = { t -> Log.e(TAG, "Failed to stop Tor", t) },
                onSuccess = { _state.value = PetalTorState.Disconnected },
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error stopping Tor", e)
            _state.value = PetalTorState.Disconnected
        }
    }

    fun requestNewCircuit() {
        try {
            runtime.enqueue(
                cmd = TorCmd.Signal.NewNym,
                onFailure = { t -> Log.e(TAG, "Failed to request new circuit", t) },
                onSuccess = { Log.i(TAG, "New circuit requested") },
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error requesting new circuit", e)
        }
    }
}
