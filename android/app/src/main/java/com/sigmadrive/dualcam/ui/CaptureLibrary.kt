package com.sigmadrive.dualcam.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CaptureMedia(val uri: Uri, val video: Boolean, val id: Long, val dateAdded: Long)

/** Only app-created, published files in DCIM/dualCam are visible to this screen. */
class CaptureLibrary(private val context: Context) {
    suspend fun list(): List<CaptureMedia> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val result = mutableListOf<CaptureMedia>()
        for ((collection, video) in listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true,
        )) {
            val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED)
            val where = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            resolver.query(collection, columns, where, arrayOf("DCIM/dualCam/"), null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    result += CaptureMedia(Uri.withAppendedPath(collection, id.toString()), video, id, cursor.getLong(1))
                }
            }
        }
        result.sortedWith(compareByDescending<CaptureMedia> { it.dateAdded }.thenByDescending { it.id })
    }

    suspend fun thumbnail(item: CaptureMedia, size: Int = 256): Bitmap? = withContext(Dispatchers.IO) {
        try { context.contentResolver.loadThumbnail(item.uri, Size(size, size), null) }
        catch (_: Exception) { null }
    }

    suspend fun delete(item: CaptureMedia): Boolean = withContext(Dispatchers.IO) {
        try { context.contentResolver.delete(item.uri, null, null) > 0 }
        catch (_: Exception) { false }
    }
}

@Composable
fun LibraryThumbnail(item: CaptureMedia?, library: CaptureLibrary, onClick: () -> Unit) {
    val bitmap by produceState<Bitmap?>(null, item?.uri) {
        value = item?.let { library.thumbnail(it) }
    }
    Box(
        Modifier.size(52.dp).background(Color.DarkGray, RoundedCornerShape(9.dp))
            .clickable(enabled = item != null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) Image(bitmap!!.asImageBitmap(), "Last capture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text("▧", color = Color.White)
        if (item?.video == true) Text("▶", color = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
    }
}

@Composable
fun CaptureViewer(
    items: List<CaptureMedia>,
    initial: CaptureMedia,
    library: CaptureLibrary,
    onClose: () -> Unit,
    onDeleted: (CaptureMedia) -> Unit,
) {
    val context = LocalContext.current
    var current by remember { mutableIntStateOf(items.indexOfFirst { it.uri == initial.uri }.coerceAtLeast(0)) }
    var confirmDelete by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    val item = items.getOrNull(current)
    BackHandler(onBack = onClose)
    if (item == null) { LaunchedEffect(Unit) { onClose() }; return }
    val bitmap by produceState<Bitmap?>(null, item.uri) { value = library.thumbnail(item, 1400) }
    var drag by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onClose) { Text("‹ Camera") }
            Text("${current + 1} / ${items.size}", color = Color.White)
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().pointerInput(items.size, current) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> drag += amount },
                    onDragEnd = {
                        if (drag < -70) current = (current + 1).coerceAtMost(items.lastIndex)
                        if (drag > 70) current = (current - 1).coerceAtLeast(0)
                        drag = 0f; playing = false
                    },
                )
            }, contentAlignment = Alignment.Center,
        ) {
            if (playing && item.video) {
                key(item.uri) {
                    AndroidView(
                        factory = { ctx -> VideoView(ctx).apply {
                            setVideoURI(item.uri)
                            setOnPreparedListener { player -> player.isLooping = false; start() }
                        } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                bitmap?.let { Image(it.asImageBitmap(), "Capture", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                if (item.video) Button(onClick = { playing = true }) { Text("▶ Play") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = if (item.video) "video/mp4" else "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, item.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, "Share capture"))
            }) { Text("Share") }
            TextButton(onClick = {
                val intent = Intent(Intent.ACTION_EDIT).apply {
                    setDataAndType(item.uri, if (item.video) "video/mp4" else "image/jpeg")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                }
                try { context.startActivity(intent) }
                catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(context, "No editor installed", android.widget.Toast.LENGTH_SHORT).show()
                }
            }) { Text("Edit") }
            TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete capture?") },
        text = { Text("This removes it from the device gallery too.") },
        confirmButton = { TextButton(onClick = {
            confirmDelete = false
            // The caller refreshes after the MediaStore operation finishes.
            onDeleted(item)
        }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}
