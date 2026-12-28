package com.lynxlock.app.ui.theme

import androidx.compose.ui.graphics.Color

// Core brand tokens (DESIGN.md section 2).
val ObsidianBlack = Color(0xFF0A0A0D)
val GraphiteSlate = Color(0xFF16161C)
val FocusAmber = Color(0xFFFFB020)
val WarmIvory = Color(0xFFF4F1EA)
val AshGray = Color(0xFF6E6E78)
val SignalCrimson = Color(0xFFE5484D)

// Derived UI tokens.
val SurfaceElevated = Color(0xFF1E1E26)
val BorderSubtle = Color(0xFF24242E)
val BorderStrong = Color(0xFF343442)
val TextSecondary = Color(0xFF9A9AA6)
val AmberContainer = Color(0xFF241A08)
val AmberOnPrimary = Color(0xFF0A0A0D)
val CrimsonContainer = Color(0xFF261113)
val SignalGreen = Color(0xFF3DD68C)
val GreenContainer = Color(0xFF10251A)

// Component states from DESIGN.md section 6.
val AmberDisabledContainer = Color(0xFF2A261D)
val ModalScrim = Color(0xB3000000)
val Transparent = Color(0x00000000)

// App monogram badge tones, restricted to the brand palette.
val BadgeContainerTones = listOf(SurfaceElevated, GraphiteSlate, AmberContainer, BorderStrong)
val BadgeContentTones = listOf(WarmIvory, WarmIvory, FocusAmber, WarmIvory)
