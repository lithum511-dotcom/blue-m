package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueElectric
import com.example.ui.theme.BiueSky
import com.example.ui.theme.BiueSurfaceBright
import com.example.ui.theme.BiueSurfaceElevated
import com.example.ui.theme.BiueWarning

@Composable
fun BiueAvatar(
    name: String,
    avatarPreset: String,
    size: Dp = 48.dp,
    showHiddenMask: Boolean = false
) {
    val isUri = avatarPreset.startsWith("content://") || avatarPreset.startsWith("http")
    val gradient = when (avatarPreset) {
        "cyan" -> listOf(BiueCyan, BiueCobalt)
        "aurora" -> listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))
        "midnight" -> listOf(Color(0xFF1E3A8A), Color(0xFF0F172A))
        else -> listOf(BiueElectric, Color(0xFF1D4ED8))
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradient))
            .border(1.5.dp, BiueCyan.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isUri && !showHiddenMask) {
            AsyncImage(
                model = avatarPreset,
                contentDescription = "$name avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else if (showHiddenMask) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = "Private avatar",
                tint = Color.White,
                modifier = Modifier.size(size * 0.44f)
            )
        } else {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "B"
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

@Composable
fun UidBadgePill(
    biueUid: String,
    onCopied: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = BiueSurfaceBright,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable {
                clipboard.setText(AnnotatedString(biueUid))
                onCopied()
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = biueUid.ifBlank { "BLUE-..." },
                style = MaterialTheme.typography.labelMedium,
                color = BiueCyan
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy UID",
                tint = BiueSky,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun TokenGateBanner(
    tokenBalance: Long,
    onOpenWallet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BiueSurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BiueWarning.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Token,
                    contentDescription = "Token Gate",
                    tint = BiueWarning,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Token Gate Active ($tokenBalance tokens)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Claim 500,000 free tokens in Wallet to send messages & calls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onOpenWallet,
                modifier = Modifier.testTag("open_wallet_gate_button")
            ) {
                Text("Get 500K")
            }
        }
    }
}

@Composable
fun PinUnlockDialog(
    title: String,
    expectedPin: String,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = BiueCyan) },
        title = { Text("Unlock $title") },
        text = {
            Column {
                Text(
                    "Enter the 4-digit Lock Chat PIN to view messages.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) {
                            pinInput = value
                            errorMsg = null
                        }
                    },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_unlock_input")
                )
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pinInput == expectedPin) {
                        onUnlocked()
                    } else {
                        errorMsg = "Incorrect PIN. Try again."
                    }
                },
                modifier = Modifier.testTag("confirm_pin_unlock_button")
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
