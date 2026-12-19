package com.suxddev.axion.terminal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * TERMINAL (v2.1) — o parse de ANSI é PURO (testável no JVM sem Android):
 *
 *  · AnsiStreamParser.Feeder.feed(chunk) — máquina de estados que engole escapes
 *    CSI/OSC CORTADOS NO MEIO (stream chega picado), aplica SGR (cores 30-37/90-97,
 *    bold/dim) e devolve LINHAS prontas; estilo atravessa chunks e linhas;
 *  · LocalShell — sh de verdade via ProcessBuilder no sandbox do app.
 *
 * O terminal REMOTO (PTY do axiond, /api/term) usa o MESMO parser: a saída
 * do PTY é alimentada em feed() e renderiza igual — da web pro app, um cérebro.
 */
object AnsiStreamParser {

    /** Pedaço estilizado de uma linha (fg = índice ANSI 0-15 · null = padrão). */
    data class Span(val text: String, val fg: Int?, val bold: Boolean, val dim: Boolean)

    /** Linha pronta (o \n já foi consumido). */
    data class TLine(val spans: List<Span>)

    /** Parser incremental: jogue chunks, receba linhas completas. */
    class Feeder {
        private val buf = StringBuilder()
        private val line = ArrayList<Span>()
        private var fg: Int? = null
        private var bold = false
        private var dim = false

        /** estilo atual → span (merge com o anterior quando o estilo é igual) */
        private fun push(text: String) {
            if (text.isEmpty()) return
            val last = line.lastOrNull()
            if (last != null && last.fg == fg && last.bold == bold && last.dim == dim) {
                line[line.size - 1] = last.copy(text = last.text + text)
            } else {
                line.add(Span(text, fg, bold, dim))
            }
        }

        private fun newline(out: MutableList<TLine>) {
            out.add(TLine(ArrayList(line)))
            line.clear()
        }

        /** Consome um chunk (pode CORTAR um escape no meio) e devolve as linhas que fecharam. */
        fun feed(chunk: String): List<TLine> {
            val out = ArrayList<TLine>()
            buf.append(chunk)
            val s = buf
            var i = 0
            while (i < s.length) {
                val ch = s[i]
                if (ch == '\u001B') {
                    // OSC (título etc.): termina no BEL ou ST — pode NÃO ter chegado ainda
                    if (i + 1 >= s.length) break
                    when (s[i + 1]) {
                        ']' -> {
                            val bel = s.indexOf("\u0007", i)
                            val st = s.indexOf("\u001B\\", i)
                            val stop = listOf(bel, st).filter { it >= 0 }.minOrNull()
                            if (stop == null) break
                            push(s.substring(0, i))
                            s.delete(0, stop + 1)
                            i = 0
                            continue
                        }
                        '[' -> {
                            var j = i + 2
                            while (j < s.length && !isFinalByte(s[j])) j++
                            if (j >= s.length) break                 // CSI cortado: espera
                            val finalByte = s[j]
                            val seq = s.substring(i + 2, j)
                            push(s.substring(0, i))   // texto ANTES do escape vira span primeiro
                            s.delete(0, j + 1)
                            if (finalByte == 'm') applySgr(seq)
                            i = 0
                            continue
                        }
                        else -> {                                      // ESC solto: descarta o par
                            push(s.substring(0, i))
                            s.delete(0, i + 2)
                            i = 0
                            continue
                        }
                    }
                }
                when (ch) {
                    '\n' -> {
                        push(s.substring(0, i))
                        newline(out)
                        s.delete(0, i + 1)
                        i = 0
                    }
                    '\r' -> s.deleteCharAt(i)                          // PTY manda \r\n — só \n basta
                    else -> i++
                }
            }
            // resto sem \n: texto pendente vira span corrente; escape INCOMPLETO
            // no fim do chunk fica no buffer esperando o resto (nunca vira texto)
            if (s.isNotEmpty()) {
                val escIdx = s.lastIndexOf('\u001B')
                val cut = if (escIdx >= 0) escIdx else s.length
                if (cut > 0) {
                    push(s.substring(0, cut))
                    s.delete(0, cut)
                }
            }
            return out
        }

        private fun isFinalByte(c: Char): Boolean = c in '@'..'~'

        /** aplica SGR (cores/estilos que aparecem em ls, grep, prompt colorido…) */
        private fun applySgr(seq: String) {
            for (p in seq.split(';')) {
                val n = p.toIntOrNull() ?: continue
                when {
                    n == 0 -> { fg = null; bold = false; dim = false }
                    n == 1 -> bold = true
                    n == 2 -> dim = true
                    n == 22 -> { bold = false; dim = false }
                    n in 30..37 -> fg = n - 30
                    n == 39 -> fg = null
                    n in 90..97 -> fg = n - 90 + 8
                    n in 40..47 || n in 100..107 -> { /* bg: ignorado (o tema do app manda) */ }
                }
            }
        }
    }
}

/** Cores ANSI 0-15 sobre o tema do terminal (dark de OneUI-ish: leitura acima de tudo). */
fun ansiColor(idx: Int?, base: Long): Long? {
    val palette = longArrayOf(
        0xFF9BA3AF, 0xFFE06C60, 0xFF7EC699, 0xFFE5C07B,   // 30-33
        0xFF61AFEF, 0xFFC678DD, 0xFF56B6C2, 0xFFDCE3EE,   // 34-37
        0xFF5C6470, 0xFFE06C60, 0xFF7EC699, 0xFFE5C07B,   // 90-93 (bright)
        0xFF61AFEF, 0xFFC678DD, 0xFF56B6C2, 0xFFFFFFFF,   // 94-97
    )
    val i = idx?.coerceIn(0, 15) ?: return null
    return palette[i]
}

/**
 * Shell LOCAL do app (sh do sistema no sandbox — sem root, sem Termux: o que
 * o Android deixa). O remoto via PTY do axiond continua sendo o modo cheio;
 * isto é o fallback offline e o modo de demonstração.
 */
class LocalShell(private val onLine: (AnsiStreamParser.TLine) -> Unit) {
    private var process: Process? = null
    var alive by mutableStateOf(false)
        private set
    private val feeder = AnsiStreamParser.Feeder()

    suspend fun start(): Boolean = withContext(Dispatchers.IO) {
        try {
            val p = ProcessBuilder("sh").redirectErrorStream(true).start()
            process = p
            alive = true
            val reader = BufferedReader(InputStreamReader(p.inputStream, Charsets.UTF_8))
            val pump = Thread {
                try {
                    val cbuf = CharArray(2048)
                    while (true) {
                        val n = reader.read(cbuf)
                        if (n < 0) break
                        if (n > 0) feeder.feed(String(cbuf, 0, n)).forEach(onLine)
                    }
                } catch (e: Exception) {
                    // stream fechou: fim
                } finally {
                    alive = false
                }
            }
            pump.isDaemon = true
            pump.start()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun write(data: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val p = process ?: return@withContext false
            p.outputStream.write(data.toByteArray(Charsets.UTF_8))
            p.outputStream.flush()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun stop() {
        alive = false
        try {
            process?.destroy()
        } catch (e: Exception) {
        }
    }
}
