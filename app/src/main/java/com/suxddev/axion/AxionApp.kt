package com.suxddev.axion

import android.app.Application
import android.util.Log
import java.io.File

/**
 * Application — v2.1.1: rede de segurança para diagnóstico.
 *
 * Qualquer exception NÃO-tratada deixa o stacktrace COMPLETO em
 * `files/last_crash.txt` (a última sempre sobrescreve): puxe com gerenciador
 * de arquivos com root ou `adb pull` e o crash do aparelho vira um bug
 * reproduzível aqui. O handler padrão do Android continua no controle —
 * o dialog "keep stopping" aparece igual, nada é engolido em silêncio.
 */
class AxionApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val systemHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                // Versão vem do BuildConfig — nunca mais hardcode que envelhece
                // e confunde o diagnóstico (o log do v2.1.1 já me ensinou).
                File(filesDir, "last_crash.txt").writeText(
                    "time=${System.currentTimeMillis()}\n" +
                        "thread=${t.name}\n" +
                        "app=${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})\n\n" +
                        Log.getStackTraceString(e),
                )
            } catch (_: Exception) {
                // sem espaço/perm: segue a vida, o sistema mostra o crash
            }
            systemHandler?.uncaughtException(t, e)
        }
    }
}
