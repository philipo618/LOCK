package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AuthVerificationResult
import com.example.data.model.GestureSensitivity
import com.example.data.model.LockScreenConfig
import com.example.data.model.UnlockMethod
import com.example.data.security.AuthCredentialVault
import com.example.ui.components.AuthGateOverlay
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted

@Composable
fun UnlockSecurityScreen(
    config: LockScreenConfig,
    isDeviceKeyguardSecure: Boolean,
    credentialVault: AuthCredentialVault,
    onUpdateConfig: ((LockScreenConfig) -> LockScreenConfig) -> Unit,
    onSaveCredential: (UnlockMethod, CharArray) -> Boolean,
    onClearAllCredentials: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(config.accentPreset.colorHex)
    var enrollingMethod by remember { mutableStateOf<UnlockMethod?>(null) }
    var firstEntry by remember { mutableStateOf<CharArray?>(null) }

    // Full-screen enrollment modal (Confirm Twice)
    val enrollTarget = enrollingMethod
    if (enrollTarget != null) {
        Dialog(
            onDismissRequest = {
                firstEntry?.fill('\u0000')
                firstEntry = null
                enrollingMethod = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            AuthGateOverlay(
                method = enrollTarget,
                pinLength = config.pinLength,
                accentColor = accent,
                hapticsEnabled = config.hapticFeedbackEnabled,
                isEnrollmentMode = true,
                enrollmentStepLabel = if (firstEntry == null) {
                    "Set ${enrollTarget.label}"
                } else {
                    "Confirm ${enrollTarget.label}"
                },
                onVerify = { AuthVerificationResult.Success },
                onSuccess = {},
                onEnrollComplete = { entered ->
                    val existingFirst = firstEntry
                    if (existingFirst == null) {
                        firstEntry = entered.copyOf()
                        entered.fill('\u0000')
                    } else {
                        if (existingFirst.contentEquals(entered)) {
                            onSaveCredential(enrollTarget, entered)
                            existingFirst.fill('\u0000')
                            firstEntry = null
                            enrollingMethod = null
                        } else {
                            onMessage("Entries did not match. Please try again.")
                            existingFirst.fill('\u0000')
                            entered.fill('\u0000')
                            firstEntry = null
                        }
                    }
                },
                onBack = {
                    firstEntry?.fill('\u0000')
                    firstEntry = null
                    enrollingMethod = null
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Unlock Style",
            style = MaterialTheme.typography.headlineLarge,
            color = PureWhite,
        )
        Text(
            text = "Choose how PD Lock Screen transitions after your short upward swipe.",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateTextMuted,
        )

        // Honest Android / Samsung Keyguard Architecture Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDeviceKeyguardSecure) EmeraldStatus.copy(alpha = 0.12f) else AmberStatus.copy(alpha = 0.12f),
            border = BorderStroke(
                1.dp,
                if (isDeviceKeyguardSecure) EmeraldStatus.copy(alpha = 0.42f) else AmberStatus.copy(alpha = 0.42f)
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = if (isDeviceKeyguardSecure) Icons.Rounded.VerifiedUser else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = if (isDeviceKeyguardSecure) EmeraldStatus else AmberStatus,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isDeviceKeyguardSecure) {
                            "Android System Security Active"
                        } else {
                            "Device Keyguard Not Secure"
                        },
                        color = PureWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "PD Lock Screen never replaces or disables Samsung Keyguard. Local PIN, Password, or Pattern gates here are hashed with PBKDF2 + Android Keystore and serve as an app-level experience layer.",
                        color = SlateTextMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        // Method Selector Cards
        UnlockMethod.entries.forEach { method ->
            val selected = config.unlockMethod == method
            val configured = credentialVault.isConfigured(method)
            val icon = when (method) {
                UnlockMethod.SWIPE_ONLY -> Icons.Rounded.LockOpen
                UnlockMethod.PIN -> Icons.Rounded.Dialpad
                UnlockMethod.PASSWORD -> Icons.Rounded.Password
                UnlockMethod.PATTERN -> Icons.Rounded.Grid3x3
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) NavySurfaceElevated else NavyDeep,
                border = BorderStroke(if (selected) 1.8.dp else 1.dp, if (selected) accent else NavyOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (method == UnlockMethod.SWIPE_ONLY) {
                            onUpdateConfig { it.copy(unlockMethod = method) }
                        } else if (configured) {
                            onUpdateConfig { it.copy(unlockMethod = method) }
                        } else {
                            enrollingMethod = method
                        }
                    }
                    .testTag("unlock_method_${method.name.lowercase()}"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent.copy(alpha = 0.22f) else PureWhite.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = if (selected) accent else PureWhite, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(method.label, color = PureWhite, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (selected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = accent, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(method.description, color = SlateTextMuted, fontSize = 12.sp)
                        }
                    }

                    if (method == UnlockMethod.PIN && selected) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 6).forEach { len ->
                                FilterChip(
                                    selected = config.pinLength == len,
                                    onClick = { onUpdateConfig { it.copy(pinLength = len) } },
                                    label = { Text("$len Digits") },
                                )
                            }
                        }
                    }

                    if (method != UnlockMethod.SWIPE_ONLY) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { enrollingMethod = method },
                                colors = ButtonDefaults.buttonColors(containerColor = if (configured) NavyOutline else accent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("configure_${method.name.lowercase()}_button"),
                            ) {
                                Text(
                                    if (configured) "Change ${method.label}" else "Set Up ${method.label}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gesture & Haptics Tuning Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = NavyDeep,
            border = BorderStroke(1.dp, NavyOutline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Swipe Gesture & Feedback", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Swipe Sensitivity", style = MaterialTheme.typography.labelLarge, color = SlateTextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GestureSensitivity.entries.forEach { sens ->
                        FilterChip(
                            selected = config.gestureSensitivity == sens,
                            onClick = { onUpdateConfig { it.copy(gestureSensitivity = sens) } },
                            label = { Text(sens.label.substringBefore(" "), fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Haptic Feedback", color = PureWhite, fontSize = 14.sp)
                        Text("Subtle vibration on swipe, PIN taps, and pattern dots", color = SlateTextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = config.hapticFeedbackEnabled,
                        onCheckedChange = { enabled -> onUpdateConfig { it.copy(hapticFeedbackEnabled = enabled) } },
                    )
                }
            }
        }

        // Clear Stored Credentials
        OutlinedButton(
            onClick = onClearAllCredentials,
            border = BorderStroke(1.dp, PdCrimson.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("clear_credentials_button"),
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PdCrimson, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Remove All Local App Credentials", color = PdCrimson)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
