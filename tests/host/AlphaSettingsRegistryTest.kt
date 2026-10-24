/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.alpha.settings

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector

/** Model-only host fixtures; Android and Compose boundary types are supplied by run.py. */
fun main() {
    val context = Context()
    fun section(id: String, available: (Context) -> Boolean = { true }) =
        AlphaSettingsSection(id, 1, 2, ImageVector(), {}, available)

    for (count in listOf(0, 1, 3, 32)) {
        val sections = List(count) { section("section_$it") }
        check(AlphaSettingsRegistry(sections).availableSections(context) == sections)
    }

    var supported = false
    val sections = listOf(section("visuals"), section("hardware") { supported })
    val registry = AlphaSettingsRegistry(sections)
    check(registry.availableSections(context).map { it.id } == listOf("visuals"))
    supported = true
    check(registry.availableSections(context) == sections)
    supported = false
    check(registry.availableSections(context).map { it.id } == listOf("visuals"))

    for (invalid in listOf(listOf(section(" ")), listOf(section("same"), section("same")))) {
        check(runCatching { AlphaSettingsRegistry(invalid) }.exceptionOrNull()
            is IllegalArgumentException)
    }

    val callerList = mutableListOf(section("visuals"))
    val snapshot = AlphaSettingsRegistry(callerList)
    callerList.clear()
    check(snapshot.availableSections(context).single().id == "visuals")
    println("AlphaSettings registry: empty/one/few/many, capability refresh, IDs and snapshot passed")
}
