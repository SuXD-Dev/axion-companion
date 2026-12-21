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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suxddev.axion.BuildConfig
import com.suxddev.axion.R
import com.suxddev.axion.data.GenPrefs
import com.suxddev.axion.data.Persona
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.MonetMode
import com.suxddev.axion.theme.SendStyle
import com.suxddev.axion.theme.Skin
import com.suxddev.axion.theme.depthBlurRadiusDp
import com.suxddev.axion.theme.CodeDesign
import com.suxddev.axion.theme.codeDesignSpec
import com.suxddev.axion.theme.parseHex
import com.suxddev.axion.theme.skinSpec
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

    var showWallpapers by remember { mutableStateOf(false) }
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
            // ---- SKIN — a nova dimensão principal ----
            item {
                SettingsCard(
                    title = "aparência — skin",
                    subtitle = "cada skin é um design COMPLETO: paleta, formas, tipografia, bolhas e composer. " +
                        "Escolha o visual inteiro de uma vez (Monet ainda pode recolorir por cima)",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Skin.entries.forEach { skin ->
                            val selected = s.skin == skin
                            SkinRow(
                                skin = skin,
                                selected = selected,
                                onClick = { vm.setSkin(skin) },
                            )
                        }
                    }
                }
            }

            // ---- monet (cor) ----
            item {
                SettingsCard(title = "Monet — cores", subtitle = "recolore, NUNCA re-forma. Funciona em qualquer skin") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonetMode.entries.forEach { m ->
                            FilterChip(
                                selected = s.monet == m,
                                onClick = { vm.setMonet(m) },
                                label = {
                                    Text(
                                        when (m) {
                                            MonetMode.OFF -> "off · skin"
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
                            MonetMode.OFF -> "paleta própria da skin (Open grafite, Crail marfim/terracota, Spark #131314, Axion COLD)"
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
                    OutlinedButton(
                        onClick = { showWallpapers = true },
                        shape = MaterialTheme.shapes.extraLarge,
                    ) { Text("wallpapers do axiond (enviar · paleta · apagar)") }
                }
            }

            // ---- liquid glass ----
            item {
                SettingsCard(
                    title = "Liquid Glass",
                    subtitle = "blur real de fundo (Haze/RenderEffect) no chrome — composer, toast e menu. " +
                        "Leitura (mensagens, cards) é sempre sólida. Padrão: só na skin Axion",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to "padrão da skin", true to "ligado", false to "desligado").forEach { (v, label) ->
                            FilterChip(
                                selected = s.glassOverride == v,
                                onClick = { vm.setGlassOverride(v) },
                                label = { Text(label) },
                                shape = CircleShape,
                            )
                        }
                    }
                    Text(
                        "Android 12+ com GPU acelerada (Xclipse inclusa) — sem fallback " +
                            "silencioso: ligado é blur de verdade",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
            }

            // ---- Liquid Glass configurável (v2.4) ----
            item {
                var cfg by remember(s.glassCfg) { mutableStateOf(s.glassCfg) }
                SettingsCard(
                    title = "Liquid Glass — ajuste fino",
                    subtitle = "desfoque, tint e brilho da borda do vidro de verdade (Haze/RenderEffect)",
                ) {
                    Text("desfoque: ${cfg.blurDp}dp", style = MaterialTheme.typography.bodySmall)
                    Slider(value = cfg.blurDp.toFloat(), onValueChange = { cfg = cfg.copy(blurDp = it.toInt()) }, onValueChangeFinished = { vm.setGlassConfig(cfg) }, valueRange = 0f..48f)
                    Text("tint: ${(cfg.tintAlpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(value = cfg.tintAlpha, onValueChange = { cfg = cfg.copy(tintAlpha = it) }, onValueChangeFinished = { vm.setGlassConfig(cfg) }, valueRange = 0f..0.9f)
                    Text("borda: ${(cfg.rimAlpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(value = cfg.rimAlpha, onValueChange = { cfg = cfg.copy(rimAlpha = it) }, onValueChangeFinished = { vm.setGlassConfig(cfg) }, valueRange = 0f..0.6f)
                }
            }

            // ---- BLUR DE PROFUNDIDADE (v2.2) — o Live Blur OneUI de verdade ----
            item {
                var lb by remember(s.liveBlur) { mutableStateOf(s.liveBlur) }
                SettingsCard(
                    title = "Blur de profundidade — OneUI",
                    subtitle = "o chat só desfoca quando algo está POR CIMA (menu de " +
                        "conversas): focado = cristal, abriu = blur + dim. Nada de blur " +
                        "durante a geração — a resposta se lê nítida",
                ) {
                    GenSwitch("blur de profundidade", lb.enabled) { lb = lb.copy(enabled = it); vm.setLiveBlur(lb) }
                    if (lb.enabled) {
                        Text(
                            "raio: %.0f%% (~%.0f dp)".format(lb.intensity * 100, depthBlurRadiusDp(lb)),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = lb.intensity,
                            onValueChange = { lb = lb.copy(intensity = it) },
                            onValueChangeFinished = { vm.setLiveBlur(lb) },
                            valueRange = 0f..1f,
                        )
                    }
                }
            }

            // ---- MODO CODE (v2.1) — o design do canvas ----
            item {
                SettingsCard(
                    title = "Modo Code — design",
                    subtitle = "o canvas de código com a cara dos coding agents: Codex, Claude Code, " +
                        "Claude Desktop, Qwen Code, Qwen Coder — mono JetBrains e painéis de cada produto",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CodeDesign.entries.forEach { cd ->
                            val sel = cd.id == s.codeDesign
                            val d = remember(cd) { codeDesignSpec(cd) }
                            GlassSurface(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = { vm.setCodeDesign(cd.id) }),
                                shape = MaterialTheme.shapes.medium,
                                solid = true,
                                tint = if (sel) c.primaryContainer else c.surface,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(d.accent),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            cd.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (sel) c.onPrimaryContainer else c.onSurface,
                                        )
                                        Text(
                                            d.header,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "↺ ${cd.inspiradoEm}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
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
                        "AxionApp v${BuildConfig.VERSION_NAME}",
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
    if (showWallpapers) WallpapersSheet(vm = vm, onDismiss = { showWallpapers = false })
}

/**
 * Linha de skin com PREVIEW VISUAL: mini-mockup do chat (fundo da skin, bolha
 * do usuário, botão de enviar no estilo da skin) + nome na tipografia da skin.
 */
@Composable
private fun SkinRow(skin: Skin, selected: Boolean, onClick: () -> Unit) {
    val spec = remember(skin) { skinSpec(skin) }
    val c = MaterialTheme.colorScheme
    val dark = spec.dark

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        solid = true,
        tint = if (selected) c.primaryContainer else c.surface,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // mini-mockup: fundo escuro da skin + bolha do usuário + botão de enviar
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(dark.background),
            ) {
                // bolha do usuário (canto inferior direito, rabo puxado)
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 8.dp, end = 6.dp)
                        .size(width = 26.dp, height = 12.dp)
                        .background(
                            dark.primary,
                            RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                                bottomStart = 6.dp,
                                bottomEnd = 2.dp,
                            ),
                        ),
                )
                // botão de enviar da skin (canto inferior esquerdo)
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 4.dp, start = 6.dp)
                        .size(16.dp)
                        .background(
                            when (spec.traits.sendStyle) {
                                SendStyle.MONO -> Brush.linearGradient(listOf(dark.onSurface, dark.onSurface))
                                SendStyle.BRAND -> Brush.linearGradient(listOf(dark.primary, dark.primary))
                                SendStyle.GRADIENT -> Brush.linearGradient(spec.traits.brandGradient)
                            },
                            CircleShape,
                        ),
                )
                // swatch da superfície (composer) no topo
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 6.dp, start = 6.dp)
                        .size(width = 26.dp, height = 8.dp)
                        .background(dark.surfaceContainerHigh, RoundedCornerShape(4.dp)),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    skin.label,
                    // tipografia DA PRÓPRIA skin — o nome já mostra a fonte (serif no Crail)
                    style = spec.typography.titleMedium,
                    color = if (selected) c.onPrimaryContainer else c.onSurface,
                )
                Text(
                    skinDescriptor(skin),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) c.onPrimaryContainer.copy(alpha = 0.75f) else c.onSurfaceVariant,
                )
            }
            Text(
                "↺ ${skin.inspiradoEm}",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) c.onPrimaryContainer.copy(alpha = 0.75f) else c.onSurfaceVariant,
            )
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

private fun skinDescriptor(skin: Skin): String = when (skin) {
    Skin.OPEN -> "grafite escuro · enviar branco · resposta solta — dark segue o sistema"
    Skin.CRAIL -> "marfim quente + terracota · respostas em serif com marca ✻ — dark segue o sistema"
    Skin.SPARK -> "preto azulado · gradiente ✦ no wordmark · springs — dark segue o sistema"
    Skin.KIMI -> "azul #007CFF + ciano · brand book Moonshot — dark segue o sistema"
    Skin.QWEN -> "violeta #615CED · enviar em gradiente roxo — dark segue o sistema"
    Skin.ZAI -> "azul #1F8AFF sobre quase-preto · marca Z · dark-first (o z.ai nasceu escuro)"
    Skin.ZCODE -> "o harness da Z.ai: mono JetBrains, painéis com borda, IDE de bolso"
    Skin.AXION -> "azul/violeta sobre #0a0d14 · orbes + vidro · dark-first sempre"
}
