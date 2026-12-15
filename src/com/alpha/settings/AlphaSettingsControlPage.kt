/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.alpha.settings

import android.content.Context
import android.icu.text.NumberFormat
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.settingslib.spa.framework.common.SettingsPageProvider
import com.android.settingslib.spa.framework.common.SpaEnvironmentFactory
import com.android.settingslib.spa.framework.compose.HighlightBox
import com.android.settingslib.spa.framework.compose.LocalNavController
import com.android.settingslib.spa.search.SearchablePage
import com.android.settingslib.spa.search.SearchablePage.SearchItem
import com.android.settingslib.spa.widget.preference.ListPreference
import com.android.settingslib.spa.widget.preference.ListPreferenceModel
import com.android.settingslib.spa.widget.preference.ListPreferenceOption
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spa.widget.preference.SliderPreference
import com.android.settingslib.spa.widget.preference.SliderPreferenceModel
import com.android.settingslib.spa.widget.preference.SwitchPreference
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import com.android.settingslib.spa.widget.scaffold.RegularScaffold
import com.android.settingslib.spa.widget.ui.Category
import com.android.settingslib.spa.widget.ui.SettingsBody

data class AlphaControl(
    val id: String,
    val title: Int,
    val summary: (Context) -> String = { "" },
    val value: AlphaSettingValue? = null,
    val choices: ((Context) -> List<ListPreferenceOption>)? = null,
    /**
     * A slider over this range instead of a switch, with buttons that step it. The value is written
     * when a drag ends or a button moves it.
     */
    val range: IntRange? = null,
    /** The slider's value as the row shows it, such as [percentText]. */
    val valueText: ((Context, Int) -> String)? = null,
    /** The value the slider's reset button returns to; none without it. */
    val default: ((Context) -> Int)? = null,
    val route: String? = null,
    val onClick: ((Context) -> Unit)? = null,
    val available: (Context) -> Boolean = { true },
    val enabled: (Context) -> Boolean = { true },
    /** Names of settings this row now leads to, so that search still finds them here. */
    val searchKeywords: List<Int> = emptyList(),
)

/** A share in percent, as the locale writes it. */
fun percentText(context: Context, value: Int): String =
    NumberFormat.getPercentInstance(context.resources.configuration.locales[0])
        .format(value / 100.0)

data class AlphaControlGroup(
    val title: Int,
    val controls: List<AlphaControl>,
    val footer: (@Composable (Context, Int) -> Unit)? = null,
)

data class AlphaSettingsPage(
    val route: String,
    val title: Int,
    val groups: List<AlphaControlGroup>,
    val observe: (Context, () -> Unit) -> (() -> Unit),
    val available: (Context) -> Boolean = { true },
) {
    init {
        val ids = groups.flatMap { it.controls }.map { it.id }
        require(ids.none(String::isBlank) && ids.distinct().size == ids.size)
    }
}

internal class AlphaSettingsControlPage(private val page: AlphaSettingsPage) :
    SettingsPageProvider, SearchablePage, SearchResultLinks {
    override val name = page.route

    override fun openFromSearch(context: Context, itemKey: String): Boolean {
        val row = page.groups.flatMap { it.controls }.firstOrNull { it.id == itemKey }
        val open = row?.onClick
        if (open == null || row.value != null || row.route != null) return false
        if (!page.available(context) || !row.available(context) || !row.enabled(context)) {
            return false
        }
        open(context)
        return true
    }

    override fun isEnabled(arguments: Bundle?) =
        page.available(SpaEnvironmentFactory.instance.appContext)

    override fun getTitle(arguments: Bundle?) =
        getPageTitleForSearch(SpaEnvironmentFactory.instance.appContext)

    override fun getPageTitleForSearch(context: Context) = context.getString(page.title)

    override fun getSearchItems(context: Context): List<SearchItem> =
        page.groups
            .flatMap { it.controls }
            .filter { page.available(context) && it.available(context) }
            .map { control ->
                SearchItem(
                    control.id,
                    context.getString(control.title),
                    (listOf(control.summary(context)) +
                            control.searchKeywords.map(context::getString))
                        .filter { it.isNotEmpty() }
                        .joinToString(", "),
                )
            }

    @Composable
    override fun Page(arguments: Bundle?) {
        val context = LocalContext.current
        if (!page.available(context)) {
            RegularScaffold(title = context.getString(page.title)) {
                SettingsBody(context.getString(R.string.alpha_setting_unavailable))
            }
            return
        }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val navigator = LocalNavController.current
        var revision by remember { mutableIntStateOf(0) }
        DisposableEffect(context, lifecycle, page) {
            var stop: (() -> Unit)? = null
            fun start() {
                if (stop == null) stop = page.observe(context) { revision++ }
                revision++
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> start()
                    Lifecycle.Event.ON_RESUME -> revision++
                    Lifecycle.Event.ON_STOP -> {
                        stop?.invoke()
                        stop = null
                    }
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
            onDispose {
                lifecycle.removeObserver(observer)
                stop?.invoke()
            }
        }
        val currentRevision = revision
        RegularScaffold(title = context.getString(page.title)) {
            for (group in page.groups) {
                val rows = group.controls.filter { it.available(context) }
                if (rows.isNotEmpty())
                    key(group.title) {
                        Category(title = context.getString(group.title)) {
                            for (row in rows) key(row.id) {
                                val value = row.value
                                val selected = value?.read?.invoke(context) ?: 0
                                val title = context.getString(row.title)
                                // Read while composing: a preference's lambdas are remembered by
                                // what they capture, so one that read the setting itself would
                                // keep its first answer when the page refreshes.
                                val rowSummary = row.summary(context)
                                val rowEnabled = row.enabled(context)
                                fun write(next: Int) {
                                    if (!row.available(context) || !row.enabled(context)) return
                                    val success =
                                        runCatching { value?.write?.invoke(context, next) == true }
                                            .getOrDefault(false)
                                    revision++
                                    if (!success)
                                        Toast.makeText(
                                                context,
                                                R.string.alpha_setting_write_failed,
                                                Toast.LENGTH_SHORT,
                                            )
                                            .show()
                                }
                                HighlightBox(row.id) {
                                    when {
                                        value == null ->
                                            Preference(
                                                object : PreferenceModel {
                                                    override val title = title
                                                    override val summary = { rowSummary }
                                                    override val enabled = { rowEnabled }
                                                    override val onClick = {
                                                        if (
                                                            row.available(context) &&
                                                                row.enabled(context)
                                                        ) {
                                                            row.route?.let {
                                                                navigator.navigate(it)
                                                            } ?: row.onClick?.invoke(context)
                                                        }
                                                        Unit
                                                    }
                                                }
                                            )
                                        row.choices != null -> {
                                            val options = row.choices.invoke(context)
                                            val selection =
                                                remember(selected) { mutableIntStateOf(selected) }
                                            ListPreference(
                                                object : ListPreferenceModel {
                                                    override val title = title
                                                    override val enabled = { rowEnabled }
                                                    override val options = options
                                                    override val selectedId = selection
                                                    override val onIdSelected: (Int) -> Unit =
                                                        { next ->
                                                            if (
                                                                row.choices.invoke(context).any {
                                                                    it.id == next
                                                                }
                                                            ) {
                                                                write(next)
                                                            }
                                                        }
                                                }
                                            )
                                        }
                                        row.range != null -> {
                                            var position by
                                                remember(selected) { mutableIntStateOf(selected) }
                                            val format = row.valueText
                                            val reset = row.default?.invoke(context)
                                            SliderPreference(
                                                object : SliderPreferenceModel {
                                                    override val title = title
                                                    override val initValue = selected
                                                    override val valueRange: IntRange = row.range
                                                    override val valueText: ((Int) -> String)? =
                                                        if (format == null) null
                                                        else { value -> format(context, value) }
                                                    override val defaultValue = reset
                                                    override val stepButtons = true
                                                    override val onValueChange: (Int) -> Unit = {
                                                        position = it
                                                    }
                                                    override val onValueChangeFinished: () -> Unit =
                                                        {
                                                            write(position)
                                                        }
                                                }
                                            )
                                        }
                                        else ->
                                            SwitchPreference(
                                                object : SwitchPreferenceModel {
                                                    override val title = title
                                                    override val summary = { rowSummary }
                                                    override val checked = { selected != 0 }
                                                    override val changeable = { rowEnabled }
                                                    override val onCheckedChange:
                                                        (Boolean) -> Unit =
                                                        {
                                                            write(if (it) 1 else 0)
                                                        }
                                                }
                                            )
                                    }
                                }
                            }
                            group.footer?.invoke(context, currentRevision)
                        }
                    }
            }
        }
    }
}
