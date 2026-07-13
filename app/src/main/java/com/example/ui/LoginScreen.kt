package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.RepairRecordViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: RepairRecordViewModel,
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val firebaseApiKey by viewModel.firebaseApiKey.collectAsState()
    val firebaseUrl by viewModel.firebaseUrl.collectAsState()

    val rememberMePref by viewModel.rememberMe.collectAsState()
    val rememberedEmailPref by viewModel.rememberedEmail.collectAsState()

    var isRegisterMode by remember { mutableStateOf(false) }
    var isConfigOpen by remember { mutableStateOf(false) }

    var rememberMe by remember(rememberMePref) { mutableStateOf(rememberMePref) }

    // Text field states
    var email by remember(rememberedEmailPref) { mutableStateOf(rememberedEmailPref) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    // Password visibility states
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }

    // Error and validation states
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }
    var globalError by remember { mutableStateOf<String?>(null) }

    // Loading state
    var isLoading by remember { mutableStateOf(false) }

    // Sync input states for the API settings drawer
    var tempUrl by remember(firebaseUrl) { mutableStateOf(firebaseUrl) }
    var tempApiKey by remember(firebaseApiKey) { mutableStateOf(firebaseApiKey) }

    // Email format validator
    fun isValidEmail(target: CharSequence): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(target).matches()
    }

    // Trigger clear errors
    LaunchedEffect(isRegisterMode) {
        emailError = null
        passwordError = null
        confirmPasswordError = null
        globalError = null
        password = ""
        confirmPassword = ""
    }

    Scaffold(
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .verticalScroll(rememberScrollState())
        ) {
            // Floating Firebase credentials configurations icon at the top right
            IconButton(
                onClick = { isConfigOpen = !isConfigOpen },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .testTag("btn_toggle_login_config"),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Icon(
                    imageVector = if (isConfigOpen) Icons.Default.Close else Icons.Default.Settings,
                    contentDescription = "Configure Firebase",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                // Custom dynamic repair shop vector logo
                RepairHubLogo()

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isRegisterMode) "Create Account" else "Welcome Back",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("login_title")
                )

                Text(
                    text = if (isRegisterMode) "Join Mobile Repair Hub to start tracking" else "Login to continue",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("login_subtitle")
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Firebase Credential drawer
                AnimatedVisibility(
                    visible = isConfigOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Firebase Connection Settings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Required to use email/password login and synchronized cloud backups.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = tempUrl,
                                onValueChange = { tempUrl = it },
                                label = { Text("Database URL") },
                                placeholder = { Text("https://your-project.firebaseio.com") },
                                modifier = Modifier.fillMaxWidth().testTag("login_config_url"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = tempApiKey,
                                onValueChange = { tempApiKey = it },
                                label = { Text("Web API Key") },
                                placeholder = { Text("AIzaSy...") },
                                modifier = Modifier.fillMaxWidth().testTag("login_config_key"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { isConfigOpen = false }),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    viewModel.updateFirebaseSettings(tempUrl, tempUrl.isNotBlank(), tempApiKey)
                                    isConfigOpen = false
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.fillMaxWidth().testTag("btn_save_login_config"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Save Settings")
                            }
                        }
                    }
                }

                // Global Error Notice Card
                globalError?.let { err ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("login_error_card"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = "Error",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Auth form fields
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Email Field
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                emailError = null
                                globalError = null
                            },
                            label = { Text("Email Address") },
                            placeholder = { Text("email@example.com") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            isError = emailError != null,
                            supportingText = emailError?.let { { Text(it) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_input"),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            enabled = !isLoading
                        )

                        // Password Field
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                passwordError = null
                                globalError = null
                            },
                            label = { Text("Password") },
                            placeholder = { Text("Min. 6 characters") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                    Icon(
                                        imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (isPasswordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            isError = passwordError != null,
                            supportingText = passwordError?.let { { Text(it) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_input"),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                onDone = {
                                    keyboardController?.hide()
                                    if (!isRegisterMode) {
                                        // Trigger login
                                        isLoading = true
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            enabled = !isLoading
                        )

                        // Confirm Password (Only in Registration Mode)
                        AnimatedVisibility(
                            visible = isRegisterMode,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    confirmPasswordError = null
                                    globalError = null
                                },
                                label = { Text("Confirm Password") },
                                leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                        Icon(
                                            imageVector = if (isConfirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle password"
                                        )
                                    }
                                },
                                visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                isError = confirmPasswordError != null,
                                supportingText = confirmPasswordError?.let { { Text(it) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_password_input"),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { keyboardController?.hide() }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                enabled = !isLoading
                            )
                        }

                        // Remember Me & Forgot Password Row (Always show Remember Me, show Forgot Password only in Login Mode)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable(enabled = !isLoading) {
                                        rememberMe = !rememberMe
                                        viewModel.updateRememberMeChecked(rememberMe)
                                    }
                                    .testTag("remember_me_checkbox_layout")
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = {
                                        rememberMe = it
                                        viewModel.updateRememberMeChecked(it)
                                    },
                                    modifier = Modifier.testTag("remember_me_checkbox"),
                                    enabled = !isLoading
                                )
                                Text(
                                    text = "Remember Me",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (!isRegisterMode) {
                                TextButton(
                                    onClick = {
                                        if (email.isBlank()) {
                                            emailError = "Please enter your email to reset password."
                                        } else if (!isValidEmail(email)) {
                                            emailError = "Please enter a valid email format."
                                        } else {
                                            isLoading = true
                                            viewModel.forgotPassword(
                                                email = email.trim(),
                                                onSuccess = {
                                                    isLoading = false
                                                    ScaffoldMessengerState.showSnackbar(context, "Password reset email sent successfully!")
                                                },
                                                onError = { err ->
                                                    isLoading = false
                                                    globalError = err
                                                }
                                            )
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.testTag("btn_forgot_password")
                                ) {
                                    Text("Forgot Password?")
                                }
                            }
                        }

                        // Primary Auth Action Button
                        Button(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()

                                var hasError = false
                                if (email.isBlank()) {
                                    emailError = "Email is required"
                                    hasError = true
                                } else if (!isValidEmail(email)) {
                                    emailError = "Invalid email format"
                                    hasError = true
                                }

                                if (password.isBlank()) {
                                    passwordError = "Password is required"
                                    hasError = true
                                } else if (password.length < 6) {
                                    passwordError = "Password must be at least 6 characters"
                                    hasError = true
                                }

                                if (isRegisterMode) {
                                    if (confirmPassword.isBlank()) {
                                        confirmPasswordError = "Confirm password is required"
                                        hasError = true
                                    } else if (password != confirmPassword) {
                                        confirmPasswordError = "Passwords do not match"
                                        hasError = true
                                    }
                                }

                                if (!hasError) {
                                    isLoading = true
                                    if (isRegisterMode) {
                                        viewModel.registerUser(
                                            email = email.trim(),
                                            password = password.trim(),
                                            rememberMe = rememberMe,
                                            onSuccess = {
                                                isLoading = false
                                                onLoginSuccess()
                                            },
                                            onError = { err ->
                                                isLoading = false
                                                globalError = err
                                            }
                                        )
                                    } else {
                                        viewModel.loginUser(
                                            email = email.trim(),
                                            password = password.trim(),
                                            rememberMe = rememberMe,
                                            onSuccess = {
                                                isLoading = false
                                                onLoginSuccess()
                                            },
                                            onError = { err ->
                                                isLoading = false
                                                globalError = err
                                            }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_primary_auth"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            ),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (isRegisterMode) "Register" else "Login",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Toggle Between Login / Register
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isRegisterMode) "Already have an account? " else "Don't have an account? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isRegisterMode) "Login" else "Register",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(enabled = !isLoading) {
                                isRegisterMode = !isRegisterMode
                            }
                            .testTag("toggle_register_mode_link")
                    )
                }

                // Friendly Tip if firebase credentials are missing
                if (firebaseApiKey.isBlank()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Tip",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Pro-Tip: Click the Settings wheel in the top right corner to configure your custom Firebase credentials.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RepairHubLogo() {
    Box(
        modifier = Modifier
            .size(100.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Draw a gear background representing engineering/repair shop theme
            // Center of gear
            val centerX = width / 2f
            val centerY = height / 2f
            val radius = width / 4f

            // Gear Hub
            drawCircle(
                color = Color.White.copy(alpha = 0.15f),
                radius = radius * 1.5f,
                center = androidx.compose.ui.geometry.Offset(centerX, centerY)
            )
        }

        // Inside icon: Smartphone + Wrench vector
        Icon(
            imageVector = Icons.Default.Build,
            contentDescription = "Repair Tool Logo",
            tint = Color.White,
            modifier = Modifier.size(48.dp)
        )
    }
}

object ScaffoldMessengerState {
    fun showSnackbar(context: android.content.Context, message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
    }
}
