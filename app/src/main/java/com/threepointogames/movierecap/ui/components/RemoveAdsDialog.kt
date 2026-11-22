package com.threepointogames.movierecap.ui.components

import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.threepointogames.movierecap.util.AdFreePassManager
import com.threepointogames.movierecap.util.AdManager
import com.threepointogames.movierecap.util.AnalyticsManager
import com.threepointogames.movierecap.util.ConsentManager
import com.threepointogames.movierecap.util.RemoteConfigManager
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.threepointogames.movierecap.util.PurchaseManager

@Composable
fun RemoveAdsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isAdFree = PurchaseManager.isAdFree
    val productPrice = PurchaseManager.productPrice
    val priceLabel = if (productPrice.isNotEmpty()) stringResource(R.string.remove_ads_price_label, productPrice) else stringResource(R.string.home_remove_ads)

    // Free path: watch one rewarded ad for a temporary ad-free pass (Remote Config controlled).
    val passHours = remember { RemoteConfigManager.rewardAdFreeHours }
    val passExpiresAt = AdFreePassManager.expiresAtMs
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var rewardedReady by remember { mutableStateOf(AdManager.isRewardedAdReady()) }
    val passActive = AdFreePassManager.isActive(now) && passExpiresAt > 0
    val canOfferPass = !isAdFree && !passActive && RemoteConfigManager.rewardAdFreeEnabled &&
        ConsentManager.canRequestAds
    // The pass ticks while the dialog is open; also polls the rewarded ad's load state.
    LaunchedEffect(Unit) {
        AdManager.loadRewarded(context)
        while (true) {
            now = System.currentTimeMillis()
            rewardedReady = AdManager.isRewardedAdReady()
            kotlinx.coroutines.delay(1000)
        }
    }
    LaunchedEffect(canOfferPass) {
        if (canOfferPass) AnalyticsManager.logAdFreePassOffered(passHours)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isAdFree) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(60.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.remove_ads_thanks_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.remove_ads_thanks_body),
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.remove_ads_awesome), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            } else {
                // Header
                Text(
                    text = stringResource(R.string.remove_ads_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.remove_ads_body),
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                if (passActive) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val remaining = AdFreePassManager.remainingMs(now)
                    val totalMin = (remaining + 59_999) / 60_000
                    Text(
                        text = stringResource(
                            R.string.adfree_pass_active,
                            stringResource(R.string.adfree_pass_time, totalMin / 60, totalMin % 60)
                        ),
                        color = Color(0xFF4CAF50),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(Color(0xFF4CAF50).copy(alpha = 0.12f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Divider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(20.dp))

                // Perks list
                PerkRow(emoji = "🚫", text = stringResource(R.string.remove_ads_perk_banners))
                Spacer(modifier = Modifier.height(12.dp))
                PerkRow(emoji = "⚡", text = stringResource(R.string.remove_ads_perk_interstitials))
                Spacer(modifier = Modifier.height(12.dp))
                PerkRow(emoji = "🎬", text = stringResource(R.string.remove_ads_perk_interruptions))
                Spacer(modifier = Modifier.height(12.dp))
                PerkRow(emoji = "♾️", text = stringResource(R.string.remove_ads_perk_lifetime))

                Spacer(modifier = Modifier.height(24.dp))

                // Purchase button
                Button(
                    onClick = {
                        val activity = context as? Activity
                        if (activity != null) {
                            PurchaseManager.launchPurchaseFlow(activity) { errorMsg ->
                                Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
                            }
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = priceLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.secure_payment_google_play),
                    color = Color.Gray,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                if (canOfferPass) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            val activity = context as? Activity ?: return@OutlinedButton
                            if (!AdManager.isRewardedAdReady()) {
                                AdManager.loadRewarded(context)
                                Toast.makeText(context, R.string.adfree_pass_unavailable, Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            AdManager.showRewarded(
                                activity,
                                onRewarded = {
                                    AdFreePassManager.grant(context, passHours)
                                    AnalyticsManager.logAdFreePassGranted(passHours)
                                    Toast.makeText(
                                        context,
                                        context.resources.getQuantityString(
                                            R.plurals.adfree_pass_granted, passHours.toInt(), passHours.toInt()
                                        ),
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onDismissed = {}
                            )
                        },
                        enabled = rewardedReady,
                        // Min height only: the label wraps in Burmese/Thai and at large font scales.
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = if (rewardedReady) 0.35f else 0.12f))
                    ) {
                        Text(
                            text = if (rewardedReady) {
                                context.resources.getQuantityString(R.plurals.adfree_pass_button, passHours.toInt(), passHours.toInt())
                            } else {
                                stringResource(R.string.adfree_pass_loading)
                            },
                            color = if (rewardedReady) Color.White else Color.Gray,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.maybe_later), color = Color.Gray, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun PerkRow(emoji: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = emoji, fontSize = 18.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            color = Color.LightGray,
            fontSize = 14.sp
        )
    }
}
