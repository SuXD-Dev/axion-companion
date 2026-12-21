package com.suxddev.axion.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect as LE
import com.suxddev.axion.vm.AxionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Wallpapers (v2.4) — a mesma "nuvem pessoal" do site, agora no app:
 * lista os wallpapers que moram no ~/Axion/wallpapers do axiond, envia novos
 * da galeria (PNG/JPEG/WEBP), apaga e extrai a paleta Monet AXION por visão.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpapersSheet(vm: AxionViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            try {
                val arr = vm.api.wallpapers()
                items = buildList { for (i in 0 until arr.length()) add(arr.getJSONObject(i)) }
                error = null
            } catch (e: Exception) {
                error = e.message ?: "sem conexão com o axiond"
            }
        }
    }
    LaunchedEffect(Unit) { reload() }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                if (bytes == null) throw Exception("não consegui ler a imagem")
                val name = queryDisplayName(context, uri) ?: "wallpaper"
                vm.api.uploadWallpaper(name, bytes)
                vm.showToast("wallpaper enviado ✓")
                reload()
            } catch (e: Exception) {
                vm.showToast(e.message ?: "falha no upload")
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Wallpapers", style = MaterialTheme.typography.titleLarge)
            Text(
                "mora no ~/Axion do aparelho — o site e o app leem os mesmos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        pick.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    enabled = !busy,
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null, Modifier.size(18.dp))
                    Text("  enviar da galeria")
                }
                if (busy) CircularProgressIndicator(Modifier.size(20.dp))
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                items(items) { w ->
                    val id = w.optString("id")
                    val url = w.optString("url")
                    ListItem(
                        leadingContent = {
                            Thumb(vm = vm, path = url, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                        },
                        headlineContent = { Text(w.optString("name", "wallpaper")) },
                        supportingContent = { Text("${w.optLong("bytes") / 1024} KB") },
                        trailingContent = {
                            Row {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                vm.applyWallpaperPaletteById(id)
                                            } catch (e: Exception) {
                                                vm.showToast(e.message ?: "falha na paleta")
                                            }
                                        }
                                    },
                                    enabled = !busy,
                                ) { Icon(Icons.Filled.Palette, contentDescription = "extrair paleta") }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                vm.api.deleteWallpaper(id)
                                                reload()
                                            } catch (e: Exception) {
                                                vm.showToast(e.message ?: "falha ao apagar")
                                            }
                                        }
                                    },
                                ) { Icon(Icons.Filled.Delete, contentDescription = "apagar") }
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** miniatura: baixa o wallpaper do axiond (com o token) e decodifica — sem lib externa. */
@Composable
private fun Thumb(vm: AxionViewModel, path: String, modifier: Modifier = Modifier) {
    var bmp by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LE(path) {
        val b = withContext(Dispatchers.IO) {
            try {
                val bytes = vm.api.fetchBytes(path)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (e: Exception) {
                null
            }
        }
        bmp = b
    }
    if (bmp != null) {
        Image(bitmap = bmp!!.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        androidx.compose.foundation.Canvas(modifier) {}
    }
}

private fun queryDisplayName(context: android.content.Context, uri: android.net.Uri): String? =
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    } catch (e: Exception) {
        null
    }
