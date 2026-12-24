package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.BunchFormatting
import com.example.data.BunchSeedData
import com.example.data.OnboardingStep
import com.example.data.SheetAction
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchIcons
import com.example.ui.components.BunchKittyMascot
import com.example.ui.components.BunchWordmarkText
import com.example.ui.theme.BricolageGrotesque
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

@Composable
fun SplashScreen(
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    var catVisible by remember { mutableStateOf(false) }
    var wordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        catVisible = true
        delay(200)
        wordVisible = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onSkip() }
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedVisibility(
                visible = catVisible,
                enter = fadeIn(tween(500)) + scaleIn(initialScale = 0.94f, animationSpec = tween(500)),
            ) {
                BunchKittyMascot(
                    modifier = Modifier
                        .width(210.dp)
                        .height(150.dp),
                    animateWhiskers = true,
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
            AnimatedVisibility(
                visible = wordVisible,
                enter = fadeIn(tween(400)) + scaleIn(initialScale = 0.94f, animationSpec = tween(400)),
            ) {
                BunchWordmarkText(
                    tint = colors.ink,
                    modifier = Modifier
                        .width(210.dp)
                        .height(60.dp),
                )
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current

    // Local transient form inputs keyed by step
    var loginPassword by remember(state.onboardingStep) { mutableStateOf("") }
    var forgotCode by remember(state.onboardingStep) { mutableStateOf("") }
    var forgotPw by remember(state.onboardingStep) { mutableStateOf("") }
    var forgotPwConfirm by remember(state.onboardingStep) { mutableStateOf("") }
    var acctPw by remember(state.onboardingStep) { mutableStateOf("") }
    var acctPwConfirm by remember(state.onboardingStep) { mutableStateOf("") }
    var agreedTerms by remember(state.onboardingStep) { mutableStateOf(false) }
    var copiedCode by remember(state.onboardingRecoveryCode) { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.updateOnboardingDraft(photoUri = uri.toString())
        }
    }

    val step = state.onboardingStep
    val showBack = step != OnboardingStep.WELCOME && step != OnboardingStep.CODE
    val showDots = step.dot > 0

    BackHandler(enabled = state.showTermsOverlay || showBack) {
        if (state.showTermsOverlay) vm.setTermsVisible(false)
        else vm.onboardingBack()
    }

    val primaryButtonLabel = when (step) {
        OnboardingStep.WELCOME -> "Continue"
        OnboardingStep.PHONE -> "Next"
        OnboardingStep.LOGIN -> "Log in"
        OnboardingStep.FORGOT -> "Reset password"
        OnboardingStep.ACCOUNT -> "Next"
        OnboardingStep.PROFILE -> "Create account"
        OnboardingStep.CODE -> "I’ve saved it"
    }

    val onPrimaryClick: () -> Unit = {
        when (step) {
            OnboardingStep.WELCOME -> vm.onboardingGo(OnboardingStep.PHONE)
            OnboardingStep.PHONE -> vm.submitPhone(state.onboardingCountryIso, state.onboardingPhoneDigits)
            OnboardingStep.LOGIN -> vm.submitLogin(loginPassword)
            OnboardingStep.FORGOT -> vm.submitForgotPassword(forgotCode, forgotPw, forgotPwConfirm)
            OnboardingStep.ACCOUNT -> vm.submitCreateAccountStep(
                state.onboardingFirst,
                state.onboardingLast,
                state.onboardingUname,
                acctPw,
                acctPwConfirm,
            )
            OnboardingStep.PROFILE -> vm.submitProfileStep(state.onboardingDob, state.onboardingBio, agreedTerms)
            OnboardingStep.CODE -> vm.finishRecoveryCodeStep()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            // Top bar with circular back button and 3 pill dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(if (showBack) 1f else 0f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (showBack) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.fill)
                                .clickable { vm.onboardingBack() }
                                .testTag("onboarding_back"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = BunchIcons.ArrowLeftLine,
                                contentDescription = "Back",
                                tint = colors.ink,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.alpha(if (showDots) 1f else 0f),
                ) {
                    for (i in 1..3) {
                        val active = i == step.dot
                        val dotW by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            animationSpec = tween(300),
                            label = "dot_w_$i",
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(if (active) colors.hot else colors.fill),
                        )
                    }
                }

                Spacer(modifier = Modifier.size(48.dp))
            }

            // Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (state.onboardingDir >= 0) 1 else -1
                        val specInt = tween<androidx.compose.ui.unit.IntOffset>(
                            durationMillis = 360,
                            easing = CubicBezierEasing(0.3f, 0.8f, 0.25f, 1f),
                        )
                        val specFloat = tween<Float>(360)
                        (slideInHorizontally(specInt) { it * dir } + fadeIn(specFloat)) togetherWith
                            (slideOutHorizontally(specInt) { (-it * 0.3f * dir).toInt() } + fadeOut(specFloat))
                    },
                    label = "onboarding_stage",
                ) { activeStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        horizontalAlignment = if (activeStep == OnboardingStep.WELCOME) Alignment.CenterHorizontally else Alignment.Start,
                        verticalArrangement = if (activeStep == OnboardingStep.WELCOME) Arrangement.Center else Arrangement.Top,
                    ) {
                        when (activeStep) {
                            OnboardingStep.WELCOME -> {
                                BunchKittyMascot(
                                    modifier = Modifier
                                        .width(180.dp)
                                        .height(128.dp),
                                    animateWhiskers = true,
                                )
                                Spacer(modifier = Modifier.height(28.dp))
                                Text(
                                    text = "Welcome to Bunch",
                                    color = colors.ink,
                                    fontFamily = BricolageGrotesque,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 23.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Chats and plans, all in one place.",
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 14.5.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            OnboardingStep.PHONE -> {
                                val country = BunchSeedData.countries.firstOrNull { it.iso == state.onboardingCountryIso }
                                    ?: BunchSeedData.countries.first()
                                OnboardingHeading("Log in or sign up", "Enter your number to get started.")
                                Spacer(modifier = Modifier.height(20.dp))
                                OnboardingFieldCard(label = "Country") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 32.dp)
                                            .clickable {
                                                vm.openActionSheet(
                                                    title = "Select country",
                                                    actions = BunchSeedData.countries.map { c ->
                                                        SheetAction("${c.name} (+${c.dial})") {
                                                            vm.updateOnboardingDraft(countryIso = c.iso)
                                                        }
                                                    },
                                                )
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${country.name} (+${country.dial})",
                                            color = colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontSize = 16.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = BunchIcons.RightLine,
                                            contentDescription = null,
                                            tint = colors.soft,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingTextField(
                                    label = "Phone number",
                                    value = state.onboardingPhoneDigits,
                                    onValueChange = { vm.updateOnboardingDraft(phoneDigits = it) },
                                    keyboardType = KeyboardType.Phone,
                                    testTag = "onboarding_phone_input",
                                )
                            }

                            OnboardingStep.LOGIN -> {
                                OnboardingHeading("Welcome back", state.onboardingFullPhone)
                                Spacer(modifier = Modifier.height(20.dp))
                                OnboardingPasswordField(
                                    label = "Password",
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it },
                                    testTag = "onboarding_login_password",
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { vm.onboardingGo(OnboardingStep.FORGOT) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Forgot password?",
                                        color = colors.hot,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.8.sp,
                                        textDecoration = TextDecoration.Underline,
                                    )
                                }
                            }

                            OnboardingStep.FORGOT -> {
                                OnboardingHeading("Reset password", "Enter the recovery code you saved at sign up.")
                                Spacer(modifier = Modifier.height(20.dp))
                                OnboardingTextField(
                                    label = "Recovery code",
                                    value = forgotCode,
                                    onValueChange = { forgotCode = it },
                                    capitalization = KeyboardCapitalization.Characters,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingPasswordField(
                                    label = "New password",
                                    value = forgotPw,
                                    onValueChange = { forgotPw = it },
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingPasswordField(
                                    label = "Confirm password",
                                    value = forgotPwConfirm,
                                    onValueChange = { forgotPwConfirm = it },
                                )
                            }

                            OnboardingStep.ACCOUNT -> {
                                OnboardingHeading("Create your account", "This is how friends will find you.")
                                Spacer(modifier = Modifier.height(20.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OnboardingTextField(
                                        label = "First name",
                                        value = state.onboardingFirst,
                                        onValueChange = { if (it.length <= 30) vm.updateOnboardingDraft(first = it) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "onboarding_first_name",
                                    )
                                    OnboardingTextField(
                                        label = "Last name",
                                        value = state.onboardingLast,
                                        onValueChange = { if (it.length <= 30) vm.updateOnboardingDraft(last = it) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "onboarding_last_name",
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingTextField(
                                    label = "Username",
                                    value = state.onboardingUname,
                                    onValueChange = { if (it.length <= 20) vm.updateOnboardingDraft(uname = it) },
                                    testTag = "onboarding_username",
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingPasswordField(
                                    label = "Password, 8 or more characters",
                                    value = acctPw,
                                    onValueChange = { acctPw = it },
                                    testTag = "onboarding_password",
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingPasswordField(
                                    label = "Confirm password",
                                    value = acctPwConfirm,
                                    onValueChange = { acctPwConfirm = it },
                                    testTag = "onboarding_password_confirm",
                                )
                            }

                            OnboardingStep.PROFILE -> {
                                OnboardingHeading("Make it yours", "Photo and bio are optional.")
                                Spacer(modifier = Modifier.height(18.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(colors.fill)
                                        .clickable {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!state.onboardingPhotoUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = state.onboardingPhotoUri,
                                            contentDescription = "Profile photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = "Add photo",
                                            color = colors.hot,
                                            fontFamily = HankenGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.8.sp,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                OnboardingFieldCard(label = "Date of birth") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 30.dp)
                                            .clickable {
                                                val maxCal = Calendar.getInstance().apply {
                                                    add(Calendar.YEAR, -13)
                                                }
                                                val initYear = state.onboardingDob.take(4).toIntOrNull() ?: maxCal.get(Calendar.YEAR) - 5
                                                val initMonth = (state.onboardingDob.drop(5).take(2).toIntOrNull() ?: 6) - 1
                                                val initDay = state.onboardingDob.drop(8).take(2).toIntOrNull() ?: 15
                                                DatePickerDialog(
                                                    context,
                                                    { _, y, m, d ->
                                                        val formatted = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                                        vm.updateOnboardingDraft(dob = formatted)
                                                    },
                                                    initYear,
                                                    initMonth,
                                                    initDay,
                                                ).apply {
                                                    datePicker.maxDate = maxCal.timeInMillis
                                                }.show()
                                            }
                                            .testTag("onboarding_dob"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = state.onboardingDob.ifBlank { "Select date" },
                                            color = if (state.onboardingDob.isBlank()) colors.soft else colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontSize = 16.sp,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OnboardingTextField(
                                    label = "Bio",
                                    value = state.onboardingBio,
                                    onValueChange = { if (it.length <= 140) vm.updateOnboardingDraft(bio = it) },
                                    singleLine = false,
                                    minLines = 2,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Checkbox(
                                        checked = agreedTerms,
                                        onCheckedChange = { agreedTerms = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.hot,
                                            uncheckedColor = colors.soft,
                                        ),
                                        modifier = Modifier.testTag("onboarding_terms_check"),
                                    )
                                    Text(
                                        text = "I agree to the ",
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontSize = 13.8.sp,
                                    )
                                    Text(
                                        text = "Terms and Conditions",
                                        color = colors.hot,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.8.sp,
                                        textDecoration = TextDecoration.Underline,
                                        modifier = Modifier.clickable { vm.setTermsVisible(true) },
                                    )
                                }
                            }

                            OnboardingStep.CODE -> {
                                val formatted = BunchFormatting.formatRecoveryCode(state.onboardingRecoveryCode)
                                OnboardingHeading(
                                    "Save your recovery code",
                                    "You need it if you forget your password. It won’t be shown again.",
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.fill)
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = formatted,
                                        color = colors.ink,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 25.sp,
                                        letterSpacing = 2.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            vm.copyToClipboard(formatted, "Copied")
                                            copiedCode = true
                                        }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (copiedCode) "Copied" else "Copy code",
                                        color = colors.hot,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        textDecoration = TextDecoration.Underline,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }

            // Footer with error & pill primary button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.onboardingError,
                    color = colors.danger,
                    fontFamily = HankenGrotesk,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 22.dp)
                        .padding(bottom = 6.dp),
                )
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(150), label = "onb_go")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(colors.hot)
                        .clickable(interactionSource = interaction, indication = null) { onPrimaryClick() }
                        .testTag("onboarding_primary_btn"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = primaryButtonLabel,
                        color = colors.bg,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        }

        // Terms and Conditions overlay
        AnimatedVisibility(
            visible = state.showTermsOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }, animationSpec = tween(300)) + fadeIn(tween(250)),
            exit = slideOutVertically(targetOffsetY = { it / 8 }, animationSpec = tween(250)) + fadeOut(tween(200)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Terms and Conditions",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                    IconButton(onClick = { vm.setTermsVisible(false) }) {
                        Icon(
                            imageVector = BunchIcons.CloseLine,
                            contentDescription = "Close",
                            tint = colors.ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    TermsLegalContent()
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeading(title: String, subtitle: String) {
    val colors = BunchTheme.colors
    Text(
        text = title,
        color = colors.ink,
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 23.sp,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        color = colors.soft,
        fontFamily = HankenGrotesk,
        fontSize = 14.5.sp,
    )
}

@Composable
private fun OnboardingFieldCard(
    label: String,
    focused: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = BunchTheme.colors
    val bg = if (focused) {
        androidx.compose.ui.graphics.lerp(colors.fill, colors.hot, 0.16f)
    } else {
        colors.fill
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (focused) colors.hot else colors.soft,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
        )
        Spacer(modifier = Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun OnboardingTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    testTag: String? = null,
) {
    val colors = BunchTheme.colors
    var focused by remember { mutableStateOf(false) }
    OnboardingFieldCard(label = label, focused = focused, modifier = modifier) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            cursorBrush = SolidColor(colors.hot),
            textStyle = TextStyle(
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 16.sp,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = capitalization,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp)
                .onFocusChanged { focused = it.isFocused }
                .let { if (testTag != null) it.testTag(testTag) else it },
        )
    }
}

@Composable
private fun OnboardingPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String? = null,
) {
    val colors = BunchTheme.colors
    var focused by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    OnboardingFieldCard(label = label, focused = focused) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(colors.hot),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                textStyle = TextStyle(
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontSize = 16.sp,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 28.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .let { if (testTag != null) it.testTag(testTag) else it },
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { visible = !visible }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (visible) "Hide" else "Show",
                    color = colors.hot,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
            }
        }
    }
}

@Composable
fun TermsLegalContent() {
    val colors = BunchTheme.colors
    val sections = remember {
        listOf(
            "1. Using Bunch" to "You must be at least 13. If you are under 18, use Bunch only with permission from a parent or guardian.",
            "2. Your account" to "Give accurate details, keep your password private and tell us if someone else uses your account. You are responsible for what happens on it.",
            "3. Acceptable use" to "Do not harass, threaten or impersonate anyone, send spam or malware, share illegal or harmful content, or try to break or misuse the app.",
            "4. Your content" to "What you send stays yours. You allow Bunch to store and display it only as needed to run the app. Share only what you have the right to share.",
            "5. Privacy" to "Bunch uses your phone number, name, username, date of birth, password (kept in scrambled form), photo and bio to run your account. In this version they are saved only on your device. We do not sell them. You can delete your account in Settings.",
            "6. Suspension and ending" to "You may stop using Bunch at any time. Accounts that break these terms may be restricted or removed.",
            "7. No warranty" to "Bunch is provided as it is. It may change, have errors or be unavailable. To the extent the law allows, we are not liable for indirect loss.",
            "8. Changes and contact" to "We may update these terms and will show the new date. Questions go to Contact us in the app.",
        )
    }
    Text(
        text = "Last updated 24 December 2026. By using Bunch you agree to these terms.",
        color = colors.ink,
        fontFamily = HankenGrotesk,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    )
    sections.forEach { (heading, body) ->
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = heading,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontSize = 14.sp,
            lineHeight = 22.sp,
        )
    }
}
