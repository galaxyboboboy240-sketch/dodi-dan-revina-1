package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Favorite
import com.example.ui.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.LocalPrefsState
import com.example.data.local.PinPreferences
import com.example.data.model.RECOVERY_QUESTIONS
import com.example.data.util.BiometricHelper
import com.example.ui.components.AmbientBackground
import com.example.ui.components.WashiTape
import com.example.ui.components.activeDropdownColors
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class PinMode {
    SETUP_CREATE,
    SETUP_CONFIRM,
    SETUP_RECOVERY,
    UNLOCK,
    RECOVER,
}

private const val CUSTOM_QUESTION_KEY = "__custom__"

@Composable
fun PinLockScreen(
    prefsState: LocalPrefsState,
    pinPrefs: PinPreferences,
    bgTheme: BgThemePreset,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialMode = if (prefsState.isPinConfigured) PinMode.UNLOCK else PinMode.SETUP_CREATE
    var mode by remember(prefsState.isPinConfigured) { mutableStateOf(initialMode) }

    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    val biometricAvailable = remember(context) { BiometricHelper.isAvailable(context) }
    val canUseBiometric = mode == PinMode.UNLOCK && prefsState.biometricEnabled && biometricAvailable
    var didAutoPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric && !didAutoPrompt) {
            didAutoPrompt = true
            withFrameNanos { }
            delay(300L)
            BiometricHelper.promptUnlock(
                context = context,
                onSuccess = onUnlocked,
                onError = { msg -> errorText = msg },
            )
        }
    }

    // Recovery setup state
    var selectedPreset by remember { mutableStateOf(RECOVERY_QUESTIONS.first()) }
    var presetMenuOpen by remember { mutableStateOf(false) }
    var customQuestion by remember { mutableStateOf("") }
    var answerInput by remember { mutableStateOf("") }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerShake(message: String) {
        errorText = message
        scope.launch {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
            delay(200)
            pin = ""
        }
    }

    if (mode == PinMode.RECOVER || mode == PinMode.SETUP_CONFIRM) {
        BackHandler {
            errorText = ""
            pin = ""
            mode = if (mode == PinMode.RECOVER) PinMode.UNLOCK else PinMode.SETUP_CREATE
        }
    }

    fun handleDigit(digit: String) {
        if (pin.length >= 4) return
        errorText = ""
        val next = pin + digit
        pin = next
        if (next.length == 4) {
            scope.launch {
                delay(120)
                when (mode) {
                    PinMode.SETUP_CREATE -> {
                        firstPin = next
                        pin = ""
                        mode = PinMode.SETUP_CONFIRM
                    }
                    PinMode.SETUP_CONFIRM -> {
                        if (next == firstPin) {
                            pinPrefs.savePin(next)
                            pin = ""
                            mode = PinMode.SETUP_RECOVERY
                        } else {
                            firstPin = ""
                            triggerShake("PIN tidak sama, ulangi lagi.")
                            mode = PinMode.SETUP_CREATE
                        }
                    }
                    PinMode.UNLOCK -> {
                        if (pinPrefs.verifyPin(next, prefsState)) {
                            onUnlocked()
                        } else {
                            triggerShake("PIN salah, coba lagi ya.")
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    val title = when (mode) {
        PinMode.SETUP_CREATE -> "Buat PIN Rahasia"
        PinMode.SETUP_CONFIRM -> "Konfirmasi PIN"
        PinMode.SETUP_RECOVERY -> "Pertanyaan Keamanan"
        PinMode.UNLOCK -> "Our Memories"
        PinMode.RECOVER -> "Lupa Sandi PIN?"
    }
    val subtitle = when (mode) {
        PinMode.SETUP_CREATE -> "Pilih 4 angka untuk mengunci galeri kenangan di perangkat ini."
        PinMode.SETUP_CONFIRM -> "Masukkan kembali 4 angka yang sama."
        PinMode.SETUP_RECOVERY -> "Berguna jika suatu saat kamu lupa PIN."
        PinMode.UNLOCK -> "Masukkan 4 angka PIN untuk membuka galeri"
        PinMode.RECOVER -> "Jawab pertanyaan keamanan untuk mengatur PIN baru."
    }

    AmbientBackground(preset = bgTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.widthIn(max = 380.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Ivory.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, PaperLine),
                    shadowElevation = 6.dp,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = RoseSoft,
                            border = BorderStroke(1.dp, RoseBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (mode == PinMode.UNLOCK) Icons.Rounded.Favorite else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Ink,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            fontFamily = if (mode == PinMode.UNLOCK) CaveatFont else null,
                            fontSize = if (mode == PinMode.UNLOCK) 20.sp else 13.sp,
                            color = if (mode == PinMode.UNLOCK) RoseDeep else InkMuted,
                            textAlign = TextAlign.Center,
                        )

                        when (mode) {
                            PinMode.SETUP_CREATE, PinMode.SETUP_CONFIRM, PinMode.UNLOCK -> {
                                Spacer(modifier = Modifier.height(22.dp))

                                // 4 PIN dots with shake animation
                                Row(
                                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    repeat(4) { idx ->
                                        val filled = idx < pin.length
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .background(
                                                    color = if (filled) RoseBrand else Color.Transparent,
                                                    shape = CircleShape,
                                                )
                                                .let {
                                                    if (!filled) {
                                                        it.background(PaperLine.copy(alpha = 0.7f), CircleShape)
                                                    } else it
                                                }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = DangerRed,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.height(18.dp),
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // Numeric keypad
                                val rows = listOf(
                                    listOf("1", "2", "3"),
                                    listOf("4", "5", "6"),
                                    listOf("7", "8", "9"),
                                    listOf("", "0", "DEL"),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    rows.forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            row.forEach { key ->
                                                when (key) {
                                                    "" -> Spacer(modifier = Modifier.size(68.dp))
                                                    "DEL" -> Surface(
                                                        onClick = {
                                                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                            errorText = ""
                                                        },
                                                        shape = CircleShape,
                                                        color = RoseSoft.copy(alpha = 0.7f),
                                                        modifier = Modifier
                                                            .size(68.dp)
                                                            .testTag("pin_key_backspace"),
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                                contentDescription = "Hapus angka",
                                                                tint = RoseDeep,
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                        }
                                                    }
                                                    else -> Surface(
                                                        onClick = { handleDigit(key) },
                                                        shape = CircleShape,
                                                        color = Ivory,
                                                        border = BorderStroke(1.dp, PaperLine),
                                                        shadowElevation = 1.dp,
                                                        modifier = Modifier
                                                            .size(68.dp)
                                                            .testTag("pin_key_$key"),
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                text = key,
                                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                                    fontWeight = FontWeight.SemiBold
                                                                ),
                                                                color = Ink,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (canUseBiometric) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    OutlinedButton(
                                        onClick = {
                                            errorText = ""
                                            BiometricHelper.promptUnlock(
                                                context = context,
                                                onSuccess = onUnlocked,
                                                onError = { msg -> errorText = msg },
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, RoseBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("pin_biometric_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Fingerprint,
                                            contentDescription = null,
                                            tint = RoseBrand,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(
                                            text = "Buka dengan Sidik Jari",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = RoseDeep,
                                        )
                                    }
                                }

                                if (mode == PinMode.UNLOCK && prefsState.hasRecoveryQuestion) {
                                    Spacer(modifier = Modifier.height(if (canUseBiometric) 4.dp else 14.dp))
                                    TextButton(
                                        onClick = {
                                            errorText = ""
                                            answerInput = ""
                                            mode = PinMode.RECOVER
                                        },
                                        modifier = Modifier.testTag("pin_forgot_button"),
                                    ) {
                                        Text(
                                            text = "Lupa sandi?",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = RoseDeep,
                                        )
                                    }
                                }
                            }

                            PinMode.SETUP_RECOVERY -> {
                                Spacer(modifier = Modifier.height(18.dp))
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = if (selectedPreset == CUSTOM_QUESTION_KEY) "Tulis pertanyaan sendiri..." else selectedPreset,
                                        onValueChange = {},
                                        readOnly = true,
                                        colors = activeDropdownColors(),
                                        label = { Text("Pilih pertanyaan") },
                                        trailingIcon = {
                                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { presetMenuOpen = true },
                                        enabled = false,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable { presetMenuOpen = true }
                                    )
                                    DropdownMenu(
                                        expanded = presetMenuOpen,
                                        onDismissRequest = { presetMenuOpen = false },
                                    ) {
                                        RECOVERY_QUESTIONS.forEach { q ->
                                            DropdownMenuItem(
                                                text = { Text(q) },
                                                onClick = {
                                                    selectedPreset = q
                                                    presetMenuOpen = false
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Tulis pertanyaan sendiri...") },
                                            onClick = {
                                                selectedPreset = CUSTOM_QUESTION_KEY
                                                presetMenuOpen = false
                                            },
                                        )
                                    }
                                }

                                if (selectedPreset == CUSTOM_QUESTION_KEY) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = customQuestion,
                                        onValueChange = { customQuestion = it.take(100) },
                                        label = { Text("Pertanyaan kalian") },
                                        placeholder = { Text("Misal: Nama panggilan kucing kita?") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = answerInput,
                                    onValueChange = {
                                        answerInput = it.take(60)
                                        errorText = ""
                                    },
                                    label = { Text("Jawaban rahasia") },
                                    placeholder = { Text("Misal: Nasi goreng") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_answer_input"),
                                )

                                if (errorText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = errorText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DangerRed,
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))
                                Button(
                                    onClick = {
                                        val q = if (selectedPreset == CUSTOM_QUESTION_KEY) customQuestion.trim() else selectedPreset
                                        if (q.isBlank()) {
                                            errorText = "Tulis pertanyaan keamanan terlebih dahulu."
                                        } else if (answerInput.trim().isBlank()) {
                                            errorText = "Isi jawaban keamanan agar mudah diingat."
                                        } else {
                                            scope.launch {
                                                pinPrefs.saveRecovery(q, answerInput)
                                                onUnlocked()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("save_recovery_button"),
                                ) {
                                    Text("Simpan & Buka Galeri")
                                }
                            }

                            PinMode.RECOVER -> {
                                Spacer(modifier = Modifier.height(18.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = RoseSoft.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, RoseBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = prefsState.recoveryQuestion,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Ink,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = answerInput,
                                    onValueChange = {
                                        answerInput = it.take(60)
                                        errorText = ""
                                    },
                                    label = { Text("Jawaban kamu") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recover_verify_input"),
                                )
                                if (errorText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(text = errorText, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        if (pinPrefs.verifyRecoveryAnswer(answerInput, prefsState)) {
                                            errorText = ""
                                            pin = ""
                                            firstPin = ""
                                            mode = PinMode.SETUP_CREATE
                                        } else {
                                            errorText = "Jawaban belum tepat, coba lagi ya."
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("recover_submit_button"),
                                ) {
                                    Text("Verifikasi & Buat PIN Baru")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        errorText = ""
                                        pin = ""
                                        mode = PinMode.UNLOCK
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                ) {
                                    Text("Kembali")
                                }
                            }
                        }
                    }
                }
                WashiTape(width = 74.dp, height = 17.dp, rotationDegrees = -2f)
            }
        }
    }
}
