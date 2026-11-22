package com.threepointogames.movierecap.ui.components

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.threepointogames.movierecap.R
import com.threepointogames.movierecap.util.PurchaseManager

// Shared paywall tokens — see ui/theme/Color.kt
private val Purple = com.threepointogames.movierecap.ui.theme.PaywallViolet
private val PurpleLight = com.threepointogames.movierecap.ui.theme.PaywallVioletLight
private val PurpleGradientStart = com.threepointogames.movierecap.ui.theme.PaywallVioletGradientStart
private val PurpleGradientEnd = com.threepointogames.movierecap.ui.theme.PaywallVioletGradientEnd
private val TextDark = com.threepointogames.movierecap.ui.theme.PaywallTextDark
private val TextMuted = com.threepointogames.movierecap.ui.theme.PaywallTextMuted
private val BorderGray = com.threepointogames.movierecap.ui.theme.PaywallBorderGray

@Composable
fun DownloadLimitDialog(
    onDismiss: () -> Unit,
    onUnlock: () -> Unit
) {
    val price = PurchaseManager.productPriceDownloads.ifEmpty { "\$4" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            // Scrolls when the copy is taller than the screen (longer Burmese/Thai text on
            // small phones pushed the bottom of the card off-screen).
            Box(
                modifier = Modifier
                    .padding(vertical = 24.dp)
                    .width(340.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White, RoundedCornerShape(24.dp))
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .clickable(enabled = false) {}
            ) {
                // Close button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color(0xFF9CA3AF),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 32.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Download icon in light purple circle
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(PurpleLight, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            colorFilter = ColorFilter.tint(Purple)
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // Title
                    Text(stringResource(R.string.dl_limit_unlock), fontSize = 20.sp, fontWeight = FontWeight.Normal, color = TextDark)
                    Text(
                        stringResource(R.string.dl_limit_unlimited),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Purple,
                        letterSpacing = 1.sp
                    )
                    Text(
                        stringResource(R.string.dl_limit_movie_downloads),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(Modifier.height(14.dp))

                    // Subtitle with "No limits!" in purple
                    val body = stringResource(R.string.dl_limit_body)
                    val noLimits = stringResource(R.string.dl_limit_no_limits)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = TextMuted)) {
                                append(body)
                                append(" ")
                            }
                            withStyle(SpanStyle(color = Purple, fontWeight = FontWeight.Bold)) {
                                append(noLimits)
                            }
                        },
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 21.sp
                    )

                    Spacer(Modifier.height(24.dp))

                    // 3 feature items — Box dividers to avoid Divider's fillMaxWidth side effect
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        FeatureItem(R.drawable.ic_infinity, stringResource(R.string.dl_feature_unlimited))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(72.dp)
                                .background(BorderGray)
                        )
                        FeatureItem(R.drawable.ic_download, stringResource(R.string.dl_feature_hq))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(72.dp)
                                .background(BorderGray)
                        )
                        FeatureItem(R.drawable.ic_phone_outline, stringResource(R.string.dl_feature_offline))
                    }

                    Spacer(Modifier.height(28.dp))

                    // CTA button with purple gradient
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(PurpleGradientStart, PurpleGradientEnd)
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onUnlock() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(R.string.dl_unlock_now_for, price),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Footer with lock icon from our own XML drawable
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            colorFilter = ColorFilter.tint(Purple)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.dl_secure_instant),
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureItem(iconRes: Int, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(88.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .border(1.5.dp, Purple, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(Purple)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            fontSize = 12.sp,
            color = TextDark,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
