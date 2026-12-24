// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.reglages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.BuildConfig
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.Changelog
import io.github.auborddulit.dirtyhurry.model.ChangelogRelease
import io.github.auborddulit.dirtyhurry.ui.components.EmptyState
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.SectionTitle
import io.github.auborddulit.dirtyhurry.ui.components.appLocale

/** Nom du journal des changements embarqué dans l'app (copie de CHANGELOG.md faite à la fabrication). */
const val CHANGELOG_ASSET = "CHANGELOG.md"

/** Écran « Quoi de neuf » : le journal des changements, dans la langue de l'app. */
@Composable
fun NouveautesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val french = appLocale().language == "fr"
    val releases = remember(french) {
        runCatching { context.assets.open(CHANGELOG_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() } }
            .map { Changelog.parse(it, french) }
            .getOrDefault(emptyList())
    }
    NouveautesContent(releases, BuildConfig.VERSION_NAME, onBack)
}

@Composable
fun NouveautesContent(releases: List<ChangelogRelease>, currentVersion: String, onBack: () -> Unit) {
    val c = Kit.couleurs
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.whats_new_title), null, onBack)
        if (releases.isEmpty()) {
            EmptyState(stringResource(R.string.whats_new_empty))
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            releases.forEach { release ->
                item {
                    SectionTitle(
                        // La partie « À venir » du journal est ce que contient la version installée.
                        if (release.version == null) stringResource(R.string.whats_new_this_version, currentVersion)
                        else stringResource(R.string.whats_new_version, release.version),
                        Modifier.padding(top = 12.dp),
                    )
                }
                release.intro?.let { intro ->
                    item { Text(intro, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire) }
                }
                items(release.items) { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.carte)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
