// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Une version du journal des changements. [version] nul : la partie « À venir ». */
data class ChangelogRelease(val version: String?, val date: String?, val intro: String?, val items: List<String>)

/** Lit CHANGELOG.md, qui porte chaque version en français puis en anglais. */
object Changelog {
    fun parse(markdown: String, french: Boolean): List<ChangelogRelease> {
        class Draft(val version: String?, val date: String?) {
            val intro = ArrayList<String>()
            val items = ArrayList<String>()
        }
        val drafts = ArrayList<Draft>()
        var wanted = false
        for (raw in markdown.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("## ") -> {
                    val title = line.removePrefix("## ").trim()
                    val version = title.takeIf { it.firstOrNull()?.isDigit() == true }?.substringBefore(' ')
                    val date = if (version != null) Regex("\\d{4}-\\d{2}-\\d{2}").find(title)?.value else null
                    drafts.add(Draft(version, date))
                    wanted = false
                }
                line.startsWith("### ") -> {
                    val language = line.removePrefix("### ").trim().lowercase()
                    wanted = if (french) language.startsWith("fran") else language.startsWith("engl")
                }
                line.startsWith("# ") || line.isEmpty() || drafts.isEmpty() || !wanted -> Unit
                line.startsWith("- ") -> drafts.last().items.add(line.removePrefix("- ").trim())
                else -> drafts.last().intro.add(line)
            }
        }
        return drafts
            .filter { it.items.isNotEmpty() || it.intro.isNotEmpty() }
            .map { ChangelogRelease(it.version, it.date, it.intro.joinToString(" ").takeIf(String::isNotBlank), it.items) }
    }
}
