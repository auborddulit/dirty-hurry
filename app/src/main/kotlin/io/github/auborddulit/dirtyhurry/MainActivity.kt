// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.dirtyhurry.data.LocaleHelper
import io.github.auborddulit.dirtyhurry.ui.DirtyHurryRoot
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Lien envoyé par une autre application, en attente d'être lu. */
    private val link = MutableStateFlow<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DirtyHurryApp
        // Après une rotation, le lien a déjà été lu : on ne le rejoue pas.
        if (savedInstanceState == null) link.value = linkOf(intent)
        setContent {
            val pendingLink by link.collectAsStateWithLifecycle()
            val settings by app.store.settings.collectAsStateWithLifecycle()
            DirtyHurryTheme(accent = settings.accent, theme = settings.theme) {
                DirtyHurryRoot(app, link = pendingLink, onLinkHandled = { link.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        linkOf(intent)?.let { link.value = it }
    }

    private fun linkOf(intent: Intent?): String? =
        intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
}
