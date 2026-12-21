package io.github.rayanekch.matoub.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** A file the app wants to write to a user-chosen location through the Storage Access Framework. */
class SaveFile(
    val filename: String,
    val mime: String,
    val bytes: ByteArray,
    val successMessage: String,
)

/**
 * Returns a `(SaveFile) -> Unit` that opens Android's document picker and writes the bytes there.
 * Parses every download the site offers: .txt, .lrc, .zip, .m3u, .json and .png.
 */
@Composable
fun rememberFileSaver(
    onSaved: (String) -> Unit,
    onError: (String) -> Unit,
    onCancelled: (() -> Unit)? = null,
): (SaveFile) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<SaveFile?>(null) }

    fun finish(uri: Uri?) {
        val file = pending
        pending = null
        if (uri == null) {
            onCancelled?.invoke()
            return
        }
        if (file == null) return
        try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("Flux indisponible")
            stream.use { it.write(file.bytes) }
            onSaved(file.successMessage)
        } catch (_: Throwable) {
            onError("Impossible d’enregistrer le fichier.")
        }
    }

    val textLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { finish(it) }
    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { finish(it) }
    val m3uLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { finish(it) }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { finish(it) }
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { finish(it) }

    return remember(
        textLauncher,
        zipLauncher,
        m3uLauncher,
        jsonLauncher,
        pngLauncher,
    ) {
        { file ->
            pending = file
            when {
                file.mime == "application/zip" -> zipLauncher.launch(file.filename)
                file.mime == "audio/x-mpegurl" -> m3uLauncher.launch(file.filename)
                file.mime == "application/json" -> jsonLauncher.launch(file.filename)
                file.mime == "image/png" -> pngLauncher.launch(file.filename)
                else -> textLauncher.launch(file.filename)
            }
        }
    }
}
