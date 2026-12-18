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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import com.suxddev.axion.R
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.vm.AxionViewModel

@Composable
fun LoginScreen(vm: AxionViewModel) {
    // CRÍTICO: estado local PRECISA de remember — sem ele toda recomposição descarta
    // o que foi digitado (o campo "não aceitava" texto). E enquanto a edição é null,
    // o campo segue o que o VM carregou do DataStore (o load é async: a tela pode
    // compor ANTES do endereço salvo chegar).
    var baseUrlEdit by remember { mutableStateOf<String?>(null) }
    var userEdit by remember { mutableStateOf<String?>(null) }
    var pass by remember { mutableStateOf("") }
    val baseUrl = baseUrlEdit ?: vm.settings.baseUrl
    val user = userEdit ?: vm.settings.userName
    var showPass by remember { mutableStateOf(false) }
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
        // wordmark com o gradiente assinatura da skin ativa (TextStyle.copy aceita
        // `brush` OU `color` — nunca os dois juntos). Open não tem gradiente: texto chapado.
        val brand = com.suxddev.axion.theme.LocalSkinSpec.current.traits.brandGradient
        if (brand.isNotEmpty()) {
            Text(
                "Axion",
                style = MaterialTheme.typography.displayMedium.copy(
                    brush = Brush.linearGradient(brand),
                ),
            )
        } else {
            Text("Axion", style = MaterialTheme.typography.displayMedium)
        }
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
                    onValueChange = { baseUrlEdit = it },
                    label = { Text("Endereço do axiond") },
                    placeholder = { Text("http://192.168.1.234:3001") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { userEdit = it },
                    label = { Text("Usuário") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Senha") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPass) "ocultar senha" else "mostrar senha",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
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
            stringResource(R.string.signature),
            style = MaterialTheme.typography.labelSmall,
            color = c.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 28.dp),
        )
    }
}
