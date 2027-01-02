// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.reglages

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Aide
import io.github.auborddulit.kit.Carte
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.LigneReglage
import io.github.auborddulit.kit.PiedDeVersion
import io.github.auborddulit.kit.SectionApparence
import io.github.auborddulit.kit.Selecteur
import io.github.auborddulit.kit.TitreSection
import io.github.auborddulit.dirtyhurry.BuildConfig
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.data.LanguageChoice
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.notifications.DelayScheduler
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.itineraire.optionsSummary

@Composable
fun ReglagesScreen(
    store: Store,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onTripOptions: () -> Unit = {},
    onAbout: () -> Unit = {},
) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Kit.couleurs
    val enabledMessage = stringResource(R.string.notif_enabled_message)
    val disabledMessage = stringResource(R.string.notif_disabled_message)
    val refusedMessage = stringResource(R.string.notif_permission_refused)

    fun setNotifications(enabled: Boolean) {
        store.updateSettings { it.copy(notifications = enabled) }
        DelayScheduler.sync(context.applicationContext, enabled)
        onMessage(if (enabled) enabledMessage else disabledMessage)
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setNotifications(true) else onMessage(refusedMessage)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.settings_title), stringResource(R.string.settings_tagline), onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            TitreSection(stringResource(R.string.settings_notifications))
            Carte {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = settings.notifications, role = Role.Switch) { wanted ->
                            val needsPermission = wanted && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                setNotifications(wanted)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_notif_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.settings_notif_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                        )
                    }
                    Switch(
                        checked = settings.notifications,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.accent,
                            checkedThumbColor = c.surAccent,
                            checkedBorderColor = c.accent,
                            uncheckedTrackColor = c.fond,
                            uncheckedThumbColor = c.texteAttenue,
                            uncheckedBorderColor = c.texteAttenue,
                        ),
                    )
                }
                Aide(stringResource(R.string.settings_notif_note))
            }

            TitreSection(stringResource(R.string.settings_search))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(
                    stringResource(R.string.options_title),
                    sousTitre = optionsSummary(settings.tripOptions),
                    onClick = onTripOptions,
                )
            }

            // Thème puis couleur d'accent, par le composant commun du kit graphisme.
            SectionApparence(
                mode = settings.theme,
                onMode = { theme -> store.updateSettings { it.copy(theme = theme) } },
                accent = settings.accent,
                onAccent = { accent -> store.updateSettings { it.copy(accent = accent) } },
            )

            TitreSection(stringResource(R.string.settings_language))
            Carte {
                Selecteur(
                    options = listOf(
                        LanguageChoice.SYSTEM to stringResource(R.string.language_system),
                        LanguageChoice.FRENCH to stringResource(R.string.language_french),
                        LanguageChoice.ENGLISH to stringResource(R.string.language_english),
                    ),
                    choisi = settings.language,
                    onChoix = { language ->
                        if (language != settings.language) {
                            store.updateSettings { it.copy(language = language) }
                            (context as? Activity)?.recreate()
                        }
                    },
                )
            }

            TitreSection(stringResource(R.string.settings_app))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(R.string.settings_about), onClick = onAbout)
            }

            PiedDeVersion(stringResource(R.string.settings_footer, BuildConfig.VERSION_NAME))
        }
    }
}
