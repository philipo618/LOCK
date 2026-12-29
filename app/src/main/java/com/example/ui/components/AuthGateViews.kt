package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AuthVerificationResult
import com.example.data.model.UnlockMethod
import com.example.ui.theme.PdCrimson
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Unified container hosting PIN, Password, or 9-dot Pattern authentication over blurred wallpaper.
 */
@Composable
fun AuthGateOverlay(
    method: UnlockMethod,
    pinLength: Int,
    accentColor: Color,
    hapticsEnabled: Boolean,
    isEnrollmentMode: Boolean = false,
    enrollmentStepLabel: String? = null,
    lockoutSecondsInitial: Long = 0L,
    onVerify: (CharArray) -> AuthVerificationResult,
    onSuccess: () -> Unit,
    onEnrollComplete: ((CharArray) -> Unit)? = null,
    onEmergencyClick: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember(lockoutSecondsInitial) { mutableLongStateOf(lockoutSecondsInitial) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            lockoutSeconds = (lockoutSeconds - 1L).coerceAtLeast(0L)
        }
    }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            val sequence = listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f)
            for (v in sequence) {
                shakeOffset.animateTo(v, tween(38))
            }
        }
    }

    val handleSubmit: (CharArray) -> Boolean = { chars ->
        if (isEnrollmentMode && onEnrollComplete != null) {
            errorMessage = null
            onEnrollComplete(chars)
            true
        } else {
            when (val res = onVerify(chars)) {
                AuthVerificationResult.Success -> {
                    errorMessage = null
                    onSuccess()
                    true
                }
                AuthVerificationResult.NotConfigured -> {
                    errorMessage = null
                    onSuccess()
                    true
                }
                is AuthVerificationResult.Failed -> {
                    errorMessage = "Incorrect. ${res.remainingAttempts} attempts left."
                    shakeTrigger++
                    false
                }
                is AuthVerificationResult.LockedOut -> {
                    lockoutSeconds = res.secondsRemaining
                    errorMessage = "Locked. Wait ${res.secondsRemaining}s."
                    shakeTrigger++
                    false
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Authentication gate",
                tint = PureWhite.copy(alpha = 0.92f),
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))

            val titleText = when {
                enrollmentStepLabel != null -> enrollmentStepLabel
                method == UnlockMethod.PIN -> stringResource(R.string.auth_enter_pin)
                method == UnlockMethod.PASSWORD -> stringResource(R.string.auth_enter_password)
                else -> stringResource(R.string.auth_draw_pattern)
            }
            val subtitleText = when {
                lockoutSeconds > 0L -> stringResource(R.string.auth_locked_out, lockoutSeconds)
                errorMessage != null -> errorMessage ?: ""
                method == UnlockMethod.PIN -> stringResource(R.string.auth_pin_subtitle)
                method == UnlockMethod.PASSWORD -> stringResource(R.string.auth_password_subtitle)
                else -> stringResource(R.string.auth_pattern_subtitle)
            }

            Text(
                text = titleText,
                color = PureWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitleText,
                color = if (errorMessage != null || lockoutSeconds > 0L) PdCrimson else PureWhite.copy(alpha = 0.72f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
            )

            Spacer(modifier = Modifier.height(22.dp))

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when (method) {
                    UnlockMethod.PIN -> PinKeypadView(
                        pinLength = pinLength,
                        accentColor = accentColor,
                        hapticsEnabled = hapticsEnabled,
                        enabled = lockoutSeconds == 0L,
                        onSubmit = handleSubmit,
                    )
                    UnlockMethod.PASSWORD -> PasswordAuthView(
                        accentColor = accentColor,
                        enabled = lockoutSeconds == 0L,
                        onSubmit = handleSubmit,
                    )
                    UnlockMethod.PATTERN -> PatternAuthView(
                        accentColor = accentColor,
                        hapticsEnabled = hapticsEnabled,
                        enabled = lockoutSeconds == 0L,
                        onSubmit = handleSubmit,
                        onTooShort = {
                            errorMessage = "Connect at least 4 dots."
                            shakeTrigger++
                        }
                    )
                    UnlockMethod.SWIPE_ONLY -> Unit
                }
            }

            // Footer links (Emergency + Back)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onEmergencyClick != null && !isEnrollmentMode) {
                    TextButton(
                        onClick = onEmergencyClick,
                        modifier = Modifier.testTag("auth_emergency_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_emergency),
                            color = PureWhite.copy(alpha = 0.80f),
                            fontSize = 14.sp,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(64.dp))
                }

                TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("auth_back_button"),
                ) {
                    Text(
                        text = stringResource(R.string.auth_back),
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeypadView(
    pinLength: Int,
    accentColor: Color,
    hapticsEnabled: Boolean,
    enabled: Boolean,
    onSubmit: (CharArray) -> Boolean,
) {
    val view = LocalView.current
    var entered by remember { mutableStateOf("") }
    val subLabels = mapOf(
        "1" to "", "2" to "ABC", "3" to "DEF",
        "4" to "GHI", "5" to "JKL", "6" to "MNO",
        "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
        "0" to ""
    )

    val triggerDigit: (String) -> Unit = { digit ->
        if (enabled && entered.length < pinLength) {
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val next = entered + digit
            entered = next
            if (next.length == pinLength) {
                val ok = onSubmit(next.toCharArray())
                if (!ok) {
                    entered = ""
                } else {
                    entered = ""
                }
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // PIN Dot indicators
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(pinLength) { idx ->
                val filled = idx < entered.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) accentColor else Color.Transparent)
                        .border(1.8.dp, if (filled) accentColor else PureWhite.copy(alpha = 0.72f), CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
        )
        rows.forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                rowDigits.forEach { digit ->
                    KeypadCircleButton(
                        digit = digit,
                        subLabel = subLabels[digit] ?: "",
                        enabled = enabled,
                        onClick = { triggerDigit(digit) },
                        testTag = "pin_key_$digit",
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Delete
            Surface(
                shape = CircleShape,
                color = PureWhite.copy(alpha = 0.12f),
                modifier = Modifier
                    .size(72.dp)
                    .testTag("pin_key_delete"),
            ) {
                IconButton(
                    onClick = {
                        if (entered.isNotEmpty()) {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            entered = entered.dropLast(1)
                        }
                    },
                    enabled = enabled && entered.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Delete digit",
                        tint = PureWhite.copy(alpha = if (entered.isNotEmpty()) 0.95f else 0.4f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            KeypadCircleButton(
                digit = "0",
                subLabel = "",
                enabled = enabled,
                onClick = { triggerDigit("0") },
                testTag = "pin_key_0",
            )

            // Confirm
            Surface(
                shape = CircleShape,
                color = if (entered.length >= 4) accentColor else PureWhite.copy(alpha = 0.12f),
                modifier = Modifier
                    .size(72.dp)
                    .testTag("pin_key_confirm"),
            ) {
                IconButton(
                    onClick = {
                        if (entered.isNotEmpty()) {
                            val ok = onSubmit(entered.toCharArray())
                            if (!ok) entered = ""
                        }
                    },
                    enabled = enabled && entered.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Confirm PIN",
                        tint = PureWhite,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadCircleButton(
    digit: String,
    subLabel: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = PureWhite.copy(alpha = 0.16f),
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(1.dp, PureWhite.copy(alpha = 0.14f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(
                text = digit,
                color = PureWhite,
                fontSize = 27.sp,
                fontWeight = FontWeight.Medium,
            )
            if (subLabel.isNotEmpty()) {
                Text(
                    text = subLabel,
                    color = PureWhite.copy(alpha = 0.65f),
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                )
            }
        }
    }
}

@Composable
private fun PasswordAuthView(
    accentColor: Color,
    enabled: Boolean,
    onSubmit: (CharArray) -> Boolean,
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    val submitAction = {
        if (password.isNotEmpty()) {
            val ok = onSubmit(password.toCharArray())
            if (!ok) password = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = password,
            onValueChange = { if (it.length <= 64) password = it },
            singleLine = true,
            enabled = enabled,
            placeholder = { Text("Enter password", color = SlateTextMuted) },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submitAction() }),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (visible) "Hide password" else "Show password",
                        tint = PureWhite.copy(alpha = 0.85f),
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PureWhite,
                unfocusedTextColor = PureWhite,
                focusedContainerColor = PureWhite.copy(alpha = 0.14f),
                unfocusedContainerColor = PureWhite.copy(alpha = 0.10f),
                focusedBorderColor = accentColor,
                unfocusedBorderColor = PureWhite.copy(alpha = 0.30f),
                cursorColor = accentColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("password_input_field"),
        )

        Button(
            onClick = submitAction,
            enabled = enabled && password.length >= 4,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("password_submit_button"),
        ) {
            Text("Continue", color = PureWhite, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PatternAuthView(
    accentColor: Color,
    hapticsEnabled: Boolean,
    enabled: Boolean,
    onSubmit: (CharArray) -> Boolean,
    onTooShort: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val selectedDots = remember { mutableStateListOf<Int>() }
    var currentFinger by remember { mutableStateOf<Offset?>(null) }
    var errorFlash by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(20.dp)
            .testTag("pattern_grid_canvas")
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        selectedDots.clear()
                        errorFlash = false
                        currentFinger = start
                        val hit = hitTestDot(start, size.width.toFloat(), size.height.toFloat())
                        if (hit != null) {
                            selectedDots.add(hit)
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        currentFinger = pos
                        val hit = hitTestDot(pos, size.width.toFloat(), size.height.toFloat())
                        if (hit != null && !selectedDots.contains(hit)) {
                            selectedDots.add(hit)
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    },
                    onDragEnd = {
                        currentFinger = null
                        if (selectedDots.size < 4) {
                            errorFlash = true
                            onTooShort()
                            scope.launch {
                                delay(450L)
                                selectedDots.clear()
                                errorFlash = false
                            }
                        } else {
                            val patternStr = selectedDots.joinToString("")
                            val ok = onSubmit(patternStr.toCharArray())
                            if (!ok) {
                                errorFlash = true
                                scope.launch {
                                    delay(500L)
                                    selectedDots.clear()
                                    errorFlash = false
                                }
                            } else {
                                selectedDots.clear()
                            }
                        }
                    },
                    onDragCancel = {
                        currentFinger = null
                        selectedDots.clear()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centers = computeDotCenters(size.width, size.height)
            val lineColor = if (errorFlash) PdCrimson else accentColor

            // Connecting lines
            if (selectedDots.size > 1) {
                for (i in 0 until selectedDots.size - 1) {
                    val a = centers[selectedDots[i]]
                    val b = centers[selectedDots[i + 1]]
                    drawLine(
                        color = lineColor.copy(alpha = 0.35f),
                        start = a,
                        end = b,
                        strokeWidth = 14.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = lineColor,
                        start = a,
                        end = b,
                        strokeWidth = 4.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            // Trailing line to active finger
            val finger = currentFinger
            if (finger != null && selectedDots.isNotEmpty()) {
                drawLine(
                    color = lineColor.copy(alpha = 0.7f),
                    start = centers[selectedDots.last()],
                    end = finger,
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Nine dots
            centers.forEachIndexed { idx, center ->
                val isSelected = selectedDots.contains(idx)
                if (isSelected) {
                    drawCircle(
                        color = lineColor.copy(alpha = 0.25f),
                        radius = 24.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = PureWhite,
                        radius = 9.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 5.dp.toPx(),
                        center = center,
                    )
                } else {
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.85f),
                        radius = 6.5.dp.toPx(),
                        center = center,
                    )
                }
            }
        }
    }
}

private fun computeDotCenters(width: Float, height: Float): List<Offset> {
    val centers = ArrayList<Offset>(9)
    val padX = width * 0.16f
    val padY = height * 0.16f
    val stepX = (width - padX * 2f) / 2f
    val stepY = (height - padY * 2f) / 2f
    for (r in 0..2) {
        for (c in 0..2) {
            centers.add(Offset(padX + c * stepX, padY + r * stepY))
        }
    }
    return centers
}

private fun hitTestDot(pos: Offset, width: Float, height: Float): Int? {
    val centers = computeDotCenters(width, height)
    val hitRadius = (minOf(width, height) * 0.115f).coerceAtLeast(36f)
    centers.forEachIndexed { idx, center ->
        if (hypot(pos.x - center.x, pos.y - center.y) <= hitRadius) {
            return idx
        }
    }
    return null
}
