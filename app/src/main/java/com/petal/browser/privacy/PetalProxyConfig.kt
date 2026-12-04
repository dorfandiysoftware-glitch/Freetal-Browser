/*
 * Freetal Browser - proxy / Tor routing.
 * Adapted from Omni Browser (GPL-3.0), https://github.com/REBEL-ROOT/omni-browser
 * Copyright (C) RebelRoot Ltd; modifications by the Freetal Browser authors. GPL-3.0-or-later.
 */
package com.petal.browser.privacy

import android.content.Context
import androidx.preference.PreferenceManager

/** Where browser traffic goes: straight out, through a user SOCKS5 proxy, or through the built-in Tor daemon. */
enum class PetalProxyMode { DIRECT, SOCKS5, TOR }

object PetalProxyConfig {
    const val PREF_MODE = "freetal_proxy_mode"
    const val PREF_HOST = "freetal_proxy_host"
    const val PREF_PORT = "freetal_proxy_port"

    fun mode(ctx: Context): PetalProxyMode {
        val raw = PreferenceManager.getDefaultSharedPreferences(ctx).getString(PREF_MODE, PetalProxyMode.DIRECT.name)
        return runCatching { PetalProxyMode.valueOf(raw ?: "") }.getOrDefault(PetalProxyMode.DIRECT)
    }

    fun host(ctx: Context): String =
        PreferenceManager.getDefaultSharedPreferences(ctx).getString(PREF_HOST, "") ?: ""

    fun port(ctx: Context): Int =
        PreferenceManager.getDefaultSharedPreferences(ctx).getInt(PREF_PORT, 1080)

    fun setMode(ctx: Context, mode: PetalProxyMode) {
        PreferenceManager.getDefaultSharedPreferences(ctx).edit().putString(PREF_MODE, mode.name).apply()
        if (mode == PetalProxyMode.TOR) PetalTorManager.get(ctx).startTor() else PetalTorManager.get(ctx).stopTor()
    }

    fun setCustom(ctx: Context, host: String, port: Int) {
        PreferenceManager.getDefaultSharedPreferences(ctx).edit()
            .putString(PREF_HOST, host.trim()).putInt(PREF_PORT, port.coerceIn(1, 65535)).apply()
    }

    /**
     * SOCKS endpoint for the proxy-router extension, or null for a direct connection.
     * Tor mode always returns the Tor port, even while Tor is still bootstrapping: the extension
     * fails closed (the request errors) instead of silently leaking the real IP.
     * SOCKS5 mode with no host configured also goes direct, since there is nothing to route to.
     */
    fun endpoint(ctx: Context): Pair<String, Int>? = when (mode(ctx)) {
        PetalProxyMode.DIRECT -> null
        PetalProxyMode.TOR -> "127.0.0.1" to PetalTorManager.SOCKS_PORT
        PetalProxyMode.SOCKS5 -> host(ctx).takeIf { it.isNotBlank() }?.let { it to port(ctx) }
    }

    /** Called once from MainActivity: resume Tor after an app restart if that was the saved mode. */
    fun resume(ctx: Context) {
        if (mode(ctx) == PetalProxyMode.TOR) PetalTorManager.get(ctx).startTor()
    }
}
