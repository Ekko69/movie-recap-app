package com.threepointogames.movierecap.ui

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * Stable stand-in for Compose's pluralStringResource, which is still experimental in
 * compose-ui 1.4. Reading LocalConfiguration ties the result to locale changes.
 */
@Composable
@ReadOnlyComposable
fun pluralString(@PluralsRes id: Int, count: Int, vararg formatArgs: Any): String {
    LocalConfiguration.current
    return LocalContext.current.resources.getQuantityString(id, count, *formatArgs)
}
