package com.babudivana.maya.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.licensing.LicenseConstants
import com.babudivana.maya.licensing.LicenseRulesEngine
import com.babudivana.maya.licensing.LicenseViewModel
import com.babudivana.maya.licensing.SupportInquiryType
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.theme.LocalMayaColors

@Composable
fun LicenseHelpSupportScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Help & Support",
            subtitle = "Verified WhatsApp Support • ${LicenseConstants.SUPPORT_PHONE_DISPLAY}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.success.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ext.success, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Official WhatsApp License Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Owner: ${LicenseConstants.OWNER_DISPLAY_NAME}", style = MaterialTheme.typography.bodySmall)
                            Text("Verified Number: ${LicenseConstants.SUPPORT_PHONE_DISPLAY}", style = MaterialTheme.typography.bodySmall, color = ext.success)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "WhatsApp opens only when you tap a support option below. Sending a message does NOT purchase or activate a license automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(SupportInquiryType.entries) { inquiry ->
                MayaGlassCard(
                    onClick = {
                        val url = LicenseRulesEngine.buildWhatsAppSupportUrl(
                            inquiry = inquiry,
                            planName = state.myLicense?.planName,
                            username = state.myLicense?.licenseUsername
                        )
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(inquiry.label, style = MaterialTheme.typography.titleSmall)
                            Text("Opens official WhatsApp chat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = inquiry.label, tint = ext.success)
                    }
                }
            }
        }
    }
}

@Composable
fun AccountSecurityScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()

    var newPasscode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }
    var localErr by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "Account Security", subtitle = "Credentials, Privacy Policy & Recovery", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = ext.glowPrimary)
                        Text("Change Account Security Passcode", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPasscode,
                        onValueChange = { newPasscode = it },
                        label = { Text("New Passcode (10+ chars, Aa1!)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("security_new_passcode")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmPasscode,
                        onValueChange = { confirmPasscode = it },
                        label = { Text("Confirm Passcode") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val shownErr = localErr ?: state.errorMessage
                    if (!shownErr.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(shownErr, style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                    }
                    if (!state.statusMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(state.statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.success)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val err = LicenseRulesEngine.validatePasswordStrength(newPasscode)
                            when {
                                err != null -> localErr = err
                                newPasscode != confirmPasscode -> localErr = "Passcodes do not match."
                                else -> {
                                    localErr = null
                                    licenseViewModel.changePasscode(newPasscode)
                                    newPasscode = ""
                                    confirmPasscode = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Update Security Passcode", color = Color.White) }
                }
            }

            item {
                MayaGlassCard {
                    Text("Account Recovery & Sessions", style = MaterialTheme.typography.titleMedium, color = ext.accentCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Primary sign-in uses verified Google Identity authentication via Credential Manager. To recover access, sign in with your linked Google account or contact verified License Support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            licenseViewModel.repository.clearCache()
                            onSignOut()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("security_logout_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Secure Logout & Clear Local License Cache")
                    }
                }
            }

            item {
                MayaGlassCard(borderColor = ext.glowSecondary.copy(alpha = 0.4f)) {
                    Text("License Privacy & Security Policy", style = MaterialTheme.typography.titleMedium, color = ext.glowSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text("• Account Data Collected: Verified Google UID, display name, email, chosen license username, and non-sensitive plan status.", style = MaterialTheme.typography.bodySmall)
                    Text("• Credential Protection: Passcodes are never stored in plaintext or embedded in the APK. Only salted PBKDF2-HMAC-SHA256 hashes are stored server-side. (A dedicated external REST server can optionally be paired for Argon2id + HTTP rate limiting.)", style = MaterialTheme.typography.bodySmall)
                    Text("• Device Registration: Uses a one-way SHA-256 hash of device metadata alongside model and Android version.", style = MaterialTheme.typography.bodySmall)
                    Text("• Server Verification: Activation codes are stored as SHA-256 hashes and redeemed atomically via server-side Firestore security rules.", style = MaterialTheme.typography.bodySmall)
                    Text("• Subscription Records & Payments: Paid plans remain pending until verified by the Owner; no card numbers or CVVs are collected.", style = MaterialTheme.typography.bodySmall)
                    Text("• Account Deletion: Users may permanently delete their account and local data from Profile Dashboard → Account Security.", style = MaterialTheme.typography.bodySmall)
                    Text("• Data Sharing: Customer credentials and personal records are never sold or shared with third parties.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
