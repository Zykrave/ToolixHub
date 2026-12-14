package com.zykrave.toolixhub.ui.screens.tools.image

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zykrave.toolixhub.ui.components.EmptyStateView
import com.zykrave.toolixhub.ui.components.ToolixCard
import com.zykrave.toolixhub.ui.components.ToolixToolScaffold
import com.zykrave.toolixhub.util.ImageUtils
import com.zykrave.toolixhub.util.MediaSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

private data class ExifEntry(val label: String, val value: String)

@Composable
fun ExifRemoverScreen(
    onBack: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceMimeType by remember { mutableStateOf<String?>(null) }
    var exifEntries by remember { mutableStateOf<List<ExifEntry>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    fun performSave(bmp: Bitmap, mime: String?) {
        if (isSaving) return
        isSaving = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val stream = ByteArrayOutputStream()
                    val (ext, outMime) = when {
                        mime.equals("image/png", ignoreCase = true) -> {
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                            "png" to "image/png"
                        }
                        mime.equals("image/webp", ignoreCase = true) -> {
                            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Bitmap.CompressFormat.WEBP_LOSSLESS
                            } else {
                                @Suppress("DEPRECATION")
                                Bitmap.CompressFormat.WEBP
                            }
                            bmp.compress(format, 100, stream)
                            "webp" to "image/webp"
                        }
                        else -> {
                            val source = ImageUtils.flattenAlphaOnWhite(bmp)
                            source.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                            "jpg" to "image/jpeg"
                        }
                    }
                    val bytes = stream.toByteArray()
                    val fileName = "ToolixHub_Clean_${System.currentTimeMillis()}.$ext"
                    MediaSaver.saveBytesToGallery(context, bytes, fileName, outMime)
                } catch (e: OutOfMemoryError) {
                    false
                } catch (e: Exception) {
                    false
                }
            }
            val msg = if (saved) "Saved to Pictures/ToolixHub" else "Failed to save image"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            isSaving = false
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            previewBitmap?.let { performSave(it, sourceMimeType) }
        } else {
            Toast.makeText(context, "Storage permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveCleanCopy() {
        val bmp = previewBitmap ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            performSave(bmp, sourceMimeType)
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                performSave(bmp, sourceMimeType)
            } else {
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || isLoading) return@rememberLauncherForActivityResult
        isLoading = true
        errorMessage = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Triple(null, null, "Could not read selected file.")

                    val detectedMime = ImageUtils.detectMimeType(context, uri, rawBytes)
                    if (isAnimatedImage(rawBytes, detectedMime)) {
                        return@withContext Triple(null, null, "GIF and animated images are not supported.")
                    }

                    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        ?: return@withContext Triple(null, null, "Could not decode image file.")
                    val oriented = ImageUtils.applyExifOrientation(rawBytes, decoded)
                    val entries = readExifEntries(rawBytes)
                    Triple(oriented, detectedMime to entries, null)
                } catch (e: OutOfMemoryError) {
                    Triple(null, null, "Image is too large to process in memory.")
                } catch (e: Exception) {
                    Triple(null, null, "Could not open or read image file.")
                }
            }

            val (bmp, meta, err) = result
            if (err != null) {
                previewBitmap = null
                sourceMimeType = null
                exifEntries = emptyList()
                errorMessage = err
            } else if (bmp != null && meta != null) {
                previewBitmap = bmp
                sourceMimeType = meta.first
                exifEntries = meta.second
                errorMessage = null
            }
            isLoading = false
        }
    }

    ToolixToolScaffold(
        title = "EXIF Remover",
        onBack = onBack,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ToolixCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Inspect & Strip Photo Metadata",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Button(
                        onClick = { documentPicker.launch(arrayOf("image/*")) },
                        enabled = !isLoading && !isSaving,
                        modifier = Modifier.fillMaxWidth().testTag("pick_image_exif_button")
                    ) {
                        Text(
                            when {
                                isLoading -> "Reading..."
                                previewBitmap == null -> "Pick Image File"
                                else -> "Choose Different Image"
                            }
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                ToolixCard(borderColor = MaterialTheme.colorScheme.error) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            val currentBitmap = previewBitmap
            if (currentBitmap == null && errorMessage == null) {
                EmptyStateView(
                    icon = Icons.Default.AddPhotoAlternate,
                    title = "No Image Selected",
                    subtitle = "Pick a photo to view readable EXIF metadata and save a clean copy"
                )
            } else if (currentBitmap != null) {
                ToolixCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Preview (${currentBitmap.width} × ${currentBitmap.height} px)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Image(
                            bitmap = currentBitmap.asImageBitmap(),
                            contentDescription = "Selected Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                ToolixCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "EXIF Metadata",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (exifEntries.isEmpty()) {
                            Text(
                                text = "No readable EXIF data found",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            exifEntries.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(0.42f)
                                    )
                                    Text(
                                        text = entry.value,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(0.58f)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { saveCleanCopy() },
                    enabled = !isSaving && !isLoading,
                    modifier = Modifier.fillMaxWidth().testTag("save_clean_image_button")
                ) {
                    Text(if (isSaving) "Saving..." else "Save to Gallery")
                }
            }
        }
    }
}

private fun isAnimatedImage(rawBytes: ByteArray, mimeType: String?): Boolean {
    if (mimeType.equals("image/gif", ignoreCase = true)) return true
    if (rawBytes.size >= 6) {
        val header = String(rawBytes, 0, 6, Charsets.US_ASCII)
        if (header == "GIF87a" || header == "GIF89a") return true
    }
    if (rawBytes.size >= 21) {
        val riff = String(rawBytes, 0, 4, Charsets.US_ASCII)
        val webp = String(rawBytes, 8, 4, Charsets.US_ASCII)
        val vp8x = String(rawBytes, 12, 4, Charsets.US_ASCII)
        if (riff == "RIFF" && webp == "WEBP" && vp8x == "VP8X") {
            val hasAnimationFlag = (rawBytes[20].toInt() and 0x02) != 0
            if (hasAnimationFlag) return true
        }
    }
    return false
}

private fun readExifEntries(rawBytes: ByteArray): List<ExifEntry> {
    val exif = try {
        ExifInterface(ByteArrayInputStream(rawBytes))
    } catch (e: Exception) {
        return emptyList()
    }

    val entries = mutableListOf<ExifEntry>()

    val latLong = FloatArray(2)
    @Suppress("DEPRECATION")
    if (exif.getLatLong(latLong)) {
        entries.add(
            ExifEntry(
                "GPS Location",
                String.format(Locale.US, "%.6f, %.6f", latLong[0], latLong[1])
            )
        )
    } else {
        val lat = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
        val lon = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
        if (!lat.isNullOrBlank() || !lon.isNullOrBlank()) {
            entries.add(ExifEntry("GPS Location", listOfNotNull(lat, lon).joinToString(", ")))
        }
    }

    val dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.takeIf { it.isNotBlank() }
        ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)?.takeIf { it.isNotBlank() }
        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.takeIf { it.isNotBlank() }
    if (dateTaken != null) {
        entries.add(ExifEntry("Date Taken", dateTaken))
    }

    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
    val camera = when {
        make.isNotEmpty() && model.isNotEmpty() -> {
            if (model.startsWith(make, ignoreCase = true)) model else "$make $model"
        }
        make.isNotEmpty() -> make
        model.isNotEmpty() -> model
        else -> ""
    }
    if (camera.isNotEmpty()) {
        entries.add(ExifEntry("Camera", camera))
    }

    exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        entries.add(ExifEntry("Software", it))
    }

    val orientationAttr = exif.getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_UNDEFINED
    )
    if (orientationAttr != ExifInterface.ORIENTATION_UNDEFINED) {
        val orientationLabel = when (orientationAttr) {
            ExifInterface.ORIENTATION_NORMAL -> "Normal"
            ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90°"
            ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
            ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270°"
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> "Flipped Horizontal"
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> "Flipped Vertical"
            ExifInterface.ORIENTATION_TRANSPOSE -> "Transpose"
            ExifInterface.ORIENTATION_TRANSVERSE -> "Transverse"
            else -> orientationAttr.toString()
        }
        entries.add(ExifEntry("Orientation", orientationLabel))
    }

    exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        val seconds = parseExifNumber(raw)
        val formatted = if (seconds != null && seconds > 0.0 && seconds < 1.0) {
            "1/${(1.0 / seconds).roundToInt()} s"
        } else if (seconds != null) {
            "${DecimalFormat("#.##", DecimalFormatSymbols(Locale.US)).format(seconds)} s"
        } else {
            "$raw s"
        }
        entries.add(ExifEntry("Exposure", formatted))
    }

    exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        val fNum = parseExifNumber(raw)
        val formatted = if (fNum != null) {
            "f/${DecimalFormat("#.##", DecimalFormatSymbols(Locale.US)).format(fNum)}"
        } else {
            "f/$raw"
        }
        entries.add(ExifEntry("Aperture", formatted))
    }

    @Suppress("DEPRECATION")
    exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        entries.add(ExifEntry("ISO", it))
    }

    exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        val focal = parseExifNumber(raw)
        val formatted = if (focal != null) {
            "${DecimalFormat("#.##", DecimalFormatSymbols(Locale.US)).format(focal)} mm"
        } else {
            "$raw mm"
        }
        entries.add(ExifEntry("Focal Length", formatted))
    }

    return entries
}

private fun parseExifNumber(raw: String): Double? {
    if (raw.contains("/")) {
        val parts = raw.split("/")
        if (parts.size == 2) {
            val num = parts[0].trim().toDoubleOrNull() ?: return null
            val den = parts[1].trim().toDoubleOrNull() ?: return null
            if (den != 0.0) return num / den
        }
    }
    return raw.toDoubleOrNull()
}
