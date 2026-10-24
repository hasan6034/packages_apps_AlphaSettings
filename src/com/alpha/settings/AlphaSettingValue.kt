/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.alpha.settings

import android.content.Context

/** Storage stays in the host; writes report readback success to the page. */
data class AlphaSettingValue(val read: (Context) -> Int, val write: (Context, Int) -> Boolean)
