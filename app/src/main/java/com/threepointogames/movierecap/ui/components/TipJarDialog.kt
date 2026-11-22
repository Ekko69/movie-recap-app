package com.threepointogames.movierecap.ui.components

import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.threepointogames.movierecap.util.PurchaseManager

// Shared paywall tokens — see ui/theme/Color.kt
private val Purple = com.threepointogames.movierecap.ui.theme.PaywallViolet
private val PurpleLight = com.threepointogames.movierecap.ui.theme.PaywallVioletLight
private val TextDark = com.threepointogames.movierecap.ui.theme.PaywallTextDark
private val TextMuted = com.threepointogames.movierecap.ui.theme.PaywallTextMuted
private val BorderGray = com.threepointogames.movierecap.ui.theme.PaywallBorderGray

/** A single tip tier. [productId] must be one of [PurchaseManager.TIP_PRODUCT_IDS]. */
private data class TipTier(val productId: String, val emoji: String, @androidx.annotation.StringRes val label: Int)

private val TIERS = listOf(
    TipTier(PurchaseManager.TIP_COFFEE, "☕", R.string.tip_coffee),
    TipTier(PurchaseManager.TIP_DONUT, "🍩", R.string.tip_donut),
    TipTier(PurchaseManager.TIP_PIZZA, "🍕", R.string.tip_pizza),
    TipTier(PurchaseManager.TIP_BURGER, "🍔", R.string.tip_burger),
    TipTier(PurchaseManager.TIP_FEAST, "🎁", R.string.tip_feast)
)

@Composable
fun TipJarDialog(
    onDismiss: () -> Unit,
    onTip: (String) -> Unit
) {
    val showThanks = PurchaseManager.tipThanksPending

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

                if (showThanks) {
                    ThankYouPanel()
                } else {
                    TipTierList(onTip = onTip)
                }
            }
        }
    }
}

@Composable
private fun TipTierList(onTip: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(PurpleLight, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("☕", fontSize = 40.sp)
        }

        Spacer(Modifier.height(20.dp))

        Text(stringResource(R.string.tip_title_small), fontSize = 20.sp, fontWeight = FontWeight.Normal, color = TextDark)
        Text(
            stringResource(R.string.tip_title_big),
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Purple,
            letterSpacing = 1.sp
        )

        Spacer(Modifier.height(14.dp))

        val body = stringResource(R.string.tip_body)
        val noStrings = stringResource(R.string.tip_no_strings)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = TextMuted)) {
                    append(body)
                    append(" ")
                }
                withStyle(SpanStyle(color = Purple, fontWeight = FontWeight.Bold)) {
                    append(noStrings)
                }
            },
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(20.dp))

        // Scrollable — five tiers exceed the dialog height on small phones
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TIERS.forEach { tier ->
                TipTierRow(
                    tier = tier,
                    price = PurchaseManager.tipPrices[tier.productId],
                    onClick = { onTip(tier.productId) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            stringResource(R.string.secure_payment_google_play),
            fontSize = 12.sp,
            color = TextMuted
        )
    }
}

@Composable
private fun TipTierRow(
    tier: TipTier,
    price: String?,
    onClick: () -> Unit
) {
    // A tier with no price fetched from Play is not purchasable — show it, but inert.
    val isAvailable = !price.isNullOrEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(
                if (isAvailable) Color.White else Color(0xFFFAFAFA),
                RoundedCornerShape(16.dp)
            )
            .border(
                1.5.dp,
                if (isAvailable) Purple.copy(alpha = 0.35f) else BorderGray,
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = isAvailable) { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(tier.emoji, fontSize = 26.sp)

        Spacer(Modifier.width(14.dp))

        Text(
            stringResource(tier.label),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (isAvailable) TextDark else TextMuted,
            modifier = Modifier.weight(1f)
        )

        Text(
            if (isAvailable) price!! else "—",
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isAvailable) Purple else TextMuted
        )
    }
}

@Composable
private fun ThankYouPanel() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 40.dp, bottom = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(PurpleLight, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("🎉", fontSize = 44.sp)
        }

        Spacer(Modifier.height(20.dp))

        Text(
            stringResource(R.string.tip_thank_you),
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Purple,
            letterSpacing = 1.sp
        )

        Spacer(Modifier.height(14.dp))

        Text(
            stringResource(R.string.tip_thanks_body),
            fontSize = 14.sp,
            color = TextMuted,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp
        )
    }
}
