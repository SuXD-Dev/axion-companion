package com.suxddev.axion.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.suxddev.axion.MainActivity
import com.suxddev.axion.R
import com.suxddev.axion.api.AxionApi
import com.suxddev.axion.data.SettingsStore
import com.suxddev.axion.data.TokenVault
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Widget de saúde do axiond na home (v2.1.1) — RemoteViews CLÁSSICO, zero Compose.
 *
 * POR QUÊ o Glance foi embora (o crash da v2.1.0): o Glance 1.2.0 compõe o widget
 * usando o runtime do Compose empacotado no app. A v2.1.0 subiu o BOM para 2026.12
 * (Compose 1.13) para o M3 Expressive — e a combinação Glance 1.2 × Compose 1.13
 * quebra EM RUNTIME na composição do widget. O OneUI re-renderiza os widgets na
 * instalação e na abertura do app → o processo morre junto = "app crasha ao abrir".
 * RemoteViews não executa NENHUM bytecode do app dentro do launcher: à prova de
 * balas contra qualquer bump futuro de Compose.
 *
 * Comportamento (igual ao de antes):
 *  · lê o cache que o app grava a cada poll de /api/health (12s com o app aberto);
 *  · ↻ busca na hora (broadcast explícito ao próprio receiver);
 *  · falha do ↻ grava a marca "offline" em vez de exibir status falso;
 *  · cache velho (2 min+) NÃO conta como "online" — mostra "há HH:mm";
 *  · sem token na tela — só status.
 */
class AxionHealthWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                renderAll(context, manager)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val pending = goAsync()
            scope.launch {
                try {
                    refreshNow(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    /** Busca /api/health AGORA e grava o cache (mesma honestidade de sempre). */
    private suspend fun refreshNow(context: Context) {
        val store = SettingsStore(context)
        try {
            val api = AxionApi(
                tokenProvider = { TokenVault.load(context) },
                baseUrl = store.current().baseUrl,
            )
            val h = api.health()
            store.setLastHealth(
                JSONObject()
                    .put("version", h.version)
                    .put("model", h.model)
                    .put("threads", h.threads)
                    .put("os", h.os)
                    .put("busy", h.busy)
                    .put("ts", System.currentTimeMillis())
                    .toString(),
            )
        } catch (e: Exception) {
            // offline DE VERDADE: grava a marca para o widget não ficar "online" pra sempre
            try {
                store.setLastHealth(
                    JSONObject()
                        .put("offline", true)
                        .put("ts", System.currentTimeMillis())
                        .toString(),
                )
            } catch (_: Exception) {
                // keystore/datastore indisponível: mantém o que tinha
            }
        }
        renderAll(context, AppWidgetManager.getInstance(context))
    }

    private suspend fun renderAll(context: Context, manager: AppWidgetManager) {
        val ids = manager.getAppWidgetIds(ComponentName(context, AxionHealthWidgetReceiver::class.java))
        val cached = try {
            SettingsStore(context).lastHealth()
        } catch (e: Exception) {
            null
        }
        for (id in ids) manager.updateAppWidget(id, render(context, cached))
    }

    private fun render(context: Context, cached: String?): RemoteViews {
        val j = cached?.let { runCatching { JSONObject(it) }.getOrNull() }
        val now = System.currentTimeMillis()
        val markedOffline = j?.optBoolean("offline") == true
        val updated = j?.optLong("ts", 0L) ?: 0L
        val stale = updated <= 0L || now - updated > 120_000L
        val online = j != null && !markedOffline && !stale
        val time = if (updated > 0) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(updated)) else "—"

        val views = RemoteViews(context.packageName, R.layout.widget_health)
        views.setTextViewText(
            R.id.widget_dot,
            when {
                j == null -> "● sem dados"
                markedOffline -> "● offline"
                stale -> "● há $time"
                else -> "● online"
            },
        )
        views.setTextColor(R.id.widget_dot, if (online) COLOR_OK else COLOR_BAD)
        views.setTextViewText(
            R.id.widget_line2,
            when {
                j == null -> "abre o app ou toca ↻"
                markedOffline -> "o daemon parou de responder"
                else -> j.optString("model", "modelo ?")
            },
        )
        views.setTextViewText(
            R.id.widget_line3,
            if (j != null && !markedOffline) {
                "v${j.optString("version")} · ${j.optInt("threads")} threads" +
                    (if (j.optBoolean("busy")) " · gerando…" else "") + " · $time"
            } else {
                "o daemon pode estar parado"
            },
        )
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        views.setOnClickPendingIntent(
            R.id.widget_refresh,
            PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, AxionHealthWidgetReceiver::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        return views
    }

    companion object {
        private const val ACTION_REFRESH = "com.suxddev.axion.widget.REFRESH"
        private val COLOR_OK: Int = 0xFF66DA85.toInt()
        private val COLOR_BAD: Int = 0xFFFF7777.toInt()

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
