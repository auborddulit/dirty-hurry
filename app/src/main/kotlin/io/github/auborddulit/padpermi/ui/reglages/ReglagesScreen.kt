// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.reglages

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.BuildConfig
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.data.AccentChoice
import io.github.auborddulit.padpermi.data.LanguageChoice
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.data.ThemeChoice
import io.github.auborddulit.padpermi.motis.MotisConfig
import io.github.auborddulit.padpermi.notifications.DelayScheduler
import io.github.auborddulit.padpermi.ui.components.Mascot
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.ScreenHeader
import io.github.auborddulit.padpermi.ui.components.SectionTitle
import io.github.auborddulit.padpermi.ui.components.Segmented
import io.github.auborddulit.padpermi.ui.theme.Pad
import io.github.auborddulit.padpermi.ui.theme.color

@Composable
fun accentName(accent: AccentChoice): String = stringResource(
    when (accent) {
        AccentChoice.OCRE -> R.string.accent_ocre
        AccentChoice.SAUGE -> R.string.accent_sauge
        AccentChoice.TERRACOTTA -> R.string.accent_terracotta
        AccentChoice.ARDOISE -> R.string.accent_ardoise
        AccentChoice.ARGILE -> R.string.accent_argile
        AccentChoice.PRUNE -> R.string.accent_prune
    },
)

@Composable
fun ReglagesScreen(store: Store, onBack: () -> Unit, onMessage: (String) -> Unit, onChangelog: () -> Unit = {}) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Pad.colors
    val enabledMessage = stringResource(R.string.notif_enabled_message)
    val disabledMessage = stringResource(R.string.notif_disabled_message)
    val refusedMessage = stringResource(R.string.notif_permission_refused)
    var librariesOpen by rememberSaveable { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_accent))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AccentChoice.entries.forEach { accent ->
                    val name = accentName(accent)
                    val selected = accent == settings.accent
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(accent.color())
                            .selectable(selected = selected, role = Role.RadioButton) {
                                store.updateSettings { it.copy(accent = accent) }
                            }
                            .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(PadIcons.Check, contentDescription = null, tint = c.onAccent)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(accentName(settings.accent), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Box(
                    Modifier.height(40.dp).clip(CircleShape).background(c.accent).padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.settings_preview_button), style = MaterialTheme.typography.labelLarge, color = c.onAccent)
                }
            }
            Spacer(Modifier.height(8.dp))

            SectionTitle(stringResource(R.string.settings_theme))
            Segmented(
                options = listOf(
                    ThemeChoice.LIGHT to stringResource(R.string.theme_light),
                    ThemeChoice.DARK to stringResource(R.string.theme_dark),
                    ThemeChoice.SYSTEM to stringResource(R.string.theme_system),
                ),
                selected = settings.theme,
                onSelect = { theme -> store.updateSettings { it.copy(theme = theme) } },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            SectionTitle(stringResource(R.string.settings_notifications))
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
                        color = c.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.notifications,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.accent,
                        checkedThumbColor = c.onAccent,
                        checkedBorderColor = c.accent,
                        uncheckedTrackColor = c.card,
                        uncheckedThumbColor = c.outline,
                        uncheckedBorderColor = c.outline,
                    ),
                )
            }
            Text(stringResource(R.string.settings_notif_note), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            SectionTitle(stringResource(R.string.settings_language))
            Segmented(
                options = listOf(
                    LanguageChoice.SYSTEM to stringResource(R.string.language_system),
                    LanguageChoice.FRENCH to stringResource(R.string.language_french),
                    LanguageChoice.ENGLISH to stringResource(R.string.language_english),
                ),
                selected = settings.language,
                onSelect = { language ->
                    if (language != settings.language) {
                        store.updateSettings { it.copy(language = language) }
                        (context as? Activity)?.recreate()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            SectionTitle(stringResource(R.string.settings_about))
            Column {
                AboutRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
                AboutRow(stringResource(R.string.whats_new_title), stringResource(R.string.whats_new_open), onClick = onChangelog)
                AboutRow(stringResource(R.string.about_license), stringResource(R.string.about_license_value))
                AboutRow(stringResource(R.string.about_author), stringResource(R.string.about_author_value))
                AboutRow(
                    stringResource(R.string.about_source),
                    stringResource(R.string.about_source_value),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MotisConfig.SOURCE_URL)))
                        } catch (e: ActivityNotFoundException) {
                            // Aucun navigateur installé : l'adresse reste lisible à l'écran.
                        }
                    },
                )
                AboutRow(stringResource(R.string.about_data), stringResource(R.string.about_data_value))
                AboutRow(stringResource(R.string.about_map), stringResource(R.string.about_map_value))
                AboutRow(stringResource(R.string.about_logo), stringResource(R.string.about_logo_value))
                AboutRow(
                    stringResource(R.string.about_libraries),
                    stringResource(if (librariesOpen) R.string.about_libraries_hide else R.string.about_libraries_show),
                    onClick = { librariesOpen = !librariesOpen },
                )
                if (librariesOpen) {
                    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        stringArrayResource(R.array.libraries).forEach { library ->
                            Text(library, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Mascot(32.dp)
                Text(stringResource(R.string.signature), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    val c = Pad.colors
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier)
            .semantics(mergeDescendants = true) { },
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        HorizontalDivider(color = c.outlineVariant)
    }
}
