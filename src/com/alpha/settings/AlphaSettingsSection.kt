/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.alpha.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector

/** A destination shared by the hub and search, independent of its arrangement. */
data class AlphaSettingsSection(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    val icon: ImageVector,
    val onClick: (Context) -> Unit,
    val isAvailable: (Context) -> Boolean = { true },
    val route: String? = null,
)

internal class AlphaSettingsRegistry(sections: List<AlphaSettingsSection>) {
    private val sections = sections.toList()

    init {
        require(sections.all { it.id.isNotBlank() }) { "Alpha section IDs must not be blank" }
        require(sections.map { it.id }.distinct().size == sections.size) {
            "Alpha section IDs must be unique"
        }
    }

    fun availableSections(context: Context): List<AlphaSettingsSection> =
        sections.filter { it.isAvailable(context) }
}
