package com.suxddev.axion.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suxddev.axion.BuildConfig
import com.suxddev.axion.R
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import com.suxddev.axion.theme.EraPreset
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.MonetMode
import com.suxddev.axion.theme.eraSpec
import com.suxddev.axion.theme.parseHex
import com.suxddev.axion.vm.AxionViewModel
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AxionViewModel, onBack: () -> Unit) {
    // voltar do sistema volta pro chat — não mata o app (targetSdk 36 / predictive back)
    BackHandler(onBack = onBack)
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = vm.settings

    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val dataUrl = withContext(Dispatchers.IO) {
                try {
                    // redimensiona como o site (máx ~1440px, jpeg 0.82) antes do base64
                    val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
                    val bmp = input.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
                    val scale = minOf(1f, 1440f / maxOf(bmp.width, bmp.height))
                    val scaled = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true,
                        )
                    } else bmp
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                } catch (e: Exception) {
                    null
                }
            }
            if (dataUrl != null) vm.applyWallpaperPalette(dataUrl)
            else vm.showToast("não consegui ler a imagem")
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("ajustes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- conexão ----
            item {
                SettingsCard(title = "conexão") {
                    var url by remember(s.baseUrl) { mutableStateOf(s.baseUrl) }
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("endereço do axiond") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            vm.setBaseUrl(url)
                            vm.showToast("endereço salvo — conferindo o daemon…")
                        },
                        shape = MaterialTheme.shapes.extraLarge,
                    ) { Text("salvar endereço") }
                }
            }

            // ---- era (forma/movimento/tipografia/densidade) ----
            item {
                SettingsCard(title = "era do design", subtitle = "manda em FORMAS, MOVIMENTO e TIPOGRAFIA — nunca em cor") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EraPreset.entries.forEach { era ->
                            val selected = s.era == era
                            val spec = remember(era) { eraSpec(era) }
                            GlassSurface(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.setEra(era) },
                                shape = MaterialTheme.shapes.medium,
                                solid = true,
                                tint = if (selected) c.primaryContainer else c.surface,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // preview da era: três caixas com os raios reais dela
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(spec.shapes.small, spec.shapes.medium, spec.shapes.large).forEach { shape ->
                                            Box(
                                                Modifier
                                                    .size(24.dp)
                                                    .clip(shape)
                                                    .background(
                                                        if (selected) c.onPrimaryContainer.copy(alpha = 0.30f)
                                                        else c.primary.copy(alpha = 0.22f),
                                                    ),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            era.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) c.onPrimaryContainer else c.onSurface,
                                        )
                                        Text(
                                            eraDescriptor(era),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) c.onPrimaryContainer.copy(alpha = 0.75f) else c.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        era.years,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) c.onPrimaryContainer.copy(alpha = 0.75f) else c.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- monet (cor) ----
            item {
                SettingsCard(title = "Monet — cores", subtitle = "recolore, NUNCA re-forma. Funciona em qualquer era") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonetMode.entries.forEach { m ->
                            FilterChip(
                                selected = s.monet == m,
                                onClick = { vm.setMonet(m) },
                                label = {
                                    Text(
                                        when (m) {
                                            MonetMode.OFF -> "off · Axion"
                                            MonetMode.SYSTEM -> "system"
                                            MonetMode.AXION -> "axion · visão"
                                        },
                                    )
                                },
                                shape = CircleShape,
                            )
                        }
                    }
                    Text(
                        when (s.monet) {
                            MonetMode.OFF -> "paleta fixa COLD EDITION (dark-first)"
                            MonetMode.SYSTEM -> "dynamic color do Android 12+ (cores do wallpaper do sistema)"
                            MonetMode.AXION -> "6 cores extraídas do wallpaper pela visão do axiond"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                    if (s.monet == MonetMode.AXION) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.axionCores.forEach { hex ->
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(parseHex(hex) ?: c.surfaceVariant)
                                        .border(2.dp, c.surface, CircleShape),
                                )
                            }
                        }
                        Button(
                            onClick = {
                                pickWallpaper.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !vm.paletteBusy,
                            shape = MaterialTheme.shapes.extraLarge,
                        ) { Text(if (vm.paletteBusy) "extraindo…" else "extrair paleta do wallpaper") }
                    } else {
                        OutlinedButton(
                            onClick = {
                                pickWallpaper.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !vm.paletteBusy,
                            shape = MaterialTheme.shapes.extraLarge,
                        ) { Text("usar paleta do wallpaper (ativa axion)") }
                    }
                }
            }

            // ---- liquid glass ----
            item {
                SettingsCard(title = "Liquid Glass", subtitle = "blur real de fundo (Haze) no chrome — composer e toast. Leitura (bolhas, cards) é sempre sólida") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to "padrão da era", true to "ligado", false to "desligado").forEach { (v, label) ->
                            FilterChip(
                                selected = s.glassOverride == v,
                                onClick = { vm.setGlassOverride(v) },
                                label = { Text(label) },
                                shape = CircleShape,
                            )
                        }
                    }
                    Text(
                        "fallback automático sem blur em hardware fraco (flat, quase opaco)",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
            }

            // ---- geração ----
            item {
                SettingsCard(title = "geração") {
                    var gen by remember(s.gen) { mutableStateOf(s.gen) }
                    Text("temperatura: %.2f".format(gen.temp), style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = gen.temp,
                        onValueChange = { gen = gen.copy(temp = it) },
                        onValueChangeFinished = { vm.setGen(gen) },
                        valueRange = 0f..1.2f,
                    )
                    Text("max tokens: ${gen.maxTok}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = gen.maxTok.toFloat(),
                        onValueChange = { gen = gen.copy(maxTok = (it.toInt() / 64 * 64).coerceIn(128, 2048)) },
                        onValueChangeFinished = { vm.setGen(gen) },
                        valueRange = 128f..2048f,
                    )
                    GenSwitch("busca web", gen.web) { gen = gen.copy(web = it); vm.setGen(gen.copy(web = it)) }
                    GenSwitch("think (raciocínio visível)", gen.think) { gen = gen.copy(think = it); vm.setGen(gen.copy(think = it)) }
                    GenSwitch("auto (aprovar comandos sozinho)", gen.auto) { gen = gen.copy(auto = it); vm.setGen(gen.copy(auto = it)) }
                    OutlinedTextField(
                        value = gen.model,
                        onValueChange = { gen = gen.copy(model = it) },
                        label = { Text("modelo (auto / local / provedor·modelo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = { vm.setGen(gen) }, shape = MaterialTheme.shapes.extraLarge) {
                        Text("salvar modelo")
                    }
                }
            }

            // ---- persona ----
            item {
                SettingsCard(title = "AxionAI — identidade") {
                    var p by remember(s.persona) { mutableStateOf(s.persona) }
                    OutlinedTextField(
                        value = p.axName,
                        onValueChange = { p = p.copy(axName = it.take(24)) },
                        label = { Text("nome do assistente (vazio = Axion)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = p.youName,
                        onValueChange = { p = p.copy(youName = it.take(24)) },
                        label = { Text("como ele te chama (vazio = seu login)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = p.instructions,
                        onValueChange = { p = p.copy(instructions = it.take(2000)) },
                        label = { Text("instruções personalizadas") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = { vm.setPersona(p) }, shape = MaterialTheme.shapes.extraLarge) {
                        Text("salvar identidade")
                    }
                }
            }

            // ---- conta / sobre ----
            item {
                SettingsCard(title = "conta") {
                    Text("logado como ${s.userName.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { vm.logout() }, shape = MaterialTheme.shapes.extraLarge) {
                        Text("sair (revoga o token)")
                    }
                }
            }

            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Axion Companion v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.signature),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                    Text(
                        "cliente puro do axiond — nada roda em nuvem de terceiros",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    GlassSurface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, solid = true) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun GenSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun eraDescriptor(era: EraPreset): String = when (era) {
    EraPreset.MATERIAL_2 -> "cantos 4–8dp · sombras · FAB retangular · transições secas"
    EraPreset.MATERIAL_YOU -> "cantos 16–28dp · superfícies tonais · light clássico opcional"
    EraPreset.MATERIAL_REFINED -> "M3 denso · bordas sutis · motion contido"
    EraPreset.EXPRESSIVE_1 -> "cantos grandes · springs com física · tipografia expressiva"
    EraPreset.EXPRESSIVE_2 -> "shape morphing · FAB que expande em menu · springs elásticos"
    EraPreset.MIUIX -> "cards bem arredondados · gradientes saturados · glow sutil"
}
