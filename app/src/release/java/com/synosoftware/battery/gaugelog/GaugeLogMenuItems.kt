package com.synosoftware.battery.gaugelog

import androidx.compose.runtime.Composable

/** The gauge log exists in the debug build only, so the release menu gets no items for it. */
@Composable
fun GaugeLogMenuItems(onDismiss: () -> Unit) = Unit
