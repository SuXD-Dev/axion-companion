package com.suxddev.axion.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suxddev.axion.vm.AxionViewModel
import org.json.JSONObject

/** Provedores e modelos — o mesmo painel do site, no app (v2.4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersSheet(vm: AxionViewModel, onDismiss: () -> Unit) {
    var provs by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            val j = vm.api.providers()
            val arr = j.optJSONArray("providers") ?: org.json.JSONArray()
            provs = buildList { for (i in 0 until arr.length()) add(arr.getJSONObject(i)) }
        } catch (e: Exception) {
            error = e.message ?: "sem conexão"
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text("Provedores e modelos", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            provs.forEach { p ->
                val id = p.optString("id")
                Text(
                    "${p.optString("name")} · ${p.optString("preset")}" + if (p.optBoolean("hasKey")) "" else " · sem chave",
                    modifier = Modifier.padding(top = 12.dp),
                )
                TextButton(onClick = {
                    vm.launch {
                        try {
                            val r = vm.api.discoverModels(id)
                            val arr = r.optJSONArray("models") ?: org.json.JSONArray()
                            models = buildList { for (i in 0 until arr.length()) add(arr.getJSONObject(i).optString("id")) }
                        } catch (e: Exception) { error = e.message }
                    }
                }) { Text("listar modelos") }
                models.take(12).forEach { m ->
                    TextButton(onClick = {
                        vm.launch {
                            try { vm.api.setModel(id, m); vm.setGen(vm.settings.gen.copy(model = "$id/$m")); }
                            catch (e: Exception) { error = e.message }
                        }
                    }) { Text("  $m") }
                }
            }
        }
    }
}
