/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.fragments.about

import java.text.DateFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

/** All changes of one date. The part before the first date, if any, has no [title]. */
data class ChangelogRelease(val title: String?, val groups: List<ChangelogGroup>)

/** The changes to one project, or those listed without one. */
data class ChangelogGroup(val title: String?, val changes: List<Change>)

data class Change(val text: String, val commit: String?)

private val RULE = Regex("=+\\s*(.*?)\\s*=+")
private val GROUP = Regex("\\s+\\*\\s+(.+)")
private val COMMIT = Regex("([0-9a-f]{7,40})\\s+(.+)")
private val BULLET = Regex("\\s*[-*•]\\s+(.+)")

/**
 * Reads both the changelog of the build, with dates between two rules and commits grouped by
 * project, and release notes, with dates inside a rule and bulleted lists. Any line that has
 * another form is kept as it is.
 */
fun parseChangelog(text: String): List<ChangelogRelease> {
    val releases = mutableListOf<ChangelogRelease>()
    var title: String? = null
    var groups = mutableListOf<ChangelogGroup>()
    var groupTitle: String? = null
    var changes = mutableListOf<Change>()

    fun endGroup() {
        if (changes.isNotEmpty()) groups += ChangelogGroup(groupTitle, changes)
        groupTitle = null
        changes = mutableListOf()
    }

    fun startRelease(newTitle: String?) {
        endGroup()
        if (groups.isNotEmpty()) releases += ChangelogRelease(title, groups)
        title = newTitle
        groups = mutableListOf()
    }

    var afterRule = false
    for (line in text.lines()) {
        if (line.isBlank()) continue
        val rule = RULE.matchEntire(line.trim())
        val group = GROUP.matchEntire(line)
        when {
            rule != null && rule.groupValues[1].isEmpty() -> {
                // The rule that closes a title is not the start of another one
                afterRule = !afterRule
                continue
            }
            rule != null -> startRelease(rule.groupValues[1])
            afterRule -> {
                startRelease(formatDate(line.trim()))
                continue
            }
            group != null -> {
                endGroup()
                groupTitle = group.groupValues[1].trim()
            }
            else -> {
                val commit = COMMIT.matchEntire(line.trim())
                changes += if (commit != null) {
                    Change(commit.groupValues[2], commit.groupValues[1])
                } else {
                    Change(BULLET.matchEntire(line)?.groupValues?.get(1) ?: line.trim(), null)
                }
            }
        }
    }
    startRelease(null)
    return releases
}

/** The build writes month-day-year. */
private fun formatDate(date: String): String =
    try {
        val parser = SimpleDateFormat("MM-dd-yyyy", Locale.ROOT).apply { isLenient = false }
        DateFormat.getDateInstance(DateFormat.LONG).format(parser.parse(date)!!)
    } catch (e: ParseException) {
        date
    }
