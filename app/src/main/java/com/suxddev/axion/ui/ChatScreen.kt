package com.suxddev.axion.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.LocalGlassEnabled
import com.suxddev.axion.theme.LocalSkinSpec
import com.suxddev.axion.theme.SendGlyph
import com.suxddev.axion.theme.SendStyle
import com.suxddev.axion.theme.Skin
import com.suxddev.axion.theme.SkinSpec
import com.suxddev.axion.ui.components.ChatBubble
import com.suxddev.axion.ui.components.ModeChips
import com.suxddev.axion.vm.AxionViewModel
import kotlinx.coroutines.launch

/**
 * Chat — v2.0, reescrito do zero em cima da anatomia dos apps reais de IA:
 * drawer de conversas com CTA no topo, lista de mensagens (usuário em bolha,
 * assistente em texto solto), composer pill com botão enviar por skin,
 * erro inline com X, empty state com sugestões.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: AxionViewModel, onNavigate: (Screen) -> Unit) {
    val c = MaterialTheme.colorScheme
    val spec = LocalSkinSpec.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // rola junto com a conversa — mas só se já estiver perto do fim (usuário lendo
    // histórico não é arrastado). 1º frame (sem layout ainda) também rola:
    // sessão antiga abre no FIM, igual apps reais.
    val lastLen = vm.msgs.lastOrNull()?.content?.length ?: 0
    fun nearEnd(): Boolean {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
        return lastVisible == null || lastVisible >= vm.msgs.size - 3
    }
    LaunchedEffect(vm.msgs.size) {
        if (vm.msgs.isNotEmpty() && nearEnd()) listState.animateScrollToItem(vm.msgs.size - 1)
    }
    LaunchedEffect(lastLen) {
        // streaming: pulo seco (animate a cada token custa caro e treme)
        if (vm.msgs.isNotEmpty() && nearEnd()) listState.scrollToItem(vm.msgs.size - 1)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                    Text("Axion", style = MaterialTheme.typography.titleLarge, color = c.primary)
                    Spacer(Modifier.height(16.dp))

                    // CTA de nova conversa no topo do drawer — padrão dos apps reais
                    Surface(
                        onClick = {
                            vm.newChat()
                            scope.launch { drawerState.close() }
                        },
                        shape = MaterialTheme.shapes.small,
                        color = c.primaryContainer,
                        contentColor = c.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                "nova conversa",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    LazyColumn {
                        items(vm.sessions, key = { it.id }) { s ->
                            val selected = s.id == vm.sid
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (selected) c.primaryContainer else Color.Transparent)
                                    .clickable {
                                        vm.openSession(s.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    s.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) c.onPrimaryContainer else c.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 12.dp),
                                )
                                IconButton(onClick = { vm.delSession(s.id) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "apagar",
                                        tint = if (selected) c.onPrimaryContainer else c.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "conversas")
                        }
                    },
                    title = {
                        // apps reais: só o nome no header — status mora no empty state e no ⓘ
                        Text("Axion", style = MaterialTheme.typography.titleLarge)
                    },
                    actions = {
                        IconButton(onClick = { onNavigate(Screen.HEALTH) }) {
                            Icon(Icons.Filled.Info, contentDescription = "saúde do daemon")
                        }
                        IconButton(onClick = { onNavigate(Screen.SETTINGS) }) {
                            Icon(Icons.Filled.Settings, contentDescription = "ajustes")
                        }
                    },
                )
            },
            bottomBar = {
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    // erro inline: onde a resposta estaria, com botão de fechar (anti-toast)
                    vm.errBubble?.let { err ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(c.errorContainer),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                err,
                                color = c.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                            )
                            IconButton(onClick = { vm.dismissErr() }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "fechar erro",
                                    tint = c.onErrorContainer,
                                )
                            }
                        }
                    }
                    Composer(vm = vm, spec = spec)
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (vm.msgs.isEmpty()) {
                    EmptyState(
                        name = vm.settings.userName,
                        online = vm.healthOnline,
                        spec = spec,
                        onSuggestion = { vm.input = it },
                    )
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(vm.msgs) { i, msg ->
                            val prev = if (i > 0) vm.msgs[i - 1] else null
                            val grouped = prev != null && prev.role == msg.role
                            Column(Modifier.padding(vertical = spec.traits.itemVerticalPadding / 2)) {
                                ChatBubble(msg, groupedWithPrev = grouped)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Composer: pill com chips de modo, campo inline (sem caixa dentro de caixa) e
 * botão de enviar/parar — cada skin desenha o botão do seu jeito.
 */
@Composable
private fun Composer(vm: AxionViewModel, spec: SkinSpec) {
    val c = MaterialTheme.colorScheme
    // LocalGlassEnabled JÁ embute o default da skin + override do usuário + hardware:
    // vidro no composer = exatamente o que o toggle diz (GlassSurface cuida do fallback)
    val glass = LocalGlassEnabled.current

    val field: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModeChips(
                    mode = vm.mode,
                    onMode = { vm.selectMode(it) },
                    gen = vm.settings.gen,
                    onGen = { vm.setGen(it) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = vm.input,
                    onValueChange = { vm.input = it },
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                    cursorBrush = SolidColor(c.primary),
                    maxLines = 5,
                    decorationBox = { inner ->
                        Box {
                            if (vm.input.isBlank()) {
                                Text(
                                    "fala com o Axion…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.onSurfaceVariant.copy(alpha = 0.55f),
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(10.dp))
                if (vm.streaming) {
                    SendSurface(
                        bg = SendBg.Flat(c.surfaceContainerHigh),
                        content = c.onSurfaceVariant,
                        glyph = Icons.Filled.Stop,
                        desc = "parar",
                        onClick = { vm.stopGen() },
                    )
                } else {
                    SendButton(enabled = vm.input.isNotBlank(), spec = spec, onClick = { vm.send() })
                }
            }
        }
    }

    if (glass) {
        // Axion: chrome de vidro de verdade (blur Haze)
        GlassSurface(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = spec.traits.composerShape,
        ) { field() }
    } else {
        // apps reais: composer chapado com tom de superfície (Crail ganha borda fina)
        Surface(
            shape = spec.traits.composerShape,
            color = c.surfaceContainerHigh,
            contentColor = c.onSurface,
            border = if (spec.traits.bordered) androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant) else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) { field() }
    }
}

/** fundo do botão de enviar: cor chapada ou gradiente assinatura da skin */
private sealed interface SendBg {
    data class Flat(val color: Color) : SendBg
    data class Grad(val colors: List<Color>) : SendBg
}

@Composable
private fun SendSurface(bg: SendBg, content: Color, glyph: ImageVector, desc: String, onClick: () -> Unit) {
    val size = 42.dp
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = content,
        modifier = Modifier.size(size),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    when (bg) {
                        is SendBg.Flat -> bg.color
                        is SendBg.Grad -> Color.Transparent // pintado abaixo pelo brush
                    },
                ),
        ) {
            if (bg is SendBg.Grad) {
                Box(
                    Modifier
                        .size(size)
                        .background(Brush.linearGradient(bg.colors), CircleShape),
                )
            }
            Icon(glyph, contentDescription = desc, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * O botão de enviar — assinatura de cada skin:
 *  · Open (ChatGPT): círculo BRANCO com seta pra cima preta;
 *  · Crail (Claude): terracota com seta pra cima;
 *  · Spark (Gemini): gradiente azul→roxo→rosa com ✦ (AutoAwesome);
 *  · Axion: gradiente azul→violeta com seta de envio.
 * Desabilitado: círculo apagado com o mesmo glifo (feedback de "digite algo").
 */
@Composable
private fun SendButton(enabled: Boolean, spec: SkinSpec, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val glyph: ImageVector = when (spec.traits.sendGlyph) {
        SendGlyph.UP -> Icons.Filled.ArrowUpward
        SendGlyph.SPARKLE -> Icons.Filled.AutoAwesome
        SendGlyph.SEND -> Icons.AutoMirrored.Filled.Send
    }
    if (!enabled) {
        SendSurface(
            bg = SendBg.Flat(c.surfaceContainerHighest),
            content = c.onSurfaceVariant.copy(alpha = 0.6f),
            glyph = glyph,
            desc = "enviar",
            onClick = onClick,
        )
    } else {
        when (spec.traits.sendStyle) {
            SendStyle.MONO -> SendSurface(
                bg = SendBg.Flat(c.onSurface),
                content = c.surface,
                glyph = glyph,
                desc = "enviar",
                onClick = onClick,
            )
            SendStyle.BRAND -> SendSurface(
                bg = SendBg.Flat(c.primary),
                content = c.onPrimary,
                glyph = glyph,
                desc = "enviar",
                onClick = onClick,
            )
            SendStyle.GRADIENT -> SendSurface(
                bg = SendBg.Grad(spec.traits.brandGradient),
                content = Color.White,
                glyph = glyph,
                desc = "enviar",
                onClick = onClick,
            )
        }
    }
}

/**
 * Empty state por skin — como os apps reais cumprimentam:
 *  · Open (ChatGPT): "Em que eu posso ajudar hoje?" centralizado, sem logo;
 *  · Crail (Claude): "oi, <nome>" em SERIF sobre o fundo papel — assinatura Claude;
 *  · Spark (Gemini): "Olá, <nome>" GRANDE com a segunda linha em GRADIENTE;
 *  · Axion: o COLD original com dica de estado do daemon.
 */
@Composable
private fun EmptyState(name: String, online: Boolean?, spec: SkinSpec, onSuggestion: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (spec.skin) {
            Skin.OPEN -> {
                // ChatGPT real: saudação centralizada em cima, sem wordmark gigante
                Text(
                    "Em que eu posso ajudar hoje?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            Skin.CRAIL -> {
                // Claude real: serif da própria resposta, sobre o papel
                Text(
                    if (name.isNotBlank()) "oi, $name" else "oi",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = spec.traits.assistantFont,
                    ),
                    color = c.onSurface,
                )
                Text(
                    "bora pensar junto?",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = spec.traits.assistantFont,
                    ),
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Skin.SPARK -> {
                // Gemini real: "Olá, <nome>" display + segunda linha em gradiente
                Text(
                    "Olá${if (name.isNotBlank()) ", $name" else ""}",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "como o Axion pode ajudar?",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        brush = Brush.linearGradient(spec.traits.brandGradient),
                    ),
                    textAlign = TextAlign.Center,
                )
            }
            Skin.AXION -> {
                Text("Axion", style = MaterialTheme.typography.displaySmall, color = c.primary)
                Text(
                    "COLD EDITION",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (online == false) {
            Text(
                "o axiond parece offline — o app abre mesmo assim. Confira a saúde do daemon no ⓘ",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (spec.traits.suggestions) {
            val suggestions = when (spec.skin) {
                Skin.OPEN -> listOf("me explica", "escreve um e-mail", "resume um texto", "ideias de projeto")
                Skin.CRAIL -> listOf("bora conversar", "me ajuda a escrever", "resume isso", "pensa comigo")
                Skin.SPARK -> listOf("algo novo pra hoje", "brainstorm comigo", "explica fácil", "planeja minha semana")
                Skin.AXION -> emptyList()
            }
            if (spec.skin == Skin.OPEN) {
                // ChatGPT real: chips OUTLINE pequenos, não cards encadeados
                Column(
                    Modifier.padding(top = 28.dp).widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { s ->
                                SuggestionChipOutline(s) { onSuggestion(s) }
                            }
                        }
                    }
                }
            } else {
                Column(
                    Modifier.padding(top = 28.dp).widthIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    suggestions.forEach { s ->
                        Surface(
                            onClick = { onSuggestion(s) },
                            shape = MaterialTheme.shapes.medium,
                            color = c.surfaceContainerHigh,
                            contentColor = c.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                s,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Chip de sugestão outline fino — como os prompt starters do ChatGPT. */
@Composable
private fun SuggestionChipOutline(text: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        contentColor = c.onSurface,
        border = BorderStroke(1.dp, c.outlineVariant),
        modifier = Modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
