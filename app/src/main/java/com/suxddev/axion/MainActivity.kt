package com.suxddev.axion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import com.suxddev.axion.theme.AxionTheme
import com.suxddev.axion.theme.LocalGlassConfig
import com.suxddev.axion.ui.AppRoot
import com.suxddev.axion.vm.AxionViewModel

class MainActivity : ComponentActivity() {
    private val vm: AxionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val s = vm.settings
            AxionTheme(
                skin = s.skin,
                monet = s.monet,
                glassEnabled = s.glass,
                axionCores = s.axionCores,
            ) {
                CompositionLocalProvider(LocalGlassConfig provides s.glassCfg) {
                    AppRoot(vm)
                }
            }
        }
    }
}
