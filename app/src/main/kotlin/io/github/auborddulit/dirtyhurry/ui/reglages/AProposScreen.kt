// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.reglages

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.auborddulit.kit.Carte
import io.github.auborddulit.kit.EnTeteSecondaire
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.LigneReglage
import io.github.auborddulit.kit.Outfit
import io.github.auborddulit.kit.Separateur
import io.github.auborddulit.kit.TitreSection
import io.github.auborddulit.dirtyhurry.BuildConfig
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.motis.MotisConfig
import io.github.auborddulit.dirtyhurry.ui.components.Insignia

/** Écran « À propos », ouvert depuis les réglages (guide de style du kit, § 8). */
@Composable
fun AProposScreen(onBack: () -> Unit, onChangelog: () -> Unit) {
    val context = LocalContext.current
    val c = Kit.couleurs
    val libraries = stringArrayResource(R.array.libraries)
    val librariesOpenText = stringResource(R.string.about_libraries_open)
    val librariesClosedText = stringResource(R.string.about_libraries_closed)
    var librariesOpen by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        EnTeteSecondaire(stringResource(R.string.settings_about), onRetour = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            // 1. Insigne, nom (façon guide : « Dirty » fin et gris, « Hurry » gras et en couleur d'accent) et signature.
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Insignia(64.dp)
                val start = stringResource(R.string.about_name_start)
                val end = stringResource(R.string.about_name_end)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontFamily = Outfit, fontWeight = FontWeight.Light, color = c.texteSecondaire)) { append(start) }
                        withStyle(SpanStyle(fontFamily = Outfit, fontWeight = FontWeight.Bold, color = c.accent)) { append(end) }
                    },
                    fontSize = 34.sp,
                    letterSpacing = (-0.2).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).semantics { contentDescription = start + end },
                )
                Text(
                    stringResource(R.string.signature),
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = c.texteSecondaire,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // 2. Version et Quoi de neuf.
            Spacer(Modifier.height(16.dp))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(R.string.about_version), valeur = BuildConfig.VERSION_NAME)
                Separateur()
                LigneReglage(stringResource(R.string.whats_new_title), onClick = onChangelog)
            }

            // 3. Ce que l'appli envoie sur Internet.
            TitreSection(stringResource(R.string.about_net_title))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(
                    stringResource(R.string.about_net_server_title),
                    sousTitre = stringResource(R.string.about_net_server_body),
                )
                Separateur()
                LigneReglage(
                    stringResource(R.string.about_net_map_title),
                    sousTitre = stringResource(R.string.about_net_map_body),
                )
                Separateur()
                LigneReglage(
                    stringResource(R.string.about_net_nothing_title),
                    sousTitre = stringResource(R.string.about_net_nothing_body),
                )
            }

            // 4. Licence, code source, auteur, bibliothèques.
            Spacer(Modifier.height(12.dp))
            Carte(interieur = PaddingValues(0.dp), espacement = 0.dp) {
                LigneReglage(stringResource(R.string.about_license), valeur = stringResource(R.string.about_license_value))
                Separateur()
                LigneReglage(
                    stringResource(R.string.about_source),
                    sousTitre = stringResource(R.string.about_source_value),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MotisConfig.SOURCE_URL)))
                        } catch (e: ActivityNotFoundException) {
                            // Aucun navigateur installé : rien à ouvrir.
                        }
                    },
                )
                Separateur()
                // À police très agrandie, la mention passe sous « Auteur » au lieu d'écraser le titre lettre par lettre.
                val author = stringResource(R.string.about_author_value)
                if (LocalDensity.current.fontScale >= 1.5f) {
                    LigneReglage(stringResource(R.string.about_author), sousTitre = author)
                } else {
                    LigneReglage(stringResource(R.string.about_author), valeur = author)
                }
                Separateur()
                LigneReglage(
                    stringResource(R.string.about_libraries),
                    valeur = libraries.size.toString(),
                    modifier = Modifier.semantics {
                        stateDescription = if (librariesOpen) librariesOpenText else librariesClosedText
                    },
                    onClick = { librariesOpen = !librariesOpen },
                )
                if (librariesOpen) {
                    Separateur()
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        libraries.forEach { library ->
                            Text(library, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                        }
                    }
                }
            }

            // 5. Crédits, en petit.
            Column(
                Modifier.fillMaxWidth().padding(top = 16.dp, start = 8.dp, end = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(R.string.about_credit_data, R.string.about_credit_map, R.string.about_credit_logo, R.string.about_credit_font)
                    .forEach { id ->
                        Text(
                            stringResource(id),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.texteSecondaire,
                            textAlign = TextAlign.Center,
                        )
                    }
            }
        }
    }
}
