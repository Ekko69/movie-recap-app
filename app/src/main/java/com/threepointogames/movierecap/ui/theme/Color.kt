package com.threepointogames.movierecap.ui.theme

import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// User Provided Palette
val GomoDeepDark = Color(0xFF06050b)      // Background
val GomoSurfacePurple = Color(0xFF20162C) // Card Surface
val GomoHeaderPurple = Color(0xFF2f1e43)  // Header/Surface Variant
val GomoPrimaryPink = Color(0xFFff0060)   // Main Buttons ("Buy Now")
val GomoSecondaryMint = Color(0xFF78fac3) // Accents ("Sim Offers")
val GomoMagentaLight = Color(0xFFbd369e)  // Gradients
val GomoPurpleMid = Color(0xFFb448b5)     // Gradients
val GomoPinkDark = Color(0xFFa00d53)      // Accents

val TextWhite = Color(0xFFFFFFFF)
val TextGrey = Color(0xFFB3B3B3)

// --- Paywall dialog palette -------------------------------------------------
// DownloadLimitDialog and TipJarDialog each declared these privately, duplicating
// the same seven hex values across two files and introducing a violet family that
// existed nowhere else in the app. Tokenized here so there is one definition.
// NOTE: this violet is still unrelated to GomoPrimaryPink/GomoPurpleMid, and these
// dialogs are light surfaces inside a force-dark app. Reconciling that is a design
// decision, not a refactor — see the review notes.
val PaywallViolet = Color(0xFF6D28D9)
val PaywallVioletLight = Color(0xFFEDE9FE)
val PaywallVioletGradientStart = Color(0xFF8B5CF6)
val PaywallVioletGradientEnd = Color(0xFF5B21B6)
val PaywallTextDark = Color(0xFF111827)
val PaywallTextMuted = Color(0xFF6B7280)
val PaywallBorderGray = Color(0xFFE5E7EB)
