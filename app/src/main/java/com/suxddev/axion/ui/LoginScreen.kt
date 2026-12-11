package com.suxddev.axion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.vm.AxionViewModel

@Composable
fun LoginScreen(vm: AxionViewModel) {
    var baseUrl by mutableStateOf(vm.settings.baseUrl)
    var user by mutableStateOf(vm.settings.userName)
    var pass by mutableStateOf("")
    val c = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .imePadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // wordmark com gradiente da paleta ativa (identidade COLD EDITION)
        // TextStyle.copy aceita `brush` OU `color` — nunca os dois juntos
        Text(
            "Axion",
            style = MaterialTheme.typography.displayMedium.copy(
                brush = Brush.linearGradient(listOf(c.primary, c.secondary)),
            ),
        )
        Text(
            "SUA IA · NO SEU APARELHO",
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 3.sp),
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 28.dp),
        )

        GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, solid = true) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Endereço do axiond") },
                    placeholder = { Text("http://192.168.1.234:3001") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Usuário") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Senha") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )

                vm.loginError?.let {
                    GlassSurface(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        solid = true,
                        tint = c.errorContainer,
                    ) {
                        Text(
                            it,
                            color = c.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = { vm.login(baseUrl, user, pass) },
                    enabled = !vm.loginBusy && user.isNotBlank() && pass.isNotBlank() && baseUrl.isNotBlank(),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (vm.loginBusy) CircularProgressIndicator(Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                    Text(if (vm.loginBusy) "entrando…" else "entrar")
                }

                Text(
                    "crie o acesso no Termux: bash COLD.sh --add-user ${
                        user.ifBlank { "seu-nome" }
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = c.onSurfaceVariant,
                )
            }
        }

        Text(
            "Axion · SuXD-Dev · [suxd@sm-a576b]",
            style = MaterialTheme.typography.labelSmall,
            color = c.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 28.dp),
        )
    }
}
