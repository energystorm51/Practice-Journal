package dev.practicejournal.components

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import dev.practicejournal.R
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.core.vows.model.VowSummary

/** A vow's own name, or its type, total and unit when it has none: 白话佛法 1000 篇. */
fun Resources.vowName(type: PracticeType, name: String?, total: Int): String =
    name ?: getString(R.string.vows_default_name, getString(type.nameRes), total, getString(type.unitRes))

@Composable
fun vowName(vow: VowSummary): String = LocalResources.current.vowName(vow.type, vow.name, vow.total)

@Composable
fun vowName(row: VowRow): String = LocalResources.current.vowName(row.type, row.name, row.total)
