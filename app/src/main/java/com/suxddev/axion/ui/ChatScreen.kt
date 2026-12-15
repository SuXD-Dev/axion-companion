package com.suxddev.axion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suxddev.axion.theme.GlassSurface
import com.suxddev.axion.theme.LocalEraSpec
import com.suxddev.axion.ui.components.ChatBubble
import com.suxddev.axion.ui.components.ModeChips
import com.suxddev.axion.vm.AxionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: AxionViewModel, onNavigate: (Screen) -> Unit) {
    val c = MaterialTheme.colorScheme
    val era = LocalEraSpec.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // rola junto com a conversa — mas só se já estiver perto do fim (usuário lendo
    // histórico não é arrastado). 1º frame (sem layout ainda) também rola:
    // sessão antiga abre no FIM, igual ao site.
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
            ModalDrawerSheet(drawerShape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Axion", style = MaterialTheme.typography.titleLarge, color = c.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("conversas", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Axion", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(8.dp))
                            // bolinha de status do daemon
                            val dot = when (vm.healthOnline) {
                                true -> c.primary
                                false -> c.error
                                null -> c.onSurfaceVariant
                            }
                            Canvas(Modifier.size(8.dp)) {
                                drawCircle(dot)
                            }
                            if (vm.health?.busy == true) {
                                Text(
                                    " ocupado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurfaceVariant,
                                )
                            }
                        }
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
            floatingActionButton = {
                if (era.traits.fabMenu) {
                    // Expressive 2: FAB que expande em menu (nova conversa / saúde / ajustes)
                    var expanded by remember { mutableStateOf(false) }
                    Column(horizontalAlignment = Alignment.End) {
                        AnimatedVisibility(visible = expanded, enter = fadeIn(era.motion.enter()), exit = fadeOut(era.motion.exit())) {
                            Column(horizontalAlignment = Alignment.End) {
                                SmallFloatingActionButton(
                                    onClick = { vm.newChat(); expanded = false },
                                    shape = era.traits.fabShape,
                                ) { Icon(Icons.Filled.Add, "nova conversa") }
                                Spacer(Modifier.height(8.dp))
                                SmallFloatingActionButton(
                                    onClick = { onNavigate(Screen.HEALTH); expanded = false },
                                    shape = era.traits.fabShape,
                                ) { Icon(Icons.Filled.Info, "saúde") }
                                Spacer(Modifier.height(8.dp))
                                SmallFloatingActionButton(
                                    onClick = { onNavigate(Screen.SETTINGS); expanded = false },
                                    shape = era.traits.fabShape,
                                ) { Icon(Icons.Filled.Settings, "ajustes") }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                        FloatingActionButton(
                            onClick = { expanded = !expanded },
                            shape = era.traits.fabShape,
                        ) {
                            Icon(if (expanded) Icons.Filled.Close else Icons.Filled.Add, "menu")
                        }
                    }
                } else {
                    FloatingActionButton(onClick = { vm.newChat() }, shape = era.traits.fabShape) {
                        Icon(Icons.Filled.Add, contentDescription = "nova conversa")
                    }
                }
            },
            bottomBar = {
                // navigationBarsPadding: edge-to-edge não pode deixar o botão de enviar
                // embaixo da barra de gestos do sistema (impossível de tocar)
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    vm.errBubble?.let {
                        GlassSurface(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            shape = MaterialTheme.shapes.medium,
                            solid = true,
                            tint = c.errorContainer,
                        ) {
                            Row(
                                Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    it,
                                    color = c.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { vm.dismissErr() }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "fechar erro",
                                        tint = c.onErrorContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    // composer: chrome de vidro, campo DE DENTRO (sem caixa dentro de caixa),
                    // botão de enviar circular cheio com peso visual de botão de verdade
                    GlassSurface(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            ModeChips(
                                mode = vm.mode,
                                onMode = { vm.selectMode(it) },
                                gen = vm.settings.gen,
                                onGen = { vm.setGen(it) },
                            )
                            Row(
                                Modifier.padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BasicTextField(
                                    value = vm.input,
                                    onValueChange = { vm.input = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                                    cursorBrush = SolidColor(c.primary),
                                    maxLines = 4,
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
                                    Surface(
                                        onClick = { vm.stopGen() },
                                        shape = CircleShape,
                                        color = c.errorContainer,
                                        contentColor = c.onErrorContainer,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Stop, "parar", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                } else {
                                    val canSend = vm.input.isNotBlank()
                                    Surface(
                                        onClick = { vm.send() },
                                        enabled = canSend,
                                        shape = CircleShape,
                                        color = if (canSend) c.primary else c.surfaceContainerHigh,
                                        contentColor = if (canSend) c.onPrimary else c.onSurfaceVariant,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.AutoMirrored.Filled.Send, "enviar", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (vm.msgs.isEmpty()) {
                    Column(
                        Modifier.align(Alignment.Center).padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "oi${if (vm.settings.userName.isNotBlank()) ", ${vm.settings.userName}" else ""}",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            "o axiond ${if (vm.healthOnline == true) "está online — manda a primeira mensagem" else "parece offline: o app abre mesmo assim. Confira a saúde do daemon no ⓘ"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(vm.msgs) { i, msg ->
                            val prev = if (i > 0) vm.msgs[i - 1] else null
                            val grouped = prev != null && prev.role == msg.role
                            ChatBubble(msg, groupedWithPrev = grouped)
                        }
                    }
                }
            }
        }
    }
}
