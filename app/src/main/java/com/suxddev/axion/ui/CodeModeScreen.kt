package com.suxddev.axion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suxddev.axion.api.ChatMsg
import com.suxddev.axion.theme.CodeDesign
import com.suxddev.axion.theme.JetBrainsMono
import com.suxddev.axion.theme.codeDesignSpec
import com.suxddev.axion.vm.AxionViewModel

/**
 * MODO CODE (v2.1) — o chat de código com a cara dos coding agents reais.
 * Um canvas, CINCO designs (Codex, Claude Code, Claude Desktop, Qwen Code,
 * Qwen Coder): tudo mono, painéis com o raio/ borda de cada produto, e o
 * protocolo RUN: de verdade — aprovação ✓/✗ antes do axiond rodar o comando.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeModeScreen(vm: AxionViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val design = CodeDesign.fromId(vm.settings.codeDesign)
    val d = codeDesignSpec(design)
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    // o modo code é o contrato do servidor (PROMPT_CODE + protocolo RUN:)
    LaunchedEffect(Unit) { if (vm.mode != "code") vm.selectMode("code") }
    LaunchedEffect(vm.msgs.size) {
        if (vm.msgs.isNotEmpty()) listState.animateScrollToItem(vm.msgs.size - 1)
    }
    LaunchedEffect(vm.msgs.lastOrNull()?.content?.length ?: 0) {
        if (vm.msgs.isNotEmpty()) listState.scrollToItem(vm.msgs.size - 1)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            d.header,
                            style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                            color = d.fg,
                        )
                        Text(
                            vm.cwd,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                            color = d.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Text("‹", style = MaterialTheme.typography.headlineMedium, color = d.fg)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().imePadding().background(d.bg)) {
                // designs: um tap troca o canvas INTEIRO
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CodeDesign.entries.forEach { cd ->
                        FilterChip(
                            selected = cd == design,
                            onClick = { vm.setCodeDesign(cd.id) },
                            label = {
                                Text(
                                    cd.label,
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                                )
                            },
                            shape = RoundedCornerShape(6.dp),
                        )
                    }
                }
                vm.errBubble?.let { err ->
                    Text(
                        err,
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                        color = d.err,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .then(
                            if (d.boxed) {
                                Modifier.border(1.dp, d.border, RoundedCornerShape(d.radius.dp)).padding(2.dp)
                            } else {
                                Modifier
                            },
                        )
                        .background(d.panel, RoundedCornerShape(d.radius.dp))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(d.prompt, color = d.accent, style = TextStyle(fontFamily = JetBrainsMono, fontSize = 15.sp))
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        textStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp, color = d.fg),
                        cursorBrush = SolidColor(d.accent),
                        maxLines = 5,
                        decorationBox = { inner ->
                            Box {
                                if (input.isBlank()) {
                                    Text(
                                        "descreve a tarefa de código…",
                                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp),
                                        color = d.muted.copy(alpha = 0.6f),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    val pressScale by animateFloatAsState(
                        targetValue = if (vm.streaming) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
                        label = "sendScale",
                    )
                    Surface(
                        onClick = { if (vm.streaming) vm.stopGen() else if (input.isNotBlank()) { vm.send(input); input = "" } },
                        shape = RoundedCornerShape(50),
                        color = if (vm.streaming) d.panel else d.accent,
                        contentColor = if (vm.streaming) d.muted else (if (d.accent == Color.White) Color.Black else Color.White),
                        modifier = Modifier.size(42.dp).scale(pressScale),
                    ) {
                        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                if (vm.streaming) Icons.Filled.Stop else Icons.Filled.ArrowUpward,
                                contentDescription = if (vm.streaming) "parar" else "enviar",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(d.bg),
        ) {
            // banner de abertura (a homenagem às CLIs de verdade)
            if (vm.msgs.isEmpty()) {
                Text(
                    d.banner,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp),
                    color = d.muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            vm.streamNote?.let { note ->
                Text(
                    note,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                    color = d.accent2,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            ) {
                itemsIndexed(vm.msgs) { i, msg ->
                    CodeMsg(msg, d, isFirst = i == 0)
                }
                vm.pendingApproval?.let { ap ->
                    item {
                        ApprovalCard(
                            commands = ap.commands,
                            d = d,
                            onApprove = { vm.approveCmd(true) },
                            onDeny = { vm.approveCmd(false) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeMsg(msg: ChatMsg, d: com.suxddev.axion.theme.CodeDesignSpec, isFirst: Boolean) {
    Column(Modifier.padding(vertical = 6.dp)) {
        if (msg.role == "user") {
            Text(
                "❯ ${msg.content}",
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = d.accent,
            )
        } else {
            if (msg.resumed) {
                Text(
                    "⤾ stream retomado",
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                    color = d.accent2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            if (msg.reasoning.isNotBlank()) {
                Text(
                    "· raciocínio\n${msg.reasoning}",
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.sp),
                    color = d.muted,
                )
            }
            if (msg.content.isNotBlank() || !msg.done) {
                Text(
                    text = msg.content.ifBlank { "…" } + if (!msg.done) "▌" else "",
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp, lineHeight = 20.sp),
                    color = d.fg,
                )
            }
            // blocos de comando RUN: — saída de terminal de verdade no meio da resposta
            msg.cmds.forEach { cmd ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .then(
                            if (d.boxed) {
                                Modifier.border(1.dp, d.border, RoundedCornerShape(d.radius.dp))
                            } else {
                                Modifier
                            },
                        )
                        .background(d.panel, RoundedCornerShape(d.radius.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        "$ ${cmd.cmd}",
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = if (cmd.blocked) d.err else d.accent,
                    )
                    if (cmd.blocked && cmd.why.isNotBlank()) {
                        Text("⊘ ${cmd.why}", style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp), color = d.err)
                    }
                    if (cmd.out.isNotBlank()) {
                        Text(
                            cmd.out.trim(),
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 15.sp),
                            color = d.muted,
                        )
                    }
                    if (cmd.err.isNotBlank()) {
                        Text(
                            cmd.err.trim(),
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 15.sp),
                            color = d.err,
                        )
                    }
                    cmd.code?.let { code ->
                        Text(
                            "exit $code",
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                            color = if (code == 0) d.ok else d.err,
                        )
                    }
                }
            }
            if (msg.done && msg.model.isNotBlank()) {
                Text(
                    msg.model,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                    color = d.muted.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** aprovação ✓/✗ do RUN: — desenhada pelo canvas do design ativo */
@Composable
fun ApprovalCard(
    commands: List<String>,
    d: com.suxddev.axion.theme.CodeDesignSpec,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, d.accent, RoundedCornerShape(d.radius.dp))
            .background(d.panel, RoundedCornerShape(d.radius.dp))
            .padding(12.dp),
    ) {
        Text(
            "aprovar execução?",
            style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 13.sp),
            color = d.accent,
        )
        commands.forEach { cmd ->
            Text("RUN: $cmd", style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp), color = d.fg)
        }
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onApprove,
                color = d.ok.copy(alpha = 0.18f),
                contentColor = d.ok,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "✓ aprovar",
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Surface(
                onClick = onDeny,
                color = d.err.copy(alpha = 0.18f),
                contentColor = d.err,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "✗ negar",
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
