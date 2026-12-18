package com.babudivana.maya.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.babudivana.maya.auth.MayaAuthManager
import com.babudivana.maya.ui.components.IndianTricolorFlag
import com.babudivana.maya.ui.components.MadeInIndiaBadge
import com.babudivana.maya.ui.components.MayaAvatarGlow
import com.babudivana.maya.ui.components.MayaBackdrop
import com.babudivana.maya.ui.components.MayaGlassCard
import com.babudivana.maya.ui.components.PermanentDeveloperIdentityBlock
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.example.R
import com.google.firebase.auth.FirebaseUser

enum class AuthFlowStep { WELCOME, LOGIN, SIGN_UP }

@Composable
fun AuthFlowContainer(
    authManager: MayaAuthManager,
    onAuthenticated: (FirebaseUser) -> Unit
) {
    var step by remember { mutableStateOf(AuthFlowStep.WELCOME) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    MayaBackdrop {
        when (step) {
            AuthFlowStep.WELCOME -> WelcomeScreen(
                onGetStarted = { step = AuthFlowStep.LOGIN },
                onCreateAccount = { step = AuthFlowStep.SIGN_UP },
                onOpenPrivacy = { showPrivacyDialog = true },
                onOpenTerms = { showTermsDialog = true }
            )
            AuthFlowStep.LOGIN -> LoginScreen(
                authManager = authManager,
                onAuthenticated = onAuthenticated,
                onGoToSignUp = { step = AuthFlowStep.SIGN_UP },
                onOpenPrivacy = { showPrivacyDialog = true },
                onOpenTerms = { showTermsDialog = true }
            )
            AuthFlowStep.SIGN_UP -> SignUpScreen(
                authManager = authManager,
                onAuthenticated = onAuthenticated,
                onGoToLogin = { step = AuthFlowStep.LOGIN },
                onOpenPrivacy = { showPrivacyDialog = true },
                onOpenTerms = { showTermsDialog = true }
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy — Maya AI") },
            text = {
                Text(
                    "Maya AI uses official Google Identity & Firebase Authentication so your Google password is never collected or stored by Maya. " +
                        "Personal memories, conversations, tasks, and audio recordings stay stored locally in your device's private database. " +
                        "You can log out or permanently delete your Maya account anytime from Profile & Settings."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms & Conditions — Maya AI") },
            text = {
                Text(
                    "Maya AI is an independent Made in India personal AI assistant developed by Babu Divana rtx. " +
                        "It is not affiliated with, endorsed by, or owned by any government entity. " +
                        "Device control actions require explicit user Accessibility permission and never bypass passwords, OTP, authentication, or payments."
                )
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onCreateAccount: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    val ext = LocalMayaColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        MadeInIndiaBadge()
        MayaAvatarGlow(size = 152.dp, isActive = true)

        Text(
            text = "MAYA AI",
            style = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary))
            )
        )
        Text(
            text = "Hello! Meet your personal Hybrid AI Agent for voice, device control, memory, and smart verified tasks.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        MayaGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureHighlightRow(Icons.Default.AutoAwesome, "Hybrid Offline + Gemini Online Brain", ext.glowPrimary)
                FeatureHighlightRow(Icons.Default.Mic, "Configurable Multilingual Voice Studio", ext.glowSecondary)
                FeatureHighlightRow(Icons.Default.PhoneAndroid, "Verified Accessibility Device Control", ext.accentCyan)
                FeatureHighlightRow(Icons.Default.Security, "Official Google Sign-In & Local Vault", ext.success)
            }
        }

        Button(
            onClick = onGetStarted,
            colors = ButtonDefaults.buttonColors(containerColor = ext.glowPrimary),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("welcome_get_started_btn")
        ) {
            Text("Continue to Login", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.size(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
        }

        OutlinedButton(
            onClick = onCreateAccount,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("welcome_create_account_btn")
        ) {
            Text("Create Account", style = MaterialTheme.typography.titleMedium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Privacy Policy",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowSecondary,
                modifier = Modifier.clickable(onClick = onOpenPrivacy).padding(vertical = 8.dp)
            )
            Text(
                "Terms & Conditions",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowSecondary,
                modifier = Modifier.clickable(onClick = onOpenTerms).padding(vertical = 8.dp)
            )
        }

        PermanentDeveloperIdentityBlock(compact = true)
    }
}

@Composable
private fun LoginScreen(
    authManager: MayaAuthManager,
    onAuthenticated: (FirebaseUser) -> Unit,
    onGoToSignUp: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val ext = LocalMayaColors.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MayaLogoMark()
        MadeInIndiaBadge(compact = true)

        Text(
            text = "Welcome Back",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Sign in securely with your Google account to unlock your personal Maya AI workspace.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        MayaGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ext.glowPrimary.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoogleContinueButton(
                    label = "Continue with Google",
                    isLoading = isLoading,
                    modifier = Modifier.testTag("login_google_btn")
                ) {
                    isLoading = true
                    errorMessage = null
                    authManager.signInWithGoogle(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = { user ->
                            isLoading = false
                            onAuthenticated(user)
                        },
                        onAuthCancelled = {
                            isLoading = false
                            errorMessage = "Google sign-in was cancelled. Tap Continue with Google to try again."
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        }
                    )
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.errorSoft,
                        textAlign = TextAlign.Center
                    )
                }

                Text(
                    text = "Secure Google Identity authentication via Firebase Auth. Maya never asks for or stores your Google password.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text("New to Maya AI?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onGoToSignUp, modifier = Modifier.testTag("login_go_signup_btn")) {
                Text("Sign Up", color = ext.glowSecondary, fontWeight = FontWeight.Bold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Privacy Policy",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowPrimary,
                modifier = Modifier.clickable(onClick = onOpenPrivacy).padding(vertical = 8.dp)
            )
            Text(
                "Terms & Conditions",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowPrimary,
                modifier = Modifier.clickable(onClick = onOpenTerms).padding(vertical = 8.dp)
            )
        }

        Spacer(Modifier.height(4.dp))
        PermanentDeveloperIdentityBlock(showPrefix = true, compact = true)
    }
}

@Composable
private fun SignUpScreen(
    authManager: MayaAuthManager,
    onAuthenticated: (FirebaseUser) -> Unit,
    onGoToLogin: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val ext = LocalMayaColors.current

    var displayName by remember { mutableStateOf("") }
    var acceptedPrivacy by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MayaLogoMark()
        MadeInIndiaBadge(compact = true)

        Text(
            text = "Create Account",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Join MAYA AI with your Google account — fast, secure, password-free onboarding.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        MayaGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ext.glowSecondary.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Preferred Display Name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("signup_name_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedPrivacy = !acceptedPrivacy },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = acceptedPrivacy,
                        onCheckedChange = { acceptedPrivacy = it },
                        modifier = Modifier.testTag("signup_privacy_checkbox")
                    )
                    Text(
                        text = "I accept the Privacy Policy & Terms and Conditions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                GoogleContinueButton(
                    label = "Sign Up with Google",
                    isLoading = isLoading,
                    modifier = Modifier.testTag("signup_google_btn")
                ) {
                    if (!acceptedPrivacy) {
                        errorMessage = "Please accept the Privacy Policy & Terms to create your account."
                        return@GoogleContinueButton
                    }
                    isLoading = true
                    errorMessage = null
                    authManager.signInWithGoogle(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        overrideDisplayName = displayName.trim().ifBlank { null },
                        privacyAccepted = true,
                        onAuthSuccess = { user ->
                            isLoading = false
                            onAuthenticated(user)
                        },
                        onAuthCancelled = {
                            isLoading = false
                            errorMessage = "Account creation cancelled."
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        }
                    )
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.errorSoft
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onGoToLogin, modifier = Modifier.testTag("signup_go_login_btn")) {
                Text("Login", color = ext.glowPrimary, fontWeight = FontWeight.Bold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Privacy Policy",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowSecondary,
                modifier = Modifier.clickable(onClick = onOpenPrivacy).padding(vertical = 8.dp)
            )
            Text(
                "Terms & Conditions",
                style = MaterialTheme.typography.labelSmall,
                color = ext.glowSecondary,
                modifier = Modifier.clickable(onClick = onOpenTerms).padding(vertical = 8.dp)
            )
        }

        PermanentDeveloperIdentityBlock(showPrefix = true, compact = true)
    }
}

@Composable
private fun MayaLogoMark() {
    val ext = LocalMayaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary)),
                    shape = CircleShape
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.maya_launcher_fg),
                contentDescription = "Maya AI Made in India Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "MAYA AI",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.5.sp,
                    brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary))
                )
            )
            IndianTricolorFlag(width = 20.dp, height = 13.dp)
        }
    }
}

@Composable
private fun GoogleContinueButton(
    label: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalMayaColors.current
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF1A102B)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(1.dp, ext.glowPrimary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = ext.glowPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.AccountCircle,
                contentDescription = null,
                tint = ext.glowPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.size(10.dp))
            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
