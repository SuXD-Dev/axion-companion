package com.suxddev.axion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.terminal.AnsiStreamParser
import com.suxddev.axion.terminal.ansiColor
import com.suxddev.axion.theme.JetBrainsMono
import com.suxddev.axion.vm.AxionViewModel

/**
 * TERMINAL (v2.1) — bash na mão:
 *  · REMOTO = o PTY de verdade do axiond (mesmo motor do /term da web),
 *    com SSE que reconecta e saída ANSI colorida;
 *  · LOCAL = sh do sandbox do app (offline, sem Termux).
 * Mono JetBrains, cursor que respira, Ctrl+C e limpar na mão.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(vm: AxionViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val c = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(vm.termLines.size) {
        if (vm.termLines.isNotEmpty()) listState.animateScrollToItem(vm.termLines.size - 1)
    }
    // abre sozinho na primeira entrada (remoto se o daemon responde, senão local)
    LaunchedEffect(Unit) {
        if (!vm.termActive) vm.termStart(vm.healthOnline != false)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("terminal", style = MaterialTheme.typography.titleLarge)
                        if (vm.termActive) {
                            Text(
                                if (vm.termRemote) "axiond PTY · bash real" else "sh local · sandbox",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("‹", style = MaterialTheme.typography.headlineMedium)
                    }
                },
                actions = {
                    IconButton(onClick = { vm.termClear() }) {
                        Icon(Icons.Filled.Close, contentDescription = "limpar")
                    }
                    IconButton(onClick = { vm.termStop() }) {
                        Icon(Icons.Filled.Stop, contentDescription = "fechar sessão")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().imePadding()) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = vm.termRemote,
                        onClick = { if (!vm.termActive) vm.termStart(remote = true) },
                        label = { Text("axiond PTY") },
                        shape = CircleShape,
                    )
                    FilterChip(
                        selected = !vm.termRemote,
                        onClick = { if (!vm.termActive) vm.termStart(remote = false) },
                        label = { Text("sh local") },
                        shape = CircleShape,
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .background(c.surfaceContainerHigh, MaterialTheme.shapes.medium)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("❯", color = c.primary, style = MaterialTheme.typography.bodyLarge)
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        textStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp, color = c.onSurface),
                        cursorBrush = SolidColor(c.primary),
                        maxLines = 3,
                        decorationBox = { inner ->
                            Box {
                                if (input.isBlank()) {
                                    Text(
                                        "comando…",
                                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp),
                                        color = c.onSurfaceVariant.copy(alpha = 0.5f),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    IconButton(onClick = { vm.termCtrlC() }, modifier = Modifier.size(34.dp)) {
                        Text("^C", color = c.error, style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold))
                    }
                    IconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                vm.termSend(input)
                                input = ""
                            }
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Surface(shape = CircleShape, color = c.primary) {
                            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PlayArrow, "rodar", tint = c.onPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF0A0D14)),
        ) {
            if (!vm.termActive && vm.termLines.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(">_", style = TextStyle(fontFamily = JetBrainsMono, fontSize = 44.sp), color = c.primary)
                    Text(
                        if (vm.healthOnline == false) "daemon offline — o sh local funciona de boa" else "abrindo sessão…",
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp),
                        color = c.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    items(vm.termLines) { line ->
                        TermLineView(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun TermLineView(line: AnsiStreamParser.TLine) {
    val c = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString(line, c.onSurface),
        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp, lineHeight = 18.sp),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

/** spans ANSI → AnnotatedString com as cores da paleta 0-15 (bold/dim aplicados). */
private fun buildAnnotatedString(line: AnsiStreamParser.TLine, default: Color) =
    buildAnnotatedString {
        line.spans.forEach { span ->
            val rgb = ansiColor(span.fg, 0L)
            val color = if (rgb == null) default else Color(rgb.toInt())
            withStyle(
                SpanStyle(
                    color = if (span.dim) color.copy(alpha = 0.55f) else color,
                    fontWeight = if (span.bold) FontWeight.Bold else FontWeight.Normal,
                ),
            ) { append(span.text) }
        }
    }
