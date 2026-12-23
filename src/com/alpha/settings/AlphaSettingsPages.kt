/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.alpha.settings

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.settingslib.spa.framework.common.SettingsPageProvider
import com.android.settingslib.spa.framework.common.SpaEnvironmentFactory
import com.android.settingslib.spa.framework.compose.HighlightBox
import com.android.settingslib.spa.framework.compose.LocalNavController
import com.android.settingslib.spa.search.SearchablePage
import com.android.settingslib.spa.search.SearchablePage.SearchItem
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spa.widget.scaffold.RegularScaffold
import com.android.settingslib.spa.widget.ui.Category
import com.android.settingslib.spa.widget.ui.SettingsIcon

object AlphaSettingsPages {
    const val HOME = "AlphaSettings"
    const val AT_A_GLANCE = "AlphaAtAGlance"
    const val MENU_KEY = "top_level_alpha"
    const val BUTTONS = "AlphaButtons"
    const val BUTTON_BACKLIGHT = "AlphaButtonBacklight"
    const val LIGHTS = "AlphaLights"
    const val LOCKSCREEN = "AlphaLockscreen"
    const val DYNAMIC_ISLAND = "AlphaDynamicIsland"
    const val MISC = "AlphaMisc"
    const val POWER_MENU = "AlphaPowerMenu"
    const val QUICK_SETTINGS = "AlphaQuickSettings"
    const val SMART_PIXELS = "AlphaSmartPixels"
    const val STATUS_BAR = "AlphaStatusBar"
    const val NETWORK_TRAFFIC = "AlphaNetworkTraffic"
    const val STATUS_ICONS = "AlphaStatusIcons"

    fun owns(route: String): Boolean =
        route in
            setOf(
                HOME,
                AT_A_GLANCE,
                BUTTONS,
                BUTTON_BACKLIGHT,
                LIGHTS,
                LOCKSCREEN,
                DYNAMIC_ISLAND,
                MISC,
                POWER_MENU,
                STATUS_BAR,
                QUICK_SETTINGS,
                SMART_PIXELS,
                NETWORK_TRAFFIC,
                STATUS_ICONS,
            )

    /**
     * Opens what the row [itemKey] of the page [route] opens when tapped, for a search result whose
     * row only leads to another screen, such as Alpha Visuals. Returns false when the result belongs
     * on the page itself.
     */
    fun openSearchResult(context: Context, route: String, itemKey: String): Boolean =
        (SpaEnvironmentFactory.instance.pageProviderRepository.value.getProviderOrNull(route)
                as? SearchResultLinks)
            ?.openFromSearch(context, itemKey) == true

    fun create(
        sections: List<AlphaSettingsSection>,
        pages: List<AlphaSettingsPage> = emptyList(),
    ): List<SettingsPageProvider> {
        require(pages.map { it.route }.distinct().size == pages.size)
        require(pages.none { it.route == HOME })
        return listOf(AlphaSettingsHomePage(AlphaSettingsRegistry(sections))) +
            pages.map(::AlphaSettingsControlPage)
    }
}

/** A page whose rows may lead off it, so that their search results can go straight there. */
internal interface SearchResultLinks {
    /** Opens what the row [itemKey] opens if it leads off the page; false if it doesn't. */
    fun openFromSearch(context: Context, itemKey: String): Boolean
}

private class AlphaSettingsHomePage(private val registry: AlphaSettingsRegistry) :
    SettingsPageProvider, SearchablePage, SearchResultLinks {
    override val name = AlphaSettingsPages.HOME

    override fun openFromSearch(context: Context, itemKey: String): Boolean {
        val section =
            registry.availableSections(context).firstOrNull { it.id == itemKey && it.route == null }
                ?: return false
        section.onClick(context)
        return true
    }

    override fun getTitle(arguments: Bundle?): String =
        getPageTitleForSearch(SpaEnvironmentFactory.instance.appContext)

    override fun getPageTitleForSearch(context: Context): String =
        context.getString(R.string.alpha_settings_title)

    override fun getSearchItems(context: Context): List<SearchItem> =
        // The hub result has no row to highlight; section results target their stable IDs.
        listOf(
            SearchItem(
                "",
                getPageTitleForSearch(context),
                context.getString(R.string.alpha_settings_summary),
            )
        ) +
            registry.availableSections(context).map { section ->
                SearchItem(
                    section.id,
                    context.getString(section.title),
                    context.getString(section.summary),
                )
            }

    @Composable
    override fun Page(arguments: Bundle?) {
        val context = LocalContext.current
        val navigator = LocalNavController.current
        val sections = registry.availableSections(context)
        RegularScaffold(
            title = stringResource(R.string.alpha_settings_title),
            isFirstLayerPageWhenEmbedded = true,
        ) {
            Category {
                for (section in sections) {
                    key(section.id) {
                        HighlightBox(section.id) {
                            Preference(
                                object : PreferenceModel {
                                    override val title = context.getString(section.title)
                                    override val summary = { context.getString(section.summary) }
                                    override val icon =
                                        @Composable { SettingsIcon(imageVector = section.icon) }
                                    override val onClick = {
                                        if (section.isAvailable(context)) {
                                            section.route?.let { navigator.navigate(it) }
                                                ?: section.onClick(context)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
