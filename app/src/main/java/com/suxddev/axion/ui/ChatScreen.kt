package com.suxddev.axion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.graphics.Color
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

    // rola junto com o streaming (só se já estiver perto do fim)
    val lastLen = vm.msgs.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(vm.msgs.size, lastLen) {
        if (vm.msgs.isNotEmpty()) {
            val nearEnd = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (nearEnd >= vm.msgs.size - 3) listState.animateScrollToItem(vm.msgs.size - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerShape = MaterialTheme.shapes.large) {
                Text(
                    "conversas",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(20.dp),
                )
                LazyColumn {
                    items(vm.sessions, key = { it.id }) { s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButtonRow(
                                title = s.title,
                                selected = s.id == vm.sid,
                                onClick = {
                                    vm.openSession(s.id)
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { vm.delSession(s.id) }) {
                                Icon(Icons.Filled.Close, contentDescription = "apagar", tint = c.onSurfaceVariant)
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
                            androidx.compose.foundation.Canvas(Modifier.size(8.dp)) {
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
                Column(Modifier.imePadding()) {
                    vm.errBubble?.let {
                        GlassSurface(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            shape = MaterialTheme.shapes.medium,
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

                    GlassSurface(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            ModeChips(
                                mode = vm.mode,
                                onMode = { vm.selectMode(it) },
                                gen = vm.settings.gen,
                                onGen = { vm.setGen(it) },
                            )
                            Row(
                                Modifier.padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = vm.input,
                                    onValueChange = { vm.input = it },
                                    placeholder = { Text("fala com o Axion…") },
                                    shape = MaterialTheme.shapes.medium,
                                    maxLines = 4,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                if (vm.streaming) {
                                    IconButton(onClick = { vm.stopGen() }) {
                                        Icon(Icons.Filled.Stop, contentDescription = "parar", tint = c.error)
                                    }
                                } else {
                                    IconButton(
                                        onClick = { vm.send() },
                                        enabled = vm.input.isNotBlank(),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "enviar", tint = c.primary)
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
                            "oi${if (vm.settings.userName.isNotBlank()) ", ${vm.settings.userName}" else ""} 👋",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            "o axiond ${if (vm.healthOnline == true) "está online — manda a primeira mensagem" else "parece offline: o app abre mesmo assim. Confira a saúde do daemon no ⓘ"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(vm.msgs.size) { i -> ChatBubble(vm.msgs[i]) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextButtonRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        tint = if (selected) c.primaryContainer else c.surface,
    ) {
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        )
    }
}
