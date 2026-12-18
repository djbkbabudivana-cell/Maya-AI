package com.babudivana.maya.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.babudivana.maya.licensing.LicenseConstants
import com.babudivana.maya.licensing.LicensePlan
import com.babudivana.maya.licensing.LicenseRulesEngine
import com.babudivana.maya.licensing.LicenseStatus
import com.babudivana.maya.licensing.LicenseTier
import com.babudivana.maya.licensing.LicenseViewModel
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.PermanentDeveloperIdentityBlock
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.navigation.MayaRoutes
import com.babudivana.maya.ui.theme.LocalMayaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatEpoch(ms: Long?): String {
    if (ms == null || ms <= 0L) return "Lifetime (No Expiry)"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(ms))
}

@Composable
fun MayaPremiumHubScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()
    val ent = state.entitlements

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "MAYA AI Premium",
            subtitle = "Licensing, Activation & Account Control",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(
                    borderColor = when {
                        ent.hasOwnerAccess -> ext.glowSecondary.copy(alpha = 0.7f)
                        ent.hasPremiumAccess -> ext.success.copy(alpha = 0.55f)
                        else -> ext.glowPrimary.copy(alpha = 0.4f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ent.effectiveTier.label,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (ent.hasOwnerAccess) ext.glowSecondary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                label = ent.effectiveStatus.label.uppercase(),
                                dotColor = when (ent.effectiveStatus) {
                                    LicenseStatus.ACTIVE -> ext.success
                                    LicenseStatus.SUSPENDED, LicenseStatus.REVOKED, LicenseStatus.EXPIRED -> ext.errorSoft
                                    LicenseStatus.VERIFICATION_REQUIRED -> ext.warning
                                    LicenseStatus.FREE -> ext.glowPrimary
                                }
                            )
                        }
                        Icon(
                            imageVector = if (ent.hasOwnerAccess) Icons.Default.AdminPanelSettings else Icons.Default.WorkspacePremium,
                            contentDescription = "License tier",
                            tint = if (ent.hasPremiumAccess) ext.glowSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = ent.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ent.isOfflineGrace) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Offline Grace Policy active. Reconnect to verify updates.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.warning
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onNavigate(MayaRoutes.LICENSE_ACTIVATION) },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.weight(1f).testTag("hub_activate_btn")
                        ) {
                            Text("Activate Key", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { licenseViewModel.verifyNow() },
                            modifier = Modifier.weight(1f).testTag("hub_verify_btn")
                        ) {
                            Text("Verify Now")
                        }
                    }
                }
            }

            if (ent.hasOwnerAccess) {
                item {
                    HubMenuRow(
                        title = "License Management",
                        subtitle = "Owner Dashboard • Users, Codes, Plans & Payments",
                        icon = Icons.Default.AdminPanelSettings,
                        accent = ext.glowSecondary
                    ) { onNavigate(MayaRoutes.OWNER_DASHBOARD) }
                }
                item {
                    HubMenuRow(
                        title = "Owner License",
                        subtitle = "Permanent Owner setup & credential security (${LicenseConstants.OWNER_DISPLAY_NAME})",
                        icon = Icons.Default.Verified,
                        accent = ext.glowPrimary
                    ) { onNavigate(MayaRoutes.OWNER_SETUP) }
                }
            }

            item {
                HubMenuRow(
                    title = "My License",
                    subtitle = "Active plan, expiry, devices & activation history",
                    icon = Icons.Default.Badge,
                    accent = ext.accentCyan
                ) { onNavigate(MayaRoutes.MY_LICENSE) }
            }
            item {
                HubMenuRow(
                    title = "License Activation",
                    subtitle = "Redeem activation key and register this device",
                    icon = Icons.Default.Key,
                    accent = ext.glowPrimary
                ) { onNavigate(MayaRoutes.LICENSE_ACTIVATION) }
            }
            item {
                HubMenuRow(
                    title = "Subscription Plans",
                    subtitle = "Monthly, Quarterly, Half-Yearly, Yearly & Lifetime",
                    icon = Icons.Default.WorkspacePremium,
                    accent = ext.success
                ) { onNavigate(MayaRoutes.SUBSCRIPTION_PLANS) }
            }
            item {
                HubMenuRow(
                    title = "Account Security",
                    subtitle = "Passcode, privacy policy, account recovery & logout",
                    icon = Icons.Default.Security,
                    accent = ext.warning
                ) { onNavigate(MayaRoutes.ACCOUNT_SECURITY) }
            }
            item {
                HubMenuRow(
                    title = "Help & Support",
                    subtitle = "Verified WhatsApp Support: ${LicenseConstants.SUPPORT_PHONE_DISPLAY}",
                    icon = Icons.Default.SupportAgent,
                    accent = ext.glowSecondary
                ) { onNavigate(MayaRoutes.LICENSE_SUPPORT) }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    PermanentDeveloperIdentityBlock(showPrefix = true)
                }
            }
        }
    }
}

@Composable
private fun HubMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    MayaGlassCard(onClick = onClick, borderColor = accent.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun LicenseActivationScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()

    var username by remember(state.myLicense?.licenseUsername) {
        mutableStateOf(state.myLicense?.licenseUsername.orEmpty())
    }
    var password by remember { mutableStateOf("") }
    var activationCode by remember { mutableStateOf("") }
    var email by remember(state.myLicense?.email) {
        mutableStateOf(state.myLicense?.email.orEmpty())
    }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "License Activation",
            subtitle = "Secure Server-Verified Redemption",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.glowPrimary.copy(alpha = 0.4f)) {
                    StatusPill(
                        label = "STATUS: ${state.entitlements.effectiveStatus.label.uppercase()}",
                        dotColor = if (state.entitlements.hasPremiumAccess) ext.success else ext.warning
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Device Registration: ${licenseViewModel.repository.getCurrentDeviceLabel()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Device Hash: ${licenseViewModel.repository.getCurrentDeviceIdHash().take(16)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                MayaGlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("License Username") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("activation_username_input")
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Security Passcode (10+ chars, Aa1!)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("activation_password_input")
                        )
                        OutlinedTextField(
                            value = activationCode,
                            onValueChange = { activationCode = it.uppercase() },
                            label = { Text("License Key / Activation Code") },
                            placeholder = { Text("MAYA-XXXX-XXXX-XXXX") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("activation_code_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("activation_email_input")
                        )

                        val shownErr = localError ?: state.errorMessage
                        if (!shownErr.isNullOrBlank()) {
                            Text(shownErr, style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                        }
                        if (!state.statusMessage.isNullOrBlank()) {
                            Text(state.statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.success)
                        }

                        Button(
                            onClick = {
                                val uErr = LicenseRulesEngine.validateUsername(username)
                                val pErr = LicenseRulesEngine.validatePasswordStrength(password)
                                if (uErr != null) {
                                    localError = uErr
                                } else if (pErr != null) {
                                    localError = pErr
                                } else if (activationCode.trim().length < 8) {
                                    localError = "Please enter a valid activation code."
                                } else {
                                    localError = null
                                    licenseViewModel.activateLicense(username, password, activationCode, email)
                                    password = ""
                                }
                            },
                            enabled = !state.isLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.fillMaxWidth().testTag("activate_license_btn")
                        ) {
                            Text(if (state.isLoading) "Verifying..." else "Activate License", color = Color.White)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { licenseViewModel.verifyNow() },
                                modifier = Modifier.weight(1f).testTag("verify_license_btn")
                            ) { Text("Verify License") }
                            OutlinedButton(
                                onClick = { onNavigate(MayaRoutes.ACCOUNT_SECURITY) },
                                modifier = Modifier.weight(1f).testTag("recover_account_btn")
                            ) { Text("Recover Account") }
                        }

                        OutlinedButton(
                            onClick = { onNavigate(MayaRoutes.LICENSE_SUPPORT) },
                            modifier = Modifier.fillMaxWidth().testTag("activation_contact_support_btn")
                        ) {
                            Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Contact Support")
                        }
                    }
                }
            }

            item {
                MayaGlassCard(borderColor = ext.warning.copy(alpha = 0.4f)) {
                    Text("Security Guarantee", style = MaterialTheme.typography.titleSmall, color = ext.warning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Passcodes are stretched using salted PBKDF2-HMAC-SHA256 before leaving the device and are never stored or logged in plaintext. Activation codes are validated atomically on the server by SHA-256 hash. Offline activations are strictly blocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MyLicenseDashboardScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()
    val lic = state.myLicense
    val ent = state.entitlements

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "My License", subtitle = "Plan, Entitlements & Devices", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = if (ent.hasPremiumAccess) ext.success.copy(alpha = 0.5f) else ext.glowPrimary.copy(alpha = 0.4f)) {
                    Text("Current License Summary", style = MaterialTheme.typography.titleMedium, color = ext.glowSecondary)
                    Spacer(Modifier.height(8.dp))
                    LicenseDetailRow("Current Plan", lic?.planName?.ifBlank { "Free Tier" } ?: "Free Tier")
                    LicenseDetailRow("Tier", ent.effectiveTier.label)
                    LicenseDetailRow("License Username", lic?.licenseUsername?.ifBlank { "Not set" } ?: "Not set")
                    LicenseDetailRow("Activation Status", ent.effectiveStatus.label)
                    LicenseDetailRow("Expiry Date", formatEpoch(lic?.expiresAt?.toDate()?.time))
                    LicenseDetailRow(
                        "Remaining Period",
                        when {
                            ent.effectiveTier == LicenseTier.OWNER || ent.effectiveTier == LicenseTier.LIFETIME -> "Permanent"
                            ent.remainingDays != null -> "${ent.remainingDays} days"
                            else -> "Free Tier"
                        }
                    )
                    LicenseDetailRow("Registered Devices", "${state.myDevices.size} / ${ent.maxDevices}")
                    LicenseDetailRow("Payment Status", lic?.paymentStatus ?: "NONE")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onNavigate(MayaRoutes.SUBSCRIPTION_PLANS) },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text("Upgrade Plan", color = Color.White) }
                        OutlinedButton(
                            onClick = { onNavigate(MayaRoutes.LICENSE_ACTIVATION) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Renew License") }
                    }
                }
            }

            item {
                MayaGlassCard {
                    Text("Available Features", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    FeatureAccessRow("Core Chat, Offline Brain & Voice Studio", true)
                    FeatureAccessRow("Always-On \"Hey Maya\" Voice Assistant", ent.canUseAlwaysOnVoice)
                    FeatureAccessRow("Online Priority AI Brain Models", ent.canUseOnlinePriorityBrain)
                    FeatureAccessRow("Advanced Backup & Vault Export", ent.canUseAdvancedBackup)
                    FeatureAccessRow("Owner License Management Dashboard", ent.canManageLicenses)
                }
            }

            item {
                MayaGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Registered Devices", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { licenseViewModel.registerThisDevice() }) {
                            Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Register This")
                        }
                    }
                    if (state.myDevices.isEmpty()) {
                        Text("No devices registered yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.myDevices.forEach { dev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.deviceModel, style = MaterialTheme.typography.bodyMedium)
                                    Text("${dev.androidVersion} • v${dev.appVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { licenseViewModel.removeDevice(dev) }) {
                                    Text("Remove", color = ext.errorSoft)
                                }
                            }
                        }
                    }
                }
            }

            item {
                MayaGlassCard(onClick = { onNavigate(MayaRoutes.LICENSE_SUPPORT) }) {
                    Text("Support Contact", style = MaterialTheme.typography.titleSmall, color = ext.glowSecondary)
                    Text(
                        "WhatsApp: ${LicenseConstants.SUPPORT_PHONE_DISPLAY} • Official Owner: ${LicenseConstants.OWNER_DISPLAY_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.myHistory.isNotEmpty()) {
                item { Text("Recent Activation History", style = MaterialTheme.typography.titleMedium) }
                items(state.myHistory.take(10), key = { it.id }) { ev ->
                    MayaGlassCard {
                        Text(ev.action, style = MaterialTheme.typography.titleSmall, color = ext.accentCyan)
                        Text(ev.detail, style = MaterialTheme.typography.bodySmall)
                        Text(formatEpoch(ev.createdAt?.toDate()?.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SubscriptionPlansScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()
    val lifetimeAllowed = state.publicConfig.lifetimeCustomerEnabled

    val plansToShow = remember(state.plans, lifetimeAllowed) {
        val base = if (state.plans.isNotEmpty()) state.plans else LicenseRulesEngine.DEFAULT_PLANS.map {
            LicensePlan(
                id = it.id,
                name = it.name,
                description = it.description,
                tier = it.tier,
                durationDays = it.durationDays,
                priceInr = it.priceInr,
                maxDevices = it.maxDevices,
                isActive = true,
                isLifetime = it.isLifetime
            )
        }
        base.filter { it.isActive && (!it.isLifetime || lifetimeAllowed) }
    }

    var selectedPlan by remember { mutableStateOf<LicensePlan?>(null) }
    var refNote by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = "Subscription Plans", subtitle = "Verified Payment Only • No Auto-Activation", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.statusMessage.isNullOrBlank()) {
                item {
                    MayaGlassCard(borderColor = ext.success.copy(alpha = 0.5f)) {
                        Text(state.statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.success)
                    }
                }
            }
            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    MayaGlassCard(borderColor = ext.errorSoft.copy(alpha = 0.5f)) {
                        Text(state.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                    }
                }
            }

            items(plansToShow, key = { it.id }) { plan ->
                MayaGlassCard(borderColor = if (plan.isLifetime) ext.glowSecondary.copy(alpha = 0.6f) else ext.glowPrimary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (plan.isLifetime) "Lifetime • Up to ${plan.maxDevices} devices"
                                else "${plan.durationDays} days • Up to ${plan.maxDevices} devices",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accentCyan
                            )
                        }
                        Text(
                            text = "₹${plan.priceInr}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.glowSecondary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { selectedPlan = plan; refNote = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text("Request Plan", color = Color.White) }
                        OutlinedButton(
                            onClick = { onNavigate(MayaRoutes.LICENSE_SUPPORT) },
                            modifier = Modifier.weight(1f)
                        ) { Text("WhatsApp Info") }
                    }
                }
            }

            item {
                MayaGlassCard(borderColor = ext.warning.copy(alpha = 0.4f)) {
                    Text("Important Payment Verification Notice", style = MaterialTheme.typography.titleSmall, color = ext.warning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Paid plans are NEVER activated automatically by tapping a button or sending a WhatsApp message. An activation key is issued only after payment verification by the License Owner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    selectedPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { selectedPlan = null },
            title = { Text("Request ${plan.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Submit a verification request (status: PENDING_VERIFICATION). Do not enter passwords or card CVVs.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = refNote,
                        onValueChange = { refNote = it },
                        label = { Text("Inquiry / Payment Reference") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        licenseViewModel.submitPaymentInquiry(plan, refNote)
                        selectedPlan = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                ) { Text("Submit Request", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { selectedPlan = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LicenseDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun FeatureAccessRow(label: String, enabled: Boolean) {
    val ext = LocalMayaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (enabled) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = null,
            tint = if (enabled) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(4.dp))
}
