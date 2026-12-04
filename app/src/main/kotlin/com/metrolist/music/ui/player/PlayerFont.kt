@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.metrolist.music.ui.player

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.utils.safeDataStoreEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

val PlayerFontRegularKey = stringPreferencesKey("PlayerFontRegularPath")
val PlayerFontBoldKey = stringPreferencesKey("PlayerFontBoldPath")

private fun buildPlayerFontFamily(
    regularPath: String,
    boldPath: String,
): FontFamily? {
    val fonts = mutableListOf<Font>()
    regularPath
        .takeIf { it.isNotBlank() }
        ?.let { File(it) }
        ?.takeIf { it.exists() }
        ?.let { fonts.add(Font(it, FontWeight.Normal)) }
    boldPath
        .takeIf { it.isNotBlank() }
        ?.let { File(it) }
        ?.takeIf { it.exists() }
        ?.let { fonts.add(Font(it, FontWeight.Bold)) }
    return if (fonts.isEmpty()) null else FontFamily(fonts)
}

private fun Typography.withFontFamily(family: FontFamily): Typography =
    copy(
        displayLarge = displayLarge.copy(fontFamily = family),
        displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family),
    )

@Composable
fun PlayerFontProvider(content: @Composable () -> Unit) {
    val regularPath by rememberPreference(PlayerFontRegularKey, "")
    val boldPath by rememberPreference(PlayerFontBoldKey, "")
    val family =
        remember(regularPath, boldPath) {
            runCatching { buildPlayerFontFamily(regularPath, boldPath) }.getOrNull()
        }
    val base = MaterialTheme.typography
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = if (family != null) base.withFontFamily(family) else base,
        content = content,
    )
}

private fun importFont(
    context: Context,
    uri: Uri,
    slot: String,
): String? {
    val dir = File(context.filesDir, "fonts").apply { mkdirs() }
    val displayName =
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: "font.ttf"
    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val target = File(dir, "${slot}__${System.currentTimeMillis()}__$safeName")
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
    }.onFailure {
        target.delete()
        return null
    }
    val valid = runCatching { Typeface.Builder(target).build() != null }.getOrDefault(false)
    if (!valid) {
        target.delete()
        return null
    }
    dir.listFiles()
        ?.filter { it.name.startsWith("${slot}__") && it != target }
        ?.forEach { it.delete() }
    return target.absolutePath
}

private fun fontLabel(path: String): String =
    if (path.isBlank()) "Bawaan" else File(path).name.substringAfterLast("__")

@Composable
fun PlayerFontDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val regularPath by rememberPreference(PlayerFontRegularKey, "")
    val boldPath by rememberPreference(PlayerFontBoldKey, "")

    fun save(
        key: Preferences.Key<String>,
        value: String,
    ) {
        scope.launch {
            context.safeDataStoreEdit { settings -> settings[key] = value }
        }
    }

    fun pickResult(
        uri: Uri?,
        slot: String,
        key: Preferences.Key<String>,
    ) {
        if (uri == null) return
        scope.launch {
            val path = withContext(Dispatchers.IO) { importFont(context, uri, slot) }
            if (path != null) {
                save(key, path)
            } else {
                Toast.makeText(context, "File font tidak valid (gunakan TTF atau OTF)", Toast.LENGTH_LONG).show()
            }
        }
    }

    val pickRegular =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pickResult(uri, "regular", PlayerFontRegularKey)
        }
    val pickBold =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pickResult(uri, "bold", PlayerFontBoldKey)
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Font pemutar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FontSlotRow(
                    title = "Reguler",
                    label = fontLabel(regularPath),
                    onPick = { pickRegular.launch(arrayOf("*/*")) },
                    onClear = if (regularPath.isNotBlank()) ({ save(PlayerFontRegularKey, "") }) else null,
                )
                FontSlotRow(
                    title = "Tebal (opsional)",
                    label = fontLabel(boldPath),
                    onPick = { pickBold.launch(arrayOf("*/*")) },
                    onClear = if (boldPath.isNotBlank()) ({ save(PlayerFontBoldKey, "") }) else null,
                )
                Text(
                    text = "Kosongkan Tebal untuk memakai satu font di semua teks. Format TTF atau OTF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    save(PlayerFontRegularKey, "")
                    save(PlayerFontBoldKey, "")
                },
            ) { Text("Reset") }
        },
    )
}

@Composable
private fun FontSlotRow(
    title: String,
    label: String,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Column {
        Text(text = title, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onPick) { Text("Pilih") }
            if (onClear != null) {
                TextButton(onClick = onClear) { Text("Hapus") }
            }
        }
    }
}
