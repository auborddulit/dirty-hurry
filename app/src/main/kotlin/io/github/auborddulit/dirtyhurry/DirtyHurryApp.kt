// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.app.Application
import io.github.auborddulit.dirtyhurry.data.LocaleHelper
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.location.Locator
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.MotisConfig
import io.github.auborddulit.dirtyhurry.notifications.DelayScheduler

open class DirtyHurryApp : Application() {
    lateinit var store: Store
        private set
    lateinit var motis: MotisClient
        internal set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        motis = MotisClient(
            userAgent = MotisConfig.userAgent(BuildConfig.VERSION_NAME),
            language = { LocaleHelper.languageTag(this) },
            near = { Locator.lastKnown(this) },
        )
        DelayScheduler.sync(this, store.settings.value.notifications)
    }
}
