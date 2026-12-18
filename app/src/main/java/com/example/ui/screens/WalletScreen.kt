package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.TokenCosts
import com.example.model.TokenLinkProgress
import com.example.model.TokenTransaction
import com.example.model.UserProfile
import com.example.ui.components.Tiltable3DCard
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueMidnight
import com.example.ui.theme.BiueSuccess
import com.example.ui.theme.BiueSurface
import com.example.ui.theme.BiueSurfaceBright
import com.example.ui.theme.BiueSurfaceElevated
import com.example.viewmodel.UiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun WalletScreen(
    profileState: UiState<UserProfile?>,
    linkProgressState: UiState<TokenLinkProgress>,
    transactionsState: UiState<List<TokenTransaction>>,
    devTestVerify: Boolean,
    highQuality3D: Boolean,
    onToggleDevTestVerify: (Boolean) -> Unit,
    onMarkLinkDone: (Int) -> Unit,
    onClaim500kTokens: () -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val progress = (linkProgressState as? UiState.Success)?.data ?: TokenLinkProgress()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val formatter = NumberFormat.getNumberInstance(Locale.US)

    val links = listOf(
        Triple(1, TokenCosts.LINK_1, progress.link1Done),
        Triple(2, TokenCosts.LINK_2, progress.link2Done),
        Triple(3, TokenCosts.LINK_3, progress.link3Done)
    )
    val completedCount = links.count { it.third }
    val canClaim = devTestVerify || progress.allLinksComplete

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Token Wallet", style = MaterialTheme.typography.headlineMedium)
        }

        item {
            Tiltable3DCard(
                highQuality3D = highQuality3D,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(BiueCobalt, Color(0xFF0284C7), BiueMidnight))
                    )
                    .border(1.dp, BiueCyan.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Token, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("BIUE TOKEN BALANCE", style = MaterialTheme.typography.labelMedium, color = BiueCyan)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = formatter.format(profile?.tokenBalance ?: 0L),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.testTag("wallet_token_balance")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Costs: 10/message • 25/voice note • 100/call",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = BiueSurface, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unlock 500,000 Tokens", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "Visit & verify all 3 rewarded links ($completedCount/3 complete) • 24h cycle",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    links.forEach { (index, url, done) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BiueSurfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Reward Link #$index", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(url, style = MaterialTheme.typography.labelSmall, color = BiueCyan)
                                }
                                if (done) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = BiueSuccess)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Done", style = MaterialTheme.typography.labelLarge, color = BiueSuccess)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            } catch (_: Exception) {
                                            }
                                            onMarkLinkDone(index)
                                        },
                                        modifier = Modifier.testTag("open_reward_link_$index")
                                    ) {
                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open")
                                    }
                                }
                            }
                        }
                    }

                    // Dev/Test Verify Toggle
                    Surface(shape = RoundedCornerShape(14.dp), color = BiueSurfaceBright, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dev/Test Verify Mode", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text(
                                    "Enable instant local testing claim without cooldown",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = devTestVerify,
                                onCheckedChange = onToggleDevTestVerify,
                                modifier = Modifier.testTag("dev_test_verify_switch")
                            )
                        }
                    }

                    Button(
                        onClick = onClaim500kTokens,
                        enabled = canClaim,
                        colors = ButtonDefaults.buttonColors(containerColor = BiueCobalt),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("claim_500k_tokens_button")
                    ) {
                        Text(
                            text = if (canClaim) "Claim 500,000 Tokens" else "Complete All 3 Links ($completedCount/3)",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "Protected by atomic Firestore transactions & 24h cooldown enforcement.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text("Transaction History", style = MaterialTheme.typography.titleLarge)
        }

        if (transactions.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = BiueSurface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No token transactions yet. Claim your 500,000 tokens above!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                Surface(shape = RoundedCornerShape(14.dp), color = BiueSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.txType, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(tx.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (tx.amount >= 0) "+${formatter.format(tx.amount)}" else formatter.format(tx.amount),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (tx.amount >= 0) BiueSuccess else BiueCyan
                        )
                    }
                }
            }
        }
    }
}
