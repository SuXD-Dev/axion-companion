package com.suxddev.axion.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.compose.runtime.remember
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.suxddev.axion.MainActivity
import com.suxddev.axion.api.AxionApi
import com.suxddev.axion.data.SettingsStore
import com.suxddev.axion.data.TokenVault
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject

/**
 * Widget de saúde do axiond na home (Glance).
 * Lê o cache que o app grava a cada poll de /api/health (12s com o app aberto);
 * o botão ↻ busca na hora. Sem token na tela — só status.
 *
 * Honestidade do status: o cache velho (2 min+) NÃO conta como "online" — mostra
 * "há HH:mm"; e quando o ↻ falha, grava marca "offline" em vez de exibir status falso.
 */
class AxionHealthWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = SettingsStore(context)
        val cached = store.lastHealth()
        provideContent {
            GlanceTheme {
                WidgetContent(cached)
            }
        }
    }
}

@Composable
private fun WidgetContent(cached: String?) {
    val j = cached?.let {
        try {
            JSONObject(it)
        } catch (e: Exception) {
            null
        }
    }
    val now = remember { System.currentTimeMillis() }
    val markedOffline = j?.optBoolean("offline") == true
    val updated = j?.optLong("ts", 0L) ?: 0L
    // sem refresh há 2 min+ (app fechado, daemon parado) = informação velha, não "online"
    val stale = updated <= 0L || now - updated > 120_000L
    val online = j != null && !markedOffline && !stale
    val time = if (updated > 0) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(updated)) else "—"

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(GlanceTheme.colors.surface)
            .cornerRadius(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Axion",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                ),
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
            )
            Spacer(GlanceModifier.width(8.dp))
            Text(
                when {
                    j == null -> "● sem dados"
                    markedOffline -> "● offline"
                    stale -> "● há $time"
                    else -> "● online"
                },
                style = TextStyle(
                    color = if (online) GlanceTheme.colors.primary else GlanceTheme.colors.error,
                    fontSize = 12.sp,
                ),
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                "↻",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 18.sp),
                modifier = GlanceModifier.clickable(actionRunCallback<RefreshHealthAction>()),
            )
        }
        Text(
            when {
                j == null -> "abre o app ou toca ↻"
                markedOffline -> "o daemon parou de responder"
                else -> j.optString("model", "modelo ?")
            },
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp),
            maxLines = 1,
        )
        Text(
            if (j != null && !markedOffline) {
                "v${j.optString("version")} · ${j.optInt("threads")} threads" +
                    (if (j.optBoolean("busy")) " · gerando…" else "") + " · $time"
            } else {
                "o daemon pode estar parado"
            },
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
            maxLines = 1,
        )
    }
}

class RefreshHealthAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: androidx.glance.action.ActionParameters) {
        val store = SettingsStore(context)
        val api = AxionApi(
            tokenProvider = { TokenVault.load(context) },
            baseUrl = store.current().baseUrl,
        )
        try {
            val h = api.health()
            val j = JSONObject()
                .put("version", h.version)
                .put("model", h.model)
                .put("threads", h.threads)
                .put("os", h.os)
                .put("busy", h.busy)
                .put("ts", System.currentTimeMillis())
            store.setLastHealth(j.toString())
        } catch (e: Exception) {
            // offline DE VERDADE: grava a marca para o widget não ficar "online" pra sempre
            try {
                store.setLastHealth(
                    JSONObject()
                        .put("offline", true)
                        .put("ts", System.currentTimeMillis())
                        .toString(),
                )
            } catch (e2: Exception) {
                // keystore/datastore indisponível: mantém o que tinha
            }
        }
        AxionHealthWidget().update(context, glanceId)
    }
}

class AxionHealthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AxionHealthWidget()
}
