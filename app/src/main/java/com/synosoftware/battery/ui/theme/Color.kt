package com.synosoftware.battery.ui.theme

import androidx.compose.ui.graphics.Color

// Core palette.
val Slate950 = Color(0xFF060E20)
val Slate900 = Color(0xFF0B1326)
val Slate850 = Color(0xFF131B2E)
val Slate800 = Color(0xFF171F33)
val Slate700 = Color(0xFF222A3D)
val Slate600 = Color(0xFF2D3449)
val Slate500 = Color(0xFF3C4A5F)
val Slate300 = Color(0xFFBACAC5)
val Slate200 = Color(0xFFD4D9E1)
val Slate100 = Color(0xFFF4FBF8)

val Teal100 = Color(0xFFB9FFF4)
val Teal300 = Color(0xFF57F1DB)
val Teal400 = Color(0xFF3CDDC7)
val Teal500 = Color(0xFF26C6DA)
val Teal600 = Color(0xFF006B5F)

val Amber200 = Color(0xFFFFD1AA)
val Amber300 = Color(0xFFFFB875)
val Amber500 = Color(0xFFFFB300)
val Amber600 = Color(0xFFB46A00)

val Green300 = Color(0xFF7EE2A8)
val Red300 = Color(0xFFFFB4AB)
val Red600 = Color(0xFF93000A)

// Semantic theme tokens.
val LightBackground = Color(0xFFF3F8F8)
val LightSecondaryContainer = Color(0xFFBFD7D3)
val LightOnSecondaryContainer = Slate900
val LightTertiaryContainer = Color(0xFFE3F6EC)
val LightOnTertiaryContainer = Color(0xFF16694B)
val LightSurfaceVariant = Color(0xFFE3ECEB)
val LightSurfaceContainerLow = Color.White
val LightSurfaceContainer = Color.White
val LightSurfaceContainerHigh = Color(0xFFE3ECEB)
val LightSurfaceContainerHighest = Color(0xFFD8E3E1)
val LightOutlineVariant = Color(0xFFCBD8D6)
val LightOnSurfaceVariant = Color(0xFF465467)
val LightRim = Color(0xFF9FB4B1)
val LightGlass = Color(0x9EFFFFFF)
val LightError = Color(0xFFBA1A1A)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF93000A)

val DarkBackground = Color(0xFF070D1B)
val DarkPrimaryContainer = Color(0xFF2DD4BF)
val DarkOnPrimaryContainer = Color(0xFF00574D)
val DarkSecondaryContainer = Color(0xFF224551)
val DarkOnSecondaryContainer = Slate200
val DarkSurfaceContainerLowest = Slate950
val DarkSurfaceContainerLow = Color(0xFF121A2C)
val DarkSurfaceContainer = Color(0xFF121A2C)
val DarkSurfaceContainerHigh = Color(0xFF1F2A40)
val DarkSurfaceContainerHighest = Slate600
val DarkOutlineVariant = Color(0xFF26324A)
val DarkOnSurface = Color(0xFFE8EEF4)
val DarkOnSurfaceVariant = Color(0xFFA9B7C6)
val DarkRim = Color(0xFF4A5B78)
val DarkGlass = Color(0x0BFFFFFF)
val DarkErrorContainer = Red600
val DarkOnErrorContainer = Color(0xFFFFDAD6)

// Temperature, from cold to very hot: on dark, for large surfaces on light, and for small shapes on light.
val HeatDark1 = Color(0xFF4CC9F0)
val HeatDark2 = Color(0xFF2FE6C8)
val HeatDark3 = Color(0xFF4BEBA8)
val HeatDark4 = Color(0xFFC6E85A)
val HeatDark5 = Color(0xFFE4E35A)
val HeatDark6 = Color(0xFFFFA63D)
val HeatDark7 = Color(0xFFFF5A47)
val HeatLight1 = Color(0xFF1FB2DC)
val HeatLight2 = Color(0xFF12BFA2)
val HeatLight3 = Color(0xFF2FC58A)
val HeatLight4 = Color(0xFFA9CF2F)
val HeatLight5 = Color(0xFFCFCB2A)
val HeatLight6 = Color(0xFFFA9A2A)
val HeatLight7 = Color(0xFFF0523F)
val HeatDeep1 = Color(0xFF0B8FB8)
val HeatDeep2 = Color(0xFF0C8F7C)
val HeatDeep3 = Color(0xFF23905F)
val HeatDeep4 = Color(0xFF5C9A0A)
val HeatDeep5 = Color(0xFF7A9400)
val HeatDeep6 = Color(0xFFC76300)
val HeatDeep7 = Color(0xFFD8402E)

/** The dark ink on the light of the battery, which is bright in both themes. */
val InkOnLight = Color(0xFF04201F)

/** What the light of the battery fades to at its bottom. */
val LightDepth = Color(0xFF0A3A66)
