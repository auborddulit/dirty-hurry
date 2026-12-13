// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.data.LocaleHelper
import io.github.auborddulit.padpermi.ui.PadpermiRoot
import io.github.auborddulit.padpermi.ui.theme.PadpermiTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PadpermiApp
        setContent {
            val settings by app.store.settings.collectAsStateWithLifecycle()
            PadpermiTheme(accent = settings.accent, theme = settings.theme) {
                PadpermiRoot(app)
            }
        }
    }
}
