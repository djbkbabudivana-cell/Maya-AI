package com.babudivana.maya.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.babudivana.maya.licensing.LicensePlan
import com.babudivana.maya.licensing.LicenseRulesEngine
import com.babudivana.maya.licensing.LicenseStatus
import com.babudivana.maya.licensing.LicenseTier
import com.babudivana.maya.licensing.LicenseViewModel
import com.babudivana.maya.licensing.PaymentVerificationStatus
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.MayaTopBar
import com.babudivana.maya.ui.components.PermanentDeveloperIdentityBlock
import com.babudivana.maya.ui.components.StatusPill
import com.babudivana.maya.ui.theme.LocalMayaColors

@Composable
private fun OwnerAccessDeniedView(title: String, onBack: () -> Unit) {
    val ext = LocalMayaColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(title = title, subtitle = "Server-Protected Area", onBack = onBack)
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MayaGlassCard(borderColor = ext.errorSoft.copy(alpha = 0.5f)) {
                Icon(Icons.Default.Block, contentDescription = null, tint = ext.errorSoft, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(8.dp))
                Text("Unauthorized Access Blocked", style = MaterialTheme.typography.titleMedium, color = ext.errorSoft)
                Spacer(Modifier.height(4.dp))
                Text(
                    "This section is strictly restricted to the verified License Owner (${LicenseConstants.OWNER_DISPLAY_NAME}) via server-side Firestore security rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OwnerLicenseSetupScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit
) {
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()
    if (!state.entitlements.hasOwnerAccess) {
        OwnerAccessDeniedView("Owner License", onBack)
        return
    }

    var ownerUsername by remember(state.ownerPrivate?.ownerUsername) {
        mutableStateOf(state.ownerPrivate?.ownerUsername ?: LicenseConstants.DEFAULT_OWNER_USERNAME)
    }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "Owner License",
            subtitle = "Lifetime Professional Owner • ${LicenseConstants.OWNER_DISPLAY_NAME}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlassCard(borderColor = ext.glowSecondary.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = ext.glowSecondary)
                        Text("Lifetime Professional Owner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Official Owner: ${LicenseConstants.OWNER_DISPLAY_NAME}", style = MaterialTheme.typography.bodySmall)
                    Text("Verified Owner Email: ${LicenseConstants.VERIFIED_OWNER_EMAIL}", style = MaterialTheme.typography.bodySmall)
                    Text("WhatsApp Support: ${LicenseConstants.SUPPORT_PHONE_DISPLAY}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    StatusPill(
                        label = if (state.ownerPrivate?.setupCompleted == true) "CREDENTIAL SETUP COMPLETE" else "SETUP PENDING",
                        dotColor = if (state.ownerPrivate?.setupCompleted == true) ext.success else ext.warning
                    )
                }
            }

            item {
                MayaGlassCard {
                    Text("Secure Owner Credential Setup", style = MaterialTheme.typography.titleMedium, color = ext.glowPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Set or rotate a strong Owner security passcode. Only a salted PBKDF2-HMAC-SHA256 hash is saved inside owner-only server storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ownerUsername,
                        onValueChange = { ownerUsername = it },
                        label = { Text("Owner Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("owner_username_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Strong Password (10+ chars, Aa1!)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("owner_password_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val err = localError ?: state.errorMessage
                    if (!err.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = ext.errorSoft)
                    }
                    if (!state.statusMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(state.statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ext.success)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val uErr = LicenseRulesEngine.validateUsername(ownerUsername)
                            val pErr = LicenseRulesEngine.validatePasswordStrength(newPassword)
                            when {
                                uErr != null -> localError = uErr
                                pErr != null -> localError = pErr
                                newPassword != confirmPassword -> localError = "Passwords do not match."
                                else -> {
                                    localError = null
                                    licenseViewModel.completeOwnerSetup(ownerUsername, newPassword)
                                    newPassword = ""
                                    confirmPassword = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary),
                        modifier = Modifier.fillMaxWidth().testTag("owner_save_setup_btn")
                    ) { Text("Save Owner Security Setup", color = Color.White) }
                }
            }

            item {
                PermanentDeveloperIdentityBlock(showPrefix = true)
            }
        }
    }
}

@Composable
fun LicenseManagementDashboardScreen(
    licenseViewModel: LicenseViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalMayaColors.current
    val state by licenseViewModel.uiState.collectAsStateWithLifecycle()

    if (!state.entitlements.hasOwnerAccess) {
        OwnerAccessDeniedView("License Management", onBack)
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Plans", "Codes", "Customers", "Devices", "Payments", "Audit")

    var showCustomPlanDialog by remember { mutableStateOf(false) }
    var codeTargetPlan by remember { mutableStateOf<LicensePlan?>(null) }
    var assignEmail by remember { mutableStateOf("") }

    val activeCount = state.allLicenses.count { it.status == LicenseStatus.ACTIVE.code }
    val expiredCount = state.allLicenses.count { it.status == LicenseStatus.EXPIRED.code }
    val suspendedCount = state.allLicenses.count { it.status == LicenseStatus.SUSPENDED.code }

    Column(modifier = Modifier.fillMaxSize()) {
        MayaTopBar(
            title = "License Management",
            subtitle = "Owner Dashboard • ${LicenseConstants.OWNER_DISPLAY_NAME}",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.size(8.dp))
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) }
                )
            }
            Spacer(Modifier.size(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            // One-time generated activation code banner
            state.lastGeneratedCode?.let { rawCode ->
                item {
                    MayaGlassCard(borderColor = ext.glowSecondary) {
                        Text("New Activation Code (Copy Now)", style = MaterialTheme.typography.titleSmall, color = ext.glowSecondary)
                        Text(rawCode, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Maya Activation Code", rawCode))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("  Copy", color = Color.White)
                            }
                            OutlinedButton(onClick = { licenseViewModel.clearGeneratedCode() }) { Text("Dismiss") }
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> { // Overview
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("Users", "${state.allLicenses.size}", ext.glowPrimary, Modifier.weight(1f))
                            StatCard("Active", "$activeCount", ext.success, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("Expired", "$expiredCount", ext.warning, Modifier.weight(1f))
                            StatCard("Suspended", "$suspendedCount", ext.errorSoft, Modifier.weight(1f))
                        }
                    }
                    item {
                        MayaGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Lifetime Customer License", style = MaterialTheme.typography.titleSmall)
                                    Text("Toggle visibility & availability in Subscription Plans.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = state.publicConfig.lifetimeCustomerEnabled,
                                    onCheckedChange = { licenseViewModel.toggleLifetimeCustomer(it) }
                                )
                            }
                        }
                    }
                    item {
                        MayaGlassCard(borderColor = ext.accentCyan.copy(alpha = 0.45f)) {
                            Text("System Security Status", style = MaterialTheme.typography.titleSmall, color = ext.accentCyan)
                            Spacer(Modifier.height(4.dp))
                            Text("• Server-side Owner verification: Active (Firestore Rules)", style = MaterialTheme.typography.bodySmall)
                            Text("• Passcode stretching: PBKDF2-HMAC-SHA256 (120,000 rounds)", style = MaterialTheme.typography.bodySmall)
                            Text("• Activation keys: SHA-256 hashed document IDs", style = MaterialTheme.typography.bodySmall)
                            Text("• Owner License protection: Cannot be downgraded or expired", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                1 -> { // Plans
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { licenseViewModel.seedPlans() },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
                                modifier = Modifier.weight(1f)
                            ) { Text("Seed Defaults", color = Color.White) }
                            OutlinedButton(
                                onClick = { showCustomPlanDialog = true },
                                modifier = Modifier.weight(1f)
                            ) { Text("New Custom Plan") }
                        }
                    }
                    items(state.plans, key = { it.id }) { plan ->
                        MayaGlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.name, style = MaterialTheme.typography.titleSmall)
                                    Text("₹${plan.priceInr} • ${if (plan.isLifetime) "Lifetime" else "${plan.durationDays}d"} • ${plan.maxDevices} devices", style = MaterialTheme.typography.bodySmall, color = ext.accentCyan)
                                }
                                Button(
                                    onClick = { codeTargetPlan = plan; assignEmail = "" },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowSecondary)
                                ) { Text("Issue Code", color = Color.White) }
                            }
                        }
                    }
                }
                2 -> { // Codes
                    items(state.allCodes, key = { it.codeHash }) { code ->
                        MayaGlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(code.codePreview, style = MaterialTheme.typography.titleSmall)
                                    Text("${code.planName} • ${code.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (code.assignedEmail.isNotBlank()) {
                                        Text("Assigned: ${code.assignedEmail}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (code.status == "UNUSED") {
                                    TextButton(onClick = { licenseViewModel.revokeCode(code) }) {
                                        Text("Revoke", color = ext.errorSoft)
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> { // Customers
                    items(state.allLicenses, key = { it.userId }) { lic ->
                        MayaGlassCard {
                            Text("${lic.licenseUsername} (${lic.tier})", style = MaterialTheme.typography.titleSmall)
                            Text("${lic.email} • ${lic.planName} • ${lic.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (lic.tier != LicenseTier.OWNER.code) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { licenseViewModel.extendCustomer(lic.userId, 30) }) { Text("+30d") }
                                    if (lic.status == LicenseStatus.SUSPENDED.code) {
                                        OutlinedButton(onClick = { licenseViewModel.setCustomerStatus(lic.userId, LicenseStatus.ACTIVE) }) { Text("Reactivate") }
                                    } else {
                                        OutlinedButton(onClick = { licenseViewModel.setCustomerStatus(lic.userId, LicenseStatus.SUSPENDED) }) { Text("Suspend") }
                                    }
                                    TextButton(onClick = { licenseViewModel.setCustomerStatus(lic.userId, LicenseStatus.REVOKED) }) {
                                        Text("Revoke", color = ext.errorSoft)
                                    }
                                }
                            } else {
                                Text("Protected Owner License", style = MaterialTheme.typography.labelSmall, color = ext.glowSecondary)
                            }
                        }
                    }
                }
                4 -> { // Devices
                    items(state.allDevices, key = { it.id }) { dev ->
                        MayaGlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.deviceModel, style = MaterialTheme.typography.titleSmall)
                                    Text("${dev.androidVersion} • User: ${dev.userId.take(8)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { licenseViewModel.removeDevice(dev) }) {
                                    Text("Remove", color = ext.errorSoft)
                                }
                            }
                        }
                    }
                }
                5 -> { // Payments
                    items(state.allPayments, key = { it.id }) { pay ->
                        MayaGlassCard {
                            Text("${pay.planName} — ₹${pay.amountInr} (${pay.status})", style = MaterialTheme.typography.titleSmall)
                            Text("${pay.email} • Ref: ${pay.referenceNote}", style = MaterialTheme.typography.bodySmall)
                            if (pay.status == PaymentVerificationStatus.PENDING_VERIFICATION.code) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { licenseViewModel.reviewPayment(pay, PaymentVerificationStatus.VERIFIED) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.success)
                                    ) { Text("Verify", color = Color.Black) }
                                    OutlinedButton(onClick = { licenseViewModel.reviewPayment(pay, PaymentVerificationStatus.REJECTED) }) {
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }
                6 -> { // Audit Log
                    items(state.allHistory, key = { it.id }) { ev ->
                        MayaGlassCard {
                            Text(ev.action, style = MaterialTheme.typography.titleSmall, color = ext.accentCyan)
                            Text(ev.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    codeTargetPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { codeTargetPlan = null },
            title = { Text("Issue Code: ${plan.name}") },
            text = {
                OutlinedTextField(
                    value = assignEmail,
                    onValueChange = { assignEmail = it },
                    label = { Text("Assign to Email (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        licenseViewModel.generateCode(plan, assignEmail, 30)
                        codeTargetPlan = null
                        selectedTab = 2
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                ) { Text("Generate Key", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { codeTargetPlan = null }) { Text("Cancel") } }
        )
    }

    if (showCustomPlanDialog) {
        var name by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("45") }
        var price by remember { mutableStateOf("299") }
        var devices by remember { mutableStateOf("2") }
        AlertDialog(
            onDismissRequest = { showCustomPlanDialog = false },
            title = { Text("Create Custom Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Plan Name") }, singleLine = true)
                    OutlinedTextField(days, { days = it.filter(Char::isDigit) }, label = { Text("Duration (Days)") }, singleLine = true)
                    OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("Price (INR)") }, singleLine = true)
                    OutlinedTextField(devices, { devices = it.filter(Char::isDigit) }, label = { Text("Max Devices") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        licenseViewModel.savePlan(
                            planId = "custom_${name.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                            name = name,
                            description = "Custom-duration MAYA AI Premium plan.",
                            durationDays = days.toIntOrNull() ?: 30,
                            priceInr = price.toIntOrNull() ?: 199,
                            maxDevices = devices.toIntOrNull() ?: 2,
                            isActive = true,
                            isLifetime = false
                        )
                        showCustomPlanDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary)
                ) { Text("Save Plan", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showCustomPlanDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    MayaGlassCard(modifier = modifier, borderColor = accent.copy(alpha = 0.45f)) {
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = accent)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
