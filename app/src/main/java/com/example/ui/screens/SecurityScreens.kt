package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.model.AuthType
import com.example.model.RelockTimeout
import com.example.security.SecurityManager
import com.example.system.SystemControlHelper
import com.example.ui.AuthChallenge
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AuthChallengeOverlay(
    challenge: AuthChallenge,
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val bioAvailable = remember(context) { SecurityManager.isBiometricAvailable(context) }
    val reduceMotion = state.settings.batterySaverMode

    var input by remember { mutableStateOf("") }
    var showPinDigits by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableStateOf(0) }
    var showRecovery by remember { mutableStateOf(false) }
    val shakeOffset = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(failedAttempts) {
        if (failedAttempts > 0 && !reduceMotion) {
            val deltas = listOf(-18f, 18f, -12f, 12f, -6f, 0f)
            for (d in deltas) {
                shakeOffset.animateTo(
                    targetValue = d,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 45)
                )
            }
        }
    }

    LaunchedEffect(challenge) {
        if (state.security.biometricEnabled && bioAvailable && activity != null) {
            SecurityManager.showBiometricPrompt(
                activity = activity,
                title = challenge.title,
                subtitle = challenge.subtitle,
                onSuccess = { viewModel.onAuthSucceeded(challenge.target) },
                onError = { errorMsg = it }
            )
        }
    }

    val isHiddenVault = challenge.target == com.example.ui.AuthTarget.OpenHiddenApps
    val isPinMode = state.security.authType == AuthType.PIN ||
        (isHiddenVault && state.security.hiddenPinCipher.isNotEmpty())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("auth_challenge_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isHiddenVault) Icons.Default.Shield else Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Text(challenge.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                challenge.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isHiddenVault) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Unlocks once per session · Auto-locks on screen off",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(visible = errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (isPinMode) {
                // 4–6 Digit PIN Slot Display with Shake Animation
                Row(
                    modifier = Modifier
                        .graphicsLayer { translationX = shakeOffset.value }
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 0 until 6) {
                        val filled = idx < input.length
                        val ch = if (filled) input[idx].toString() else ""
                        val slotScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (filled) 1.05f else 1f,
                            animationSpec = if (reduceMotion) androidx.compose.animation.core.snap()
                            else androidx.compose.animation.core.spring(),
                            label = "pin_slot_scale_$idx"
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (filled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .size(width = 40.dp, height = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                            ) {
                                if (filled) {
                                    if (showPinDigits) {
                                        Text(
                                            text = ch,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (20 * slotScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size((12 * slotScale).dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Show / Hide PIN Toggle
                TextButton(
                    onClick = { showPinDigits = !showPinDigits },
                    modifier = Modifier.testTag("toggle_pin_visibility")
                ) {
                    Icon(
                        imageVector = if (showPinDigits) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showPinDigits) "Hide PIN" else "Show PIN",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (showPinDigits) "Hide PIN" else "Show PIN")
                }

                // Numeric PIN Keypad (4–6 digits)
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "⌫")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            errorMsg = null
                                            when (key) {
                                                "C" -> input = ""
                                                "⌫" -> if (input.isNotEmpty()) input = input.dropLast(1)
                                                else -> {
                                                    if (input.length < 6) {
                                                        input += key
                                                        if (input.length >= 4 && viewModel.verifyCredential(input, challenge.target)) {
                                                            viewModel.onAuthSucceeded(challenge.target)
                                                        } else if (input.length == 6) {
                                                            errorMsg = "Incorrect PIN. Please try again."
                                                            failedAttempts += 1
                                                            input = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "⌫") {
                                            Icon(Icons.Default.Backspace, contentDescription = "Backspace")
                                        } else {
                                            Text(
                                                key,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        when {
                            input.length < 4 -> {
                                errorMsg = "Enter your 4–6 digit PIN to unlock."
                                failedAttempts += 1
                            }
                            viewModel.verifyCredential(input, challenge.target) -> {
                                viewModel.onAuthSucceeded(challenge.target)
                            }
                            else -> {
                                errorMsg = "Incorrect PIN. Please try again."
                                failedAttempts += 1
                                input = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button")
                ) {
                    Text("Unlock")
                }
            } else {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; errorMsg = null },
                    label = { Text("Enter Password") },
                    visualTransformation = if (showPinDigits) androidx.compose.ui.text.input.VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPinDigits = !showPinDigits },
                            modifier = Modifier.testTag("toggle_pin_visibility")
                        ) {
                            Icon(
                                if (showPinDigits) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPinDigits) "Hide" else "Show"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_auth_input")
                )
                Button(
                    onClick = {
                        if (viewModel.verifyCredential(input, challenge.target)) {
                            viewModel.onAuthSucceeded(challenge.target)
                        } else {
                            errorMsg = "Incorrect password. Please try again."
                            failedAttempts += 1
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button")
                ) {
                    Text("Unlock")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.security.biometricEnabled && bioAvailable && activity != null) {
                    OutlinedButton(onClick = {
                        SecurityManager.showBiometricPrompt(
                            activity = activity,
                            title = challenge.title,
                            subtitle = challenge.subtitle,
                            onSuccess = { viewModel.onAuthSucceeded(challenge.target) },
                            onError = { errorMsg = it }
                        )
                    }) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Biometric")
                    }
                }
                if (challenge.showRecoveryOption &&
                    (state.security.recoveryAnswerHash.isNotEmpty() || state.security.backupCodeHash.isNotEmpty())
                ) {
                    TextButton(
                        onClick = { showRecovery = true },
                        modifier = Modifier.testTag("forgot_pin_button")
                    ) {
                        Text("Forgot PIN?")
                    }
                }
                TextButton(onClick = { viewModel.cancelAuthChallenge() }) {
                    Text("Cancel")
                }
            }
        }
    }

    if (showRecovery) {
        RecoveryResetDialog(
            question = state.security.recoveryQuestion,
            onDismiss = { showRecovery = false },
            onRecoverWithExistingFlow = { answerOrCode ->
                val sec = state.security
                val okAnswer = SecurityManager.verifySecret(
                    answerOrCode.trim().lowercase(),
                    sec.recoveryAnswerHash,
                    sec.recoveryAnswerSalt
                )
                val okCode = SecurityManager.verifySecret(
                    answerOrCode.trim().uppercase(),
                    sec.backupCodeHash,
                    sec.backupCodeSalt
                )
                if (okAnswer || okCode) {
                    showRecovery = false
                    viewModel.openPinSetupForRecovery()
                    true
                } else {
                    false
                }
            }
        )
    }
}

@Composable
fun SetupSecurityCredentialDialog(
    initialType: AuthType = AuthType.PIN,
    onDismiss: () -> Unit,
    onConfigured: (type: AuthType, secret: String, question: String, answer: String, bio: Boolean) -> String
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val bioAvailable = remember { SecurityManager.isBiometricAvailable(context) }

    var authType by remember { mutableStateOf(if (initialType == AuthType.NONE) AuthType.PIN else initialType) }
    var secret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var showDigits by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("What was the name of your first school?") }
    var answer by remember { mutableStateOf("") }
    var enableBio by remember { mutableStateOf(bioAvailable) }
    var error by remember { mutableStateOf<String?>(null) }
    var generatedCode by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .heightIn(max = 620.dp)
        ) {
            if (generatedCode != null) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Save Your Recovery Code", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Your PIN is encrypted via Android Keystore and never saved in plain text. Save this one-time backup code in case you forget your PIN:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = generatedCode!!,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = onDismiss) { Text("I Saved It") }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .padding(22.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Set Up Hidden Apps & Vault PIN", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = authType == AuthType.PIN,
                            onClick = { authType = AuthType.PIN; secret = ""; confirmSecret = ""; error = null },
                            label = { Text("PIN (4–6 digits)") }
                        )
                        FilterChip(
                            selected = authType == AuthType.PASSWORD,
                            onClick = { authType = AuthType.PASSWORD; secret = ""; confirmSecret = ""; error = null },
                            label = { Text("Password") }
                        )
                    }
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { next ->
                            if (authType == AuthType.PIN) {
                                secret = next.filter { it.isDigit() }.take(6)
                            } else {
                                secret = next
                            }
                            error = null
                        },
                        label = { Text(if (authType == AuthType.PIN) "New PIN (4–6 digits)" else "New Password") },
                        visualTransformation = if (showDigits) androidx.compose.ui.text.input.VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showDigits = !showDigits }) {
                                Icon(
                                    if (showDigits) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showDigits) "Hide" else "Show"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (authType == AuthType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmSecret,
                        onValueChange = { next ->
                            if (authType == AuthType.PIN) {
                                confirmSecret = next.filter { it.isDigit() }.take(6)
                            } else {
                                confirmSecret = next
                            }
                            error = null
                        },
                        label = { Text("Confirm") },
                        visualTransformation = if (showDigits) androidx.compose.ui.text.input.VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (authType == AuthType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_pin_confirm_input")
                    )
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Recovery Question") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        label = { Text("Recovery Answer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("setup_recovery_answer")
                    )
                    if (bioAvailable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Biometric Unlock")
                            Switch(checked = enableBio, onCheckedChange = { enableBio = it })
                        }
                    }
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (authType == AuthType.PIN && (secret.length !in 4..6 || !secret.all { it.isDigit() })) {
                                    error = "PIN must be 4 to 6 digits"
                                } else if (secret.length < 4) {
                                    error = "Must be at least 4 characters"
                                } else if (secret != confirmSecret) {
                                    error = "Entries do not match"
                                } else if (answer.isBlank()) {
                                    error = "Please enter a recovery answer"
                                } else {
                                    generatedCode = onConfigured(authType, secret, question, answer, enableBio)
                                }
                            },
                            modifier = Modifier.testTag("setup_pin_save_button")
                        ) { Text("Save") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoveryResetDialog(
    question: String,
    onDismiss: () -> Unit,
    onRecoverWithExistingFlow: (answerOrCode: String) -> Boolean
) {
    BackHandler(onBack = onDismiss)
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Forgot PIN Recovery", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Verify your recovery answer or one-time backup code to set a new PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (question.isNotBlank()) {
                    Text("Question: $question", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it; error = null },
                    label = { Text("Recovery Answer or Backup Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("recovery_answer_input")
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (answer.isBlank()) {
                                error = "Enter your recovery answer or backup code"
                            } else if (!onRecoverWithExistingFlow(answer)) {
                                error = "Recovery answer or backup code invalid"
                            }
                        },
                        modifier = Modifier.testTag("recovery_verify_button")
                    ) { Text("Continue to PIN Setup") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenAppsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortDescending by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showPickToHideDialog by remember { mutableStateOf(false) }
    var showVaultInfoDialog by remember { mutableStateOf(false) }
    var contextApp by remember { mutableStateOf<com.example.model.InstalledApp?>(null) }

    val vaultCyan = androidx.compose.ui.graphics.Color(0xFF00E5FF)
    val vaultBgTop = androidx.compose.ui.graphics.Color(0xFF050810)
    val vaultBgBottom = androidx.compose.ui.graphics.Color(0xFF0B1325)

    val allHiddenApps = remember(state.installedApps, state.security.hiddenPackages) {
        state.installedApps.filter { state.security.hiddenPackages.contains(it.packageName) }
    }

    val displayedHiddenApps = remember(allHiddenApps, searchQuery, sortDescending, state.customIcons) {
        val filtered = if (searchQuery.isBlank()) {
            allHiddenApps
        } else {
            val q = searchQuery.trim().lowercase()
            allHiddenApps.filter { app ->
                val customLabel = state.customIcons[app.packageName]?.customLabel
                app.label.lowercase().contains(q) || (customLabel?.lowercase()?.contains(q) == true)
            }
        }
        if (sortDescending) {
            filtered.sortedByDescending { (state.customIcons[it.packageName]?.customLabel ?: it.label).lowercase() }
        } else {
            filtered.sortedBy { (state.customIcons[it.packageName]?.customLabel ?: it.label).lowercase() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(vaultBgTop, vaultBgBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("hidden_apps_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Premium Top Header
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    titleContentColor = androidx.compose.ui.graphics.Color.White,
                    navigationIconContentColor = androidx.compose.ui.graphics.Color.White,
                    actionIconContentColor = androidx.compose.ui.graphics.Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBackHome() },
                        modifier = Modifier.testTag("hidden_apps_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Hidden Apps",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = vaultCyan.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${allHiddenApps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = vaultCyan,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .testTag("hidden_apps_count")
                                )
                            }
                        }
                        Text(
                            text = "${allHiddenApps.size} hidden · ${if (sortDescending) "Z–A" else "A–Z"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = androidx.compose.ui.graphics.Color(0xFF9FB0CC)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.testTag("hidden_apps_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search hidden apps",
                            tint = if (showSearchBar) vaultCyan else androidx.compose.ui.graphics.Color.White
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("hidden_apps_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort A–Z") },
                                leadingIcon = {
                                    Icon(
                                        if (!sortDescending) Icons.Default.Check else Icons.Default.SortByAlpha,
                                        contentDescription = null,
                                        tint = if (!sortDescending) vaultCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortDescending = false
                                    showOverflowMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort Z–A") },
                                leadingIcon = {
                                    Icon(
                                        if (sortDescending) Icons.Default.Check else Icons.Default.SortByAlpha,
                                        contentDescription = null,
                                        tint = if (sortDescending) vaultCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortDescending = true
                                    showOverflowMenu = false
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Hide Applications") },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showPickToHideDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Lock Vault Now") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.lockHiddenAppsNow()
                                },
                                modifier = Modifier.testTag("lock_hidden_vault_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Vault Privacy Info") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showVaultInfoDialog = true
                                }
                            )
                        }
                    }
                }
            )

            // Expandable Search Field
            AnimatedVisibility(
                visible = showSearchBar,
                enter = if (state.settings.batterySaverMode) fadeIn() else expandVertically() + fadeIn(),
                exit = if (state.settings.batterySaverMode) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search hidden apps...", color = androidx.compose.ui.graphics.Color(0xFF9FB0CC)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = vaultCyan) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = vaultCyan,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f),
                        focusedTextColor = androidx.compose.ui.graphics.Color.White,
                        unfocusedTextColor = androidx.compose.ui.graphics.Color.White,
                        focusedContainerColor = androidx.compose.ui.graphics.Color(0xFF0E172A),
                        unfocusedContainerColor = androidx.compose.ui.graphics.Color(0xFF0E172A)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("hidden_apps_search_input")
                )
            }

            // Responsive App Icon Grid (One UI / Pixel Drawer feel)
            if (displayedHiddenApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(vaultCyan.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = vaultCyan,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Text(
                            text = if (allHiddenApps.isEmpty()) "No hidden apps in vault" else "No matching hidden apps",
                            style = MaterialTheme.typography.titleMedium,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                        Text(
                            text = if (allHiddenApps.isEmpty()) {
                                "Apps hidden here are removed from the drawer and search without uninstalling."
                            } else {
                                "Try clearing your search filter."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.ui.graphics.Color(0xFF9FB0CC),
                            textAlign = TextAlign.Center
                        )
                        if (allHiddenApps.isEmpty()) {
                            Button(
                                onClick = { showPickToHideDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = vaultCyan,
                                    contentColor = androidx.compose.ui.graphics.Color(0xFF001A20)
                                ),
                                modifier = Modifier.testTag("add_hidden_apps_cta")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Hide Applications", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val columns = when {
                        maxWidth >= 840.dp -> 6
                        maxWidth >= 600.dp -> 5
                        else -> 4
                    }
                    val iconShapeForVault = if (state.settings.iconShape == com.example.model.IconShape.ROUNDED_SQUARE ||
                        state.settings.iconShape == com.example.model.IconShape.SQUIRCLE ||
                        state.settings.iconShape == com.example.model.IconShape.CIRCLE ||
                        state.settings.iconShape == com.example.model.IconShape.TEARDROP
                    ) state.settings.iconShape else com.example.model.IconShape.ROUNDED_SQUARE

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("hidden_apps_grid"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(displayedHiddenApps, key = { it.packageName }) { app ->
                            val itemMod = if (!state.settings.batterySaverMode) {
                                Modifier.animateItem()
                            } else {
                                Modifier
                            }
                            com.example.ui.components.AppTile(
                                packageName = app.packageName,
                                defaultLabel = app.label,
                                customConfig = state.customIcons[app.packageName],
                                iconSizeDp = state.settings.iconSizeDp.coerceAtLeast(54),
                                textSizeSp = state.settings.textSizeSp.coerceAtLeast(12),
                                hideAllLabels = false,
                                iconShape = iconShapeForVault,
                                iconPack = state.settings.iconPack,
                                badgeCount = 0,
                                isLocked = state.security.lockedPackages.contains(app.packageName),
                                labelColor = androidx.compose.ui.graphics.Color(0xFFEAF2FF),
                                activityName = app.activityName,
                                externalIconPackPackage = state.settings.externalIconPackPackage,
                                modifier = itemMod.testTag("hidden_app_tile_${app.packageName}"),
                                onClick = { viewModel.launchApp(app) },
                                onLongClick = { contextApp = app }
                            )
                        }
                    }
                }
            }

            // Subtle compact privacy & quick-add footer bar (no bulky cards)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFF070C17).copy(alpha = 0.85f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showVaultInfoDialog = true }
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = vaultCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Auto-locks on screen off · Tap for details",
                        style = MaterialTheme.typography.labelMedium,
                        color = androidx.compose.ui.graphics.Color(0xFF9FB0CC)
                    )
                }
                TextButton(
                    onClick = { showPickToHideDialog = true },
                    modifier = Modifier.testTag("hidden_apps_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = vaultCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hide Apps", color = vaultCyan)
                }
            }
        }

        // Long-Press App Context Menu Sheet: 1. Open App, 2. Unhide App, 3. App Information
        if (contextApp != null) {
            val app = contextApp!!
            val displayTitle = state.customIcons[app.packageName]?.customLabel ?: app.label
            BackHandler { contextApp = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { contextApp = null }
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = androidx.compose.ui.graphics.Color(0xFF0D1628),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    tonalElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f))
                            )
                        }
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                        HorizontalDivider(color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.1f))
                        val itemColors = androidx.compose.material3.ListItemDefaults.colors(
                            containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            headlineColor = androidx.compose.ui.graphics.Color.White
                        )
                        ListItem(
                            colors = itemColors,
                            leadingContent = {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = vaultCyan)
                            },
                            headlineContent = { Text("Open App", color = androidx.compose.ui.graphics.Color.White) },
                            modifier = Modifier
                                .clickable {
                                    contextApp = null
                                    viewModel.launchApp(app)
                                }
                                .testTag("hidden_ctx_open")
                        )
                        ListItem(
                            colors = itemColors,
                            leadingContent = {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = vaultCyan)
                            },
                            headlineContent = { Text("Unhide App", color = androidx.compose.ui.graphics.Color.White) },
                            modifier = Modifier
                                .clickable {
                                    contextApp = null
                                    viewModel.toggleHiddenApp(app.packageName)
                                }
                                .testTag("hidden_ctx_unhide")
                        )
                        ListItem(
                            colors = itemColors,
                            leadingContent = {
                                Icon(Icons.Default.Info, contentDescription = null, tint = vaultCyan)
                            },
                            headlineContent = { Text("App Information", color = androidx.compose.ui.graphics.Color.White) },
                            modifier = Modifier
                                .clickable {
                                    contextApp = null
                                    SystemControlHelper.openAppInfo(context, app.packageName)
                                }
                                .testTag("hidden_ctx_info")
                        )
                    }
                }
            }
        }
    }

    // Hide Applications Picker Dialog
    if (showPickToHideDialog) {
        var pickerQuery by remember { mutableStateOf("") }
        val visibleApps = remember(state.installedApps, state.security.hiddenPackages, pickerQuery) {
            val base = state.installedApps.filterNot { state.security.hiddenPackages.contains(it.packageName) }
            if (pickerQuery.isBlank()) base
            else base.filter { it.label.contains(pickerQuery, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showPickToHideDialog = false },
            title = { Text("Hide Applications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("Search apps to hide...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        items(visibleApps, key = { it.packageName }) { app ->
                            ListItem(
                                headlineContent = { Text(app.label) },
                                trailingContent = {
                                    TextButton(onClick = { viewModel.toggleHiddenApp(app.packageName) }) {
                                        Text("Hide", color = vaultCyan)
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickToHideDialog = false }) { Text("Done") }
            }
        )
    }

    if (showVaultInfoDialog) {
        AlertDialog(
            onDismissRequest = { showVaultInfoDialog = false },
            title = { Text("About Hidden Apps Vault") },
            text = {
                Text(
                    "Your Hidden Apps Vault unlocks once per device session and automatically re-locks when the screen turns off or the launcher restarts.\n\n" +
                        "Hiding an app removes it from the launcher app drawer, home pages, dock, and launcher search only. It does not uninstall the app or hide it from Android System Settings."
                )
            },
            confirmButton = {
                TextButton(onClick = { showVaultInfoDialog = false }) { Text("Got It") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockSettingsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current
    val bioAvailable = remember { SecurityManager.isBiometricAvailable(context) }
    val hasUsagePerm = remember(state) { SystemControlHelper.hasUsageStatsPermission(context) }
    var showChangeSecret by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val filteredApps = remember(state.installedApps, search) {
        if (search.isBlank()) state.installedApps
        else state.installedApps.filter { it.label.contains(search, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Advanced App Lock") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBackHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("app_lock_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Android Security Limitations: On non-rooted devices, App Lock protects launches inside Z-Launcher Pro and optional foreground monitoring, but cannot block force-stop, app uninstallation in System Settings, permission revocation, or Safe Mode.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Authentication Method", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (state.security.authType == AuthType.NONE) "Not configured"
                                    else "${state.security.authType.label} active (PBKDF2 salted hash)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(onClick = { showChangeSecret = true }) {
                                Text(if (state.security.authType == AuthType.NONE) "Set Up" else "Change")
                            }
                        }

                        if (bioAvailable && state.security.authType != AuthType.NONE) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Biometric Unlock")
                                Switch(
                                    checked = state.security.biometricEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateSecurityConfig { it.copy(biometricEnabled = enabled) }
                                    }
                                )
                            }
                        }

                        HorizontalDivider()
                        Text("Relock Timeout", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RelockTimeout.entries.take(3).forEach { rt ->
                                FilterChip(
                                    selected = state.security.relockTimeout == rt,
                                    onClick = { viewModel.updateSecurityConfig { it.copy(relockTimeout = rt) } },
                                    label = { Text(rt.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RelockTimeout.entries.drop(3).forEach { rt ->
                                FilterChip(
                                    selected = state.security.relockTimeout == rt,
                                    onClick = { viewModel.updateSecurityConfig { it.copy(relockTimeout = rt) } },
                                    label = { Text(rt.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("System-Wide Foreground Monitor", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (hasUsagePerm) "Usage Access granted (disabled in Battery Saver)"
                                    else "Requires Usage Access permission to detect launches from Recents",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.security.systemMonitorEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !SystemControlHelper.hasUsageStatsPermission(context)) {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                    viewModel.updateSecurityConfig { it.copy(systemMonitorEnabled = enabled) }
                                }
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Filter installed apps to protect") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredApps, key = { it.packageName }) { app ->
                val locked = state.security.lockedPackages.contains(app.packageName)
                Card {
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = if (locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        headlineContent = { Text(app.label) },
                        supportingContent = { Text(app.packageName, style = MaterialTheme.typography.labelSmall) },
                        trailingContent = {
                            Checkbox(
                                checked = locked,
                                onCheckedChange = { viewModel.toggleLockedApp(app.packageName) }
                            )
                        },
                        modifier = Modifier.clickable { viewModel.toggleLockedApp(app.packageName) }
                    )
                }
            }
        }
    }

    if (showChangeSecret) {
        SetupSecurityCredentialDialog(
            initialType = state.security.authType,
            onDismiss = { showChangeSecret = false },
            onConfigured = { type, sec, q, ans, bio ->
                viewModel.configureSecurityCredential(type, sec, q, ans, bio)
            }
        )
    }
}
