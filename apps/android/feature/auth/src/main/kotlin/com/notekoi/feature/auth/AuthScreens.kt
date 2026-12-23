package com.notekoi.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.UserType
import com.notekoi.core.ui.R
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.SearchableMultiSelectSheet
import com.notekoi.core.ui.components.SearchableSingleSelectSheet
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme

@Composable
fun AuthFlowScreen(
    onAuthenticated: () -> Unit,
    onContinueAsGuest: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.step != AuthStep.LOGIN) {
        viewModel.setStep(AuthStep.LOGIN)
    }

    AuthContent(
        state = state,
        onContinueAsGuest = onContinueAsGuest,
        onLogin = { email, password -> viewModel.login(email, password, onAuthenticated) },
        onForgot = { viewModel.setStep(AuthStep.FORGOT_PASSWORD) },
        onRegister = { viewModel.setStep(AuthStep.REGISTER) },
        onCollegeSelected = { viewModel.loadDepartments(it) },
        onDepartmentSelected = { viewModel.loadSessions(it) },
        onSubmitStudent = { name, email, pass, col, dept, sess, reg ->
            viewModel.registerStudent(name, email, pass, col, dept, sess, reg)
        },
        onSubmitTeacher = { name, email, pass, col, depts ->
            viewModel.registerTeacher(name, email, pass, col, depts)
        },
        onVerifyOtp = { email, code -> viewModel.verifyEmail(email, code) },
        onResendOtp = { email -> viewModel.resendOtp(email) },
        onForgotPassword = { email -> viewModel.forgotPassword(email) },
        onResetPassword = { email, code, pass -> viewModel.resetPassword(email, code, pass) },
        onBackToLogin = { viewModel.setStep(AuthStep.LOGIN) },
    )
}

/**
 * Stateless root Auth container for easy previewing and testing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthContent(
    state: AuthUiState,
    onContinueAsGuest: () -> Unit,
    onLogin: (String, String) -> Unit,
    onForgot: () -> Unit,
    onRegister: () -> Unit,
    onCollegeSelected: (String) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onSubmitStudent: (String, String, String, String, String, String, String) -> Unit,
    onSubmitTeacher: (String, String, String, String, List<String>) -> Unit,
    onVerifyOtp: (String, String) -> Unit,
    onResendOtp: (String) -> Unit,
    onForgotPassword: (String) -> Unit,
    onResetPassword: (String, String, String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    if (state.step != AuthStep.LOGIN) {
                        IconButton(
                            onClick = onBackToLogin,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to Sign in",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                },
                title = {
                    if (state.step != AuthStep.LOGIN) {
                        Text(
                            text = when (state.step) {
                                AuthStep.REGISTER -> "Create account"
                                AuthStep.VERIFY_OTP -> "Verify email"
                                AuthStep.FORGOT_PASSWORD -> "Forgot password"
                                AuthStep.RESET_PASSWORD -> "Reset password"
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                },
                actions = {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        TextButton(
                            onClick = onContinueAsGuest,
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Browse as Guest",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Centered Brand Header for Login
            if (state.step == AuthStep.LOGIN) {
                Spacer(Modifier.height(16.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                width = androidx.compose.ui.unit.Dp.Hairline,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(18.dp),
                            ),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.notekoi_logo_mark),
                            contentDescription = "NoteKoi Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        text = "NoteKoi",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Your campus notes, organized & offline-ready.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // Info Message Card
            state.infoMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Error / Rate Limit Banner
            if (state.retryAfterSeconds > 0) {
                RateLimitBanner(secondsRemaining = state.retryAfterSeconds)
            } else if (state.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Dynamic Step Content (Wrapped in Crisp Paper Cards)
            when (state.step) {
                AuthStep.LOGIN -> LoginSection(
                    state = state,
                    onLogin = onLogin,
                    onForgot = onForgot,
                    onRegister = onRegister,
                )

                AuthStep.REGISTER -> RegisterSection(
                    state = state,
                    onCollegeSelected = onCollegeSelected,
                    onDepartmentSelected = onDepartmentSelected,
                    onSubmitStudent = onSubmitStudent,
                    onSubmitTeacher = onSubmitTeacher,
                    onBackToLogin = onBackToLogin,
                )

                AuthStep.VERIFY_OTP -> VerifyOtpSection(
                    state = state,
                    onVerify = onVerifyOtp,
                    onResend = onResendOtp,
                    onBackToLogin = onBackToLogin,
                )

                AuthStep.FORGOT_PASSWORD -> ForgotPasswordSection(
                    state = state,
                    onSubmit = onForgotPassword,
                    onBackToLogin = onBackToLogin,
                )

                AuthStep.RESET_PASSWORD -> ResetPasswordSection(
                    state = state,
                    onSubmit = onResetPassword,
                    onBackToLogin = onBackToLogin,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 429 Rate-Limit Countdown Banner
 */
@Composable
fun RateLimitBanner(
    secondsRemaining: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Too many attempts (429)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = "Please wait $secondsRemaining seconds before trying again.",
                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

/**
 * 1. Login Section (Crisp Paper Card on Warm Canvas)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginSection(
    state: AuthUiState,
    onLogin: (String, String) -> Unit,
    onForgot: () -> Unit,
    onRegister: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showValidationErrors by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val signInBringIntoViewRequester = remember { BringIntoViewRequester() }

    val disabledForRateLimit = state.retryAfterSeconds > 0
    val submitLogin: () -> Unit = {
        if (email.isBlank() || password.isBlank()) {
            showValidationErrors = true
        } else if (!state.isLoading && !disabledForRateLimit) {
            focusManager.clearFocus()
            onLogin(email.trim(), password)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Welcome back",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Sign in to access your college, batch, and saved offline notes.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (showValidationErrors && it.isNotBlank()) showValidationErrors = false
                    },
                    label = { Text("Institutional email") },
                    placeholder = { Text("name@college.edu.bd") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    isError = showValidationErrors && email.isBlank(),
                    supportingText = if (showValidationErrors && email.isBlank()) {
                        { Text("Enter your institutional email address", color = MaterialTheme.colorScheme.error) }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (showValidationErrors && it.isNotBlank()) showValidationErrors = false
                        },
                        label = { Text("Password") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        isError = showValidationErrors && password.isBlank(),
                        supportingText = if (showValidationErrors && password.isBlank()) {
                            { Text("Enter your password", color = MaterialTheme.colorScheme.error) }
                        } else null,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .onFocusEvent { event ->
                                if (event.isFocused) {
                                    scope.launch { signInBringIntoViewRequester.bringIntoView() }
                                }
                            },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onForgot,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                text = "Forgot password?",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Button(
                    onClick = submitLogin,
                    enabled = !state.isLoading && !disabledForRateLimit,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .bringIntoViewRequester(signInBringIntoViewRequester),
                ) {
                    Text(
                        text = if (disabledForRateLimit) "Wait ${state.retryAfterSeconds}s"
                        else if (state.isLoading) "Signing in..."
                        else "Sign in",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Footer below card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "New to NoteKoi? ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onRegister,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Create account",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 2. Register Section (Segmented Student | Teacher Toggle inside Crisp Paper Card)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterSection(
    state: AuthUiState,
    onCollegeSelected: (String) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onSubmitStudent: (String, String, String, String, String, String, String) -> Unit,
    onSubmitTeacher: (String, String, String, String, List<String>) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    initialIsStudent: Boolean = true,
) {
    var isStudent by remember { mutableStateOf(initialIsStudent) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var regNo by remember { mutableStateOf("") }
    var selectedCollege by remember { mutableStateOf<EntityRef?>(null) }
    var selectedDepartment by remember { mutableStateOf<EntityRef?>(null) }
    var selectedSession by remember { mutableStateOf<EntityRef?>(null) }
    var teacherDepts by remember { mutableStateOf<Set<String>>(emptySet()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Create your account",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                // M3 Segmented Button: Student | Teacher (48dp height, pill shape)
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    SegmentedButton(
                        selected = isStudent,
                        onClick = { isStudent = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = "Student",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isStudent) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                    SegmentedButton(
                        selected = !isStudent,
                        onClick = { isStudent = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = "Teacher",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (!isStudent) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                }

                // Full Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name") },
                    placeholder = { Text(if (isStudent) "Arafat Rahman" else "Dr. Mahmudul Hasan") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                // Email
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Institutional email") },
                    placeholder = { Text(if (isStudent) "arafat.cse23@rc.edu.bd" else "mahmud.cse@rc.edu.bd") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                // Password with clear inline requirement
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                    )
                    Text(
                        text = "8–72 characters with at least 1 letter and 1 number",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                // College Selector Field (100+ Scale)
                var isCollegeSheetOpen by remember { mutableStateOf(false) }
                NoteKoiSelectorField(
                    label = "College",
                    selectedTitle = selectedCollege?.name,
                    placeholder = "Select College",
                    onClick = { isCollegeSheetOpen = true },
                )

                if (isCollegeSheetOpen) {
                    SearchableSingleSelectSheet(
                        title = "Select College",
                        groups = listOf(PickerGroup("Colleges", state.colleges.map { PickerOption(it.id, it.name) })),
                        selectedId = selectedCollege?.id,
                        onSelect = { opt ->
                            val col = EntityRef(opt.id, opt.title)
                            selectedCollege = col
                            selectedDepartment = null
                            selectedSession = null
                            teacherDepts = emptySet()
                            onCollegeSelected(opt.id)
                        },
                        onDismiss = { isCollegeSheetOpen = false },
                    )
                }

                // Student Form Details (Department, Session, RegNo)
                if (isStudent) {
                    var isDepartmentSheetOpen by remember { mutableStateOf(false) }
                    var isSessionSheetOpen by remember { mutableStateOf(false) }

                    NoteKoiSelectorField(
                        label = "Department",
                        selectedTitle = selectedDepartment?.name,
                        placeholder = if (selectedCollege == null) "Select College first" else "Select Department",
                        enabled = selectedCollege != null,
                        onClick = { isDepartmentSheetOpen = true },
                    )

                    if (isDepartmentSheetOpen && selectedCollege != null) {
                        SearchableSingleSelectSheet(
                            title = "Select Department",
                            groups = listOf(PickerGroup("Departments", state.departments.map { PickerOption(it.id, it.name) })),
                            selectedId = selectedDepartment?.id,
                            onSelect = { opt ->
                                val dept = EntityRef(opt.id, opt.title)
                                selectedDepartment = dept
                                selectedSession = null
                                onDepartmentSelected(opt.id)
                            },
                            onDismiss = { isDepartmentSheetOpen = false },
                        )
                    }

                    NoteKoiSelectorField(
                        label = "Session / Batch",
                        selectedTitle = selectedSession?.name,
                        placeholder = if (selectedDepartment == null) "Select Department first" else "Select Session / Batch",
                        enabled = selectedDepartment != null,
                        onClick = { isSessionSheetOpen = true },
                    )

                    if (isSessionSheetOpen && selectedDepartment != null) {
                        SearchableSingleSelectSheet(
                            title = "Select Session / Batch",
                            groups = listOf(PickerGroup("Sessions", state.sessions.map { PickerOption(it.id, it.name) })),
                            selectedId = selectedSession?.id,
                            onSelect = { opt ->
                                selectedSession = EntityRef(opt.id, opt.title)
                            },
                            onDismiss = { isSessionSheetOpen = false },
                        )
                    }

                    OutlinedTextField(
                        value = regNo,
                        onValueChange = { regNo = it },
                        label = { Text("Registration Number (RegNo)") },
                        placeholder = { Text("2303018") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        textStyle = NoteKoiMonoStyle.copy(fontSize = 14.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                    )
                } else {
                    // Teacher Form Details (Multi-select Departments 1–10)
                    var isTeacherDeptsSheetOpen by remember { mutableStateOf(false) }

                    val selectedDeptNames = teacherDepts.mapNotNull { deptId ->
                        state.departments.find { it.id == deptId }?.name
                    }

                    NoteKoiSelectorField(
                        label = "Departments (select 1–10)",
                        placeholder = if (selectedCollege == null) "Select College first" else "Select Departments",
                        selectedPills = selectedDeptNames,
                        enabled = selectedCollege != null,
                        onRemovePill = { name ->
                            val dept = state.departments.find { it.name == name }
                            if (dept != null) teacherDepts = teacherDepts - dept.id
                        },
                        onClick = { isTeacherDeptsSheetOpen = true },
                    )

                    if (isTeacherDeptsSheetOpen && selectedCollege != null) {
                        SearchableMultiSelectSheet(
                            title = "Select Departments (1–10)",
                            groups = listOf(PickerGroup("Departments", state.departments.map { PickerOption(it.id, it.name) })),
                            selectedIds = teacherDepts,
                            onSelectionChanged = { set ->
                                if (set.size <= 10) teacherDepts = set
                            },
                            onApply = { teacherDepts = it },
                            onDismiss = { isTeacherDeptsSheetOpen = false },
                        )
                    }
                }

                val canSubmit = !state.isLoading && name.isNotBlank() && email.isNotBlank() && password.isNotBlank() &&
                    selectedCollege != null &&
                    if (isStudent) selectedDepartment != null && selectedSession != null && regNo.isNotBlank()
                    else teacherDepts.isNotEmpty()

                Button(
                    onClick = {
                        if (isStudent) {
                            onSubmitStudent(name, email, password, selectedCollege!!.id, selectedDepartment!!.id, selectedSession!!.id, regNo)
                        } else {
                            onSubmitTeacher(name, email, password, selectedCollege!!.id, teacherDepts.toList())
                        }
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                ) {
                    Text(
                        text = if (state.isLoading) "Creating account..." else "Continue to email verification",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Footer below card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Already have an account? ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Sign in",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 3. Verify Email OTP Section (Crisp Paper Card)
 */
@Composable
fun VerifyOtpSection(
    state: AuthUiState,
    onVerify: (String, String) -> Unit,
    onResend: (String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by remember(state.pendingEmail) { mutableStateOf(state.pendingEmail) }
    var code by remember { mutableStateOf("") }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Verify your email",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                // Email Context Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Verification code sent",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = if (email.isNotBlank()) email else "your institutional email",
                                style = NoteKoiMonoStyle.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Editable email if user needs to correct address
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Account email") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                // 6-digit OTP Code Input with Monospace font and centered alignment
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it },
                    label = { Text("6-digit verification code") },
                    placeholder = { Text("123456") },
                    textStyle = NoteKoiMonoStyle.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        letterSpacing = 8.sp,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp),
                )

                Button(
                    onClick = { onVerify(email, code) },
                    enabled = !state.isLoading && code.length == 6,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                ) {
                    Text(
                        text = if (state.isLoading) "Verifying..." else "Verify email",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                OutlinedButton(
                    onClick = { onResend(email) },
                    enabled = !state.isLoading && state.retryAfterSeconds == 0,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = if (state.retryAfterSeconds > 0) "Resend code in ${state.retryAfterSeconds}s (max 3 / 15m)"
                        else "Resend code",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Footer below card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Back to Sign in",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 4. Forgot Password Section (Crisp Paper Card)
 */
@Composable
fun ForgotPasswordSection(
    state: AuthUiState,
    onSubmit: (String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by remember { mutableStateOf("") }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Forgot password?",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Enter your account email and we will send a 6-digit password reset code.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Account email") },
                    placeholder = { Text("name@college.edu.bd") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                Button(
                    onClick = { onSubmit(email) },
                    enabled = !state.isLoading && email.isNotBlank() && state.retryAfterSeconds == 0,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                ) {
                    Text(
                        text = if (state.retryAfterSeconds > 0) "Wait ${state.retryAfterSeconds}s"
                        else if (state.isLoading) "Sending..."
                        else "Send reset code",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Footer below card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Back to Sign in",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 5. Reset Password Section (Crisp Paper Card)
 */
@Composable
fun ResetPasswordSection(
    state: AuthUiState,
    onSubmit: (String, String, String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by remember(state.pendingEmail) { mutableStateOf(state.pendingEmail) }
    var code by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Reset password",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Enter the 6-digit code sent to your email along with your new password.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Account email") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it },
                    label = { Text("6-digit OTP code") },
                    placeholder = { Text("123456") },
                    textStyle = NoteKoiMonoStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New password") },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                    )
                    Text(
                        text = "8–72 characters with at least 1 letter and 1 number",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                Button(
                    onClick = { onSubmit(email, code, newPass) },
                    enabled = !state.isLoading && code.length == 6 && newPass.isNotBlank(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                ) {
                    Text(
                        text = if (state.isLoading) "Updating..." else "Save new password",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Footer below card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Back to Sign in",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * Full-screen Profile Resubmission Dialog for REJECTED users
 */
@Composable
fun ResubmitProfileDialog(
    user: MeResponse,
    onDismiss: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.step != AuthStep.LOGIN) {
        viewModel.setStep(AuthStep.LOGIN)
    }
    var regNo by remember { mutableStateOf(user.profile?.regNo.orEmpty()) }
    var selectedCollege by remember { mutableStateOf(user.profile?.college) }
    var selectedDepartment by remember { mutableStateOf(user.profile?.department) }
    var selectedSession by remember { mutableStateOf(user.profile?.session) }
    var selectedDepartmentIds by remember {
        mutableStateOf(user.profile?.departments?.map { it.id }?.toSet() ?: emptySet())
    }

    LaunchedEffect(Unit) {
        viewModel.loadColleges()
        val prof = user.profile
        prof?.college?.id?.let { colId ->
            viewModel.loadDepartments(colId)
            prof.department?.id?.let { deptId ->
                viewModel.loadSessions(deptId)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ResubmitProfileContent(
            user = user,
            state = state,
            regNo = regNo,
            onRegNoChange = { regNo = it },
            selectedCollege = selectedCollege,
            onCollegeChange = { selectedCollege = it },
            selectedDepartment = selectedDepartment,
            onDepartmentChange = { selectedDepartment = it },
            selectedSession = selectedSession,
            onSessionChange = { selectedSession = it },
            selectedDepartmentIds = selectedDepartmentIds,
            onSetDepartmentIds = { selectedDepartmentIds = it },
            onCollegeSelected = { colId -> viewModel.loadDepartments(colId) },
            onDepartmentSelected = { deptId -> viewModel.loadSessions(deptId) },
            onSubmit = {
                viewModel.resubmitProfile(
                    regNo = if (user.type == UserType.STUDENT) regNo else null,
                    collegeId = selectedCollege?.id ?: user.profile?.college?.id,
                    departmentId = selectedDepartment?.id ?: user.profile?.department?.id,
                    sessionId = selectedSession?.id ?: user.profile?.session?.id,
                    departmentIds = if (user.type == UserType.TEACHER) selectedDepartmentIds.toList() else null,
                    onDone = onDismiss,
                )
            },
            onClose = onDismiss,
        )
    }
}

@Composable
fun ResubmitProfileContent(
    user: MeResponse,
    state: AuthUiState,
    regNo: String,
    onRegNoChange: (String) -> Unit,
    selectedCollege: EntityRef?,
    onCollegeChange: (EntityRef) -> Unit,
    selectedDepartment: EntityRef?,
    onDepartmentChange: (EntityRef) -> Unit,
    selectedSession: EntityRef?,
    onSessionChange: (EntityRef) -> Unit,
    selectedDepartmentIds: Set<String>,
    onSetDepartmentIds: (Set<String>) -> Unit,
    onCollegeSelected: (String) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTeacher = user.type == UserType.TEACHER
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                    Text(
                        text = "Resubmit profile",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Button(
                        onClick = onSubmit,
                        enabled = !isLoading && (isTeacher || regNo.isNotBlank()),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                    ) {
                        Text(
                            text = if (isLoading) "Submitting..." else "Submit for verification",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Prominent Rejection Error Banner
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Rejection note",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = user.profile?.rejectedReason
                                ?: if (isTeacher) "Selected departments did not match faculty roster." else "RegNo did not match batch records. Please update and resubmit.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            lineHeight = 20.sp,
                        )
                    }
                }
            }

            // College Field (100+ Scale)
            var isCollegeSheetOpen by remember { mutableStateOf(false) }
            NoteKoiSelectorField(
                label = "College",
                selectedTitle = selectedCollege?.name ?: user.profile?.college?.name,
                placeholder = "Select College",
                onClick = { isCollegeSheetOpen = true },
            )

            if (isCollegeSheetOpen) {
                SearchableSingleSelectSheet(
                    title = "Select College",
                    groups = listOf(PickerGroup("Colleges", state.colleges.map { PickerOption(it.id, it.name) })),
                    selectedId = selectedCollege?.id ?: user.profile?.college?.id,
                    onSelect = { opt ->
                        val col = EntityRef(opt.id, opt.title)
                        onCollegeChange(col)
                        onCollegeSelected(opt.id)
                    },
                    onDismiss = { isCollegeSheetOpen = false },
                )
            }

            if (isTeacher) {
                // Teacher: Departments (select 1–10)
                var isTeacherDeptsSheetOpen by remember { mutableStateOf(false) }

                val selectedDeptNames = selectedDepartmentIds.mapNotNull { deptId ->
                    state.departments.find { it.id == deptId }?.name ?: user.profile?.departments?.find { it.id == deptId }?.name
                }

                NoteKoiSelectorField(
                    label = "Departments (select 1–10)",
                    placeholder = "Select Departments",
                    selectedPills = selectedDeptNames,
                    onRemovePill = { name ->
                        val deptId = state.departments.find { it.name == name }?.id
                            ?: user.profile?.departments?.find { it.name == name }?.id
                        if (deptId != null) onSetDepartmentIds(selectedDepartmentIds - deptId)
                    },
                    onClick = { isTeacherDeptsSheetOpen = true },
                )

                if (isTeacherDeptsSheetOpen) {
                    SearchableMultiSelectSheet(
                        title = "Select Departments (1–10)",
                        groups = listOf(PickerGroup("Departments", state.departments.map { PickerOption(it.id, it.name) })),
                        selectedIds = selectedDepartmentIds,
                        onSelectionChanged = { set ->
                            if (set.size <= 10) onSetDepartmentIds(set)
                        },
                        onApply = { onSetDepartmentIds(it) },
                        onDismiss = { isTeacherDeptsSheetOpen = false },
                    )
                }
            } else {
                // Student: Department & Session + RegNo
                var isDepartmentSheetOpen by remember { mutableStateOf(false) }
                var isSessionSheetOpen by remember { mutableStateOf(false) }

                NoteKoiSelectorField(
                    label = "Department",
                    selectedTitle = selectedDepartment?.name ?: user.profile?.department?.name,
                    placeholder = "Select Department",
                    onClick = { isDepartmentSheetOpen = true },
                )

                if (isDepartmentSheetOpen) {
                    SearchableSingleSelectSheet(
                        title = "Select Department",
                        groups = listOf(PickerGroup("Departments", state.departments.map { PickerOption(it.id, it.name) })),
                        selectedId = selectedDepartment?.id ?: user.profile?.department?.id,
                        onSelect = { opt ->
                            val dept = EntityRef(opt.id, opt.title)
                            onDepartmentChange(dept)
                            onDepartmentSelected(opt.id)
                        },
                        onDismiss = { isDepartmentSheetOpen = false },
                    )
                }

                NoteKoiSelectorField(
                    label = "Session / Batch",
                    selectedTitle = selectedSession?.name ?: user.profile?.session?.name,
                    placeholder = "Select Session / Batch",
                    onClick = { isSessionSheetOpen = true },
                )

                if (isSessionSheetOpen) {
                    SearchableSingleSelectSheet(
                        title = "Select Session / Batch",
                        groups = listOf(PickerGroup("Sessions", state.sessions.map { PickerOption(it.id, it.name) })),
                        selectedId = selectedSession?.id ?: user.profile?.session?.id,
                        onSelect = { opt ->
                            val sess = EntityRef(opt.id, opt.title)
                            onSessionChange(sess)
                        },
                        onDismiss = { isSessionSheetOpen = false },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Registration number (RegNo) *",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = regNo,
                        onValueChange = onRegNoChange,
                        placeholder = { Text("e.g. 2023831001") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        textStyle = NoteKoiMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp),
                    )
                }
            }
        }
    }
}

// =============================================================================
// ANDROID STUDIO PREVIEWS
// =============================================================================

@Preview(
    name = "Login Screen - Warm Paper (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun LoginScreenLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        AuthContent(
            state = AuthUiState(step = AuthStep.LOGIN),
            onContinueAsGuest = {},
            onLogin = { _, _ -> },
            onForgot = {},
            onRegister = {},
            onCollegeSelected = {},
            onDepartmentSelected = {},
            onSubmitStudent = { _, _, _, _, _, _, _ -> },
            onSubmitTeacher = { _, _, _, _, _ -> },
            onVerifyOtp = { _, _ -> },
            onResendOtp = {},
            onForgotPassword = {},
            onResetPassword = { _, _, _ -> },
            onBackToLogin = {},
        )
    }
}

@Preview(
    name = "Login Screen - Pine Charcoal (Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun LoginScreenDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        AuthContent(
            state = AuthUiState(
                step = AuthStep.LOGIN,
                retryAfterSeconds = 42,
            ),
            onContinueAsGuest = {},
            onLogin = { _, _ -> },
            onForgot = {},
            onRegister = {},
            onCollegeSelected = {},
            onDepartmentSelected = {},
            onSubmitStudent = { _, _, _, _, _, _, _ -> },
            onSubmitTeacher = { _, _, _, _, _ -> },
            onVerifyOtp = { _, _ -> },
            onResendOtp = {},
            onForgotPassword = {},
            onResetPassword = { _, _, _ -> },
            onBackToLogin = {},
        )
    }
}

@Preview(
    name = "Register Screen - Student Tab (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun RegisterScreenStudentPreview() {
    NoteKoiTheme(darkTheme = false) {
        AuthContent(
            state = AuthUiState(
                step = AuthStep.REGISTER,
                colleges = listOf(
                    EntityRef("col1", "Rajshahi College"),
                    EntityRef("col2", "Dhaka College"),
                ),
                departments = listOf(
                    EntityRef("dept1", "CSE"),
                    EntityRef("dept2", "Physics"),
                    EntityRef("dept3", "Mathematics"),
                ),
                sessions = listOf(
                    EntityRef("sess1", "2023-24"),
                    EntityRef("sess2", "2022-23"),
                ),
            ),
            onContinueAsGuest = {},
            onLogin = { _, _ -> },
            onForgot = {},
            onRegister = {},
            onCollegeSelected = {},
            onDepartmentSelected = {},
            onSubmitStudent = { _, _, _, _, _, _, _ -> },
            onSubmitTeacher = { _, _, _, _, _ -> },
            onVerifyOtp = { _, _ -> },
            onResendOtp = {},
            onForgotPassword = {},
            onResetPassword = { _, _, _ -> },
            onBackToLogin = {},
        )
    }
}

@Preview(
    name = "Register Screen - Teacher Tab (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun RegisterScreenTeacherPreview() {
    NoteKoiTheme(darkTheme = false) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp),
            ) {
                RegisterSection(
                    state = AuthUiState(
                        step = AuthStep.REGISTER,
                        colleges = listOf(EntityRef("col1", "Rajshahi College")),
                        departments = listOf(
                            EntityRef("dept1", "CSE"),
                            EntityRef("dept2", "ICT"),
                            EntityRef("dept3", "Mathematics"),
                            EntityRef("dept4", "Physics"),
                        ),
                    ),
                    onCollegeSelected = {},
                    onDepartmentSelected = {},
                    onSubmitStudent = { _, _, _, _, _, _, _ -> },
                    onSubmitTeacher = { _, _, _, _, _ -> },
                    onBackToLogin = {},
                    initialIsStudent = false,
                )
            }
        }
    }
}

@Preview(
    name = "Verify Email OTP Screen (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun VerifyEmailOtpScreenPreview() {
    NoteKoiTheme(darkTheme = false) {
        AuthContent(
            state = AuthUiState(
                step = AuthStep.VERIFY_OTP,
                pendingEmail = "arafat.cse23@rc.edu.bd",
                retryAfterSeconds = 18,
            ),
            onContinueAsGuest = {},
            onLogin = { _, _ -> },
            onForgot = {},
            onRegister = {},
            onCollegeSelected = {},
            onDepartmentSelected = {},
            onSubmitStudent = { _, _, _, _, _, _, _ -> },
            onSubmitTeacher = { _, _, _, _, _ -> },
            onVerifyOtp = { _, _ -> },
            onResendOtp = {},
            onForgotPassword = {},
            onResetPassword = { _, _, _ -> },
            onBackToLogin = {},
        )
    }
}
