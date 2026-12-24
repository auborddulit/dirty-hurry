// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.auborddulit.dirtyhurry.model.TicketLinks

/** Passage à The French Tchou pour montrer un billet. Tout reste sur le téléphone. */
object TicketApp {
    private fun intent(link: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(TicketLinks.PACKAGE)

    /**
     * Vrai si The French Tchou est installé **et** sait ouvrir un billet (depuis sa version 0.9.2) : sinon le bouton
     * n'est pas montré. Le manifeste (bloc `queries`) autorise Dirty Hurry à le savoir.
     */
    fun canOpen(context: Context): Boolean = intent(TicketLinks.PREFIX).resolveActivity(context.packageManager) != null

    /** Ouvre le billet. Faux si The French Tchou ne s'est pas ouvert (désinstallé entre-temps, par exemple). */
    fun open(context: Context, link: String): Boolean = try {
        context.startActivity(intent(link))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
