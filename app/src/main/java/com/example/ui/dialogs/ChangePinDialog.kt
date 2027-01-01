package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.rounded.Key
import com.example.ui.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.LocalPrefsState
import com.example.data.local.PinPreferences
import com.example.data.model.RECOVERY_QUESTIONS
import com.example.ui.components.activeDropdownColors
import com.example.ui.theme.Cream
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBrand
import kotlinx.coroutines.launch

private enum class ChangePinStep { VERIFY, MENU, NEW_PIN, NEW_RECOVERY }

@Composable
fun ChangePinDialog(
    prefsState: LocalPrefsState,
    pinPrefs: PinPreferences,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(ChangePinStep.VERIFY) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var selectedQuestion by remember { mutableStateOf(RECOVERY_QUESTIONS.first()) }
    var menuOpen by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Cream,
            border = BorderStroke(1.dp, PaperLine),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Keamanan PIN", style = MaterialTheme.typography.headlineMedium, color = Ink)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                when (step) {
                    ChangePinStep.VERIFY -> {
                        Text(
                            "Masukkan PIN saat ini untuk mengubah pengaturan keamanan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                        OutlinedTextField(
                            value = currentPin,
                            onValueChange = {
                                currentPin = it.filter(Char::isDigit).take(4)
                                error = ""
                            },
                            label = { Text("PIN saat ini (4 angka)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (error.isNotBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                        Button(
                            onClick = {
                                if (pinPrefs.verifyPin(currentPin, prefsState)) {
                                    error = ""
                                    step = ChangePinStep.MENU
                                } else {
                                    error = "PIN saat ini salah."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Lanjutkan")
                        }
                    }

                    ChangePinStep.MENU -> {
                        OutlinedButton(
                            onClick = { step = ChangePinStep.NEW_PIN; error = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Icon(Icons.Rounded.Key, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Ganti PIN 4 Angka")
                        }
                        OutlinedButton(
                            onClick = { step = ChangePinStep.NEW_RECOVERY; error = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Icon(Icons.Rounded.Security, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Ganti Pertanyaan Keamanan")
                        }
                    }

                    ChangePinStep.NEW_PIN -> {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { newPin = it.filter(Char::isDigit).take(4); error = "" },
                            label = { Text("PIN baru (4 angka)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { confirmPin = it.filter(Char::isDigit).take(4); error = "" },
                            label = { Text("Konfirmasi PIN baru") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (error.isNotBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                        Button(
                            onClick = {
                                if (newPin.length != 4) {
                                    error = "PIN harus 4 angka."
                                } else if (newPin != confirmPin) {
                                    error = "Konfirmasi PIN tidak sama."
                                } else {
                                    scope.launch {
                                        pinPrefs.savePin(newPin)
                                        onSuccess("PIN berhasil diperbarui.")
                                        onDismiss()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Simpan PIN Baru")
                        }
                    }

                    ChangePinStep.NEW_RECOVERY -> {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = selectedQuestion,
                                onValueChange = {},
                                enabled = false,
                                colors = activeDropdownColors(),
                                label = { Text("Pertanyaan keamanan") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { menuOpen = true })
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                RECOVERY_QUESTIONS.forEach { q ->
                                    DropdownMenuItem(
                                        text = { Text(q) },
                                        onClick = { selectedQuestion = q; menuOpen = false },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it.take(60); error = "" },
                            label = { Text("Jawaban rahasia baru") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (error.isNotBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                        Button(
                            onClick = {
                                if (answer.trim().isBlank()) {
                                    error = "Jawaban tidak boleh kosong."
                                } else {
                                    scope.launch {
                                        pinPrefs.saveRecovery(selectedQuestion, answer)
                                        onSuccess("Pertanyaan keamanan diperbarui.")
                                        onDismiss()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Simpan Pertanyaan")
                        }
                    }
                }
            }
        }
    }
}
