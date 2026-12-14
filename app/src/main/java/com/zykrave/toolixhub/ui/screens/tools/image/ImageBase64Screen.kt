package com.zykrave.toolixhub.ui.screens.tools.image

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.zykrave.toolixhub.ui.components.ResultCard
import com.zykrave.toolixhub.ui.components.ToolixCard
import com.zykrave.toolixhub.ui.components.ToolixToolScaffold
import com.zykrave.toolixhub.util.ImageUtils
import com.zykrave.toolixhub.util.MediaSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun ImageBase64Screen(
    onBack: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Image to Base64", "Base64 to Image")
    val scrollStates = List(tabs.size) { rememberScrollState() }

    var base64String by remember { mutableStateOf("") }
    var mimeType by remember { mutableStateOf("image/jpeg") }
    var includeDataUriPrefix by remember { mutableStateOf(true) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var inputBase64 by remember { mutableStateOf("") }
    var decodedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var decodedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var decodedMimeType by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ToolixToolScaffold(
        title = "Image Base64 Converter",
        onBack = onBack,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollStates[selectedTab])
                    .padding(16.dp)
            ) {
                if (selectedTab == 0) {
                    ImageToBase64View(
                        base64String = base64String,
                        mimeType = mimeType,
                        includeDataUriPrefix = includeDataUriPrefix,
                        onIncludeDataUriPrefixChange = { includeDataUriPrefix = it },
                        loadedBitmap = loadedBitmap,
                        onImageEncoded = { encoded, detectedMime, bmp ->
                            base64String = encoded
                            mimeType = detectedMime
                            loadedBitmap = bmp
                        }
                    )
                } else {
                    Base64ToImageView(
                        inputBase64 = inputBase64,
                        onInputBase64Change = { inputBase64 = it },
                        decodedBitmap = decodedBitmap,
                        decodedBytes = decodedBytes,
                        decodedMimeType = decodedMimeType,
                        errorMessage = errorMessage,
                        onDecodeResult = { bmp, bytes, mime, err ->
                            decodedBitmap = bmp
                            decodedBytes = bytes
                            decodedMimeType = mime
                            errorMessage = err
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageToBase64View(
    base64String: String,
    mimeType: String,
    includeDataUriPrefix: Boolean,
    onIncludeDataUriPrefixChange: (Boolean) -> Unit,
    loadedBitmap: Bitmap?,
    onImageEncoded: (String, String, Bitmap?) -> Unit
) {
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val raw = stream.readBytes()
                    val detectedMime = ImageUtils.detectMimeType(context, it, raw) ?: "image/jpeg"
                    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                    val oriented = decoded?.let { b -> ImageUtils.applyExifOrientation(raw, b) }
                    val encoded = Base64.encodeToString(raw, Base64.NO_WRAP)
                    onImageEncoded(encoded, detectedMime, oriented)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not convert image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val finalString = if (includeDataUriPrefix && base64String.isNotEmpty()) {
        "data:$mimeType;base64,$base64String"
    } else {
        base64String
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToolixCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pick Image to Encode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = {
                        photoPicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_image_base64_button")
                ) {
                    Text(if (loadedBitmap == null) "Select Image from Gallery" else "Select Different Image")
                }

                if (base64String.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeDataUriPrefix, onCheckedChange = onIncludeDataUriPrefixChange)
                        Text("Include 'data:$mimeType;base64,' prefix")
                    }
                }
            }
        }

        if (base64String.isNotEmpty()) {
            loadedBitmap?.let { bmp ->
                ToolixCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Source Image (${bmp.width} × ${bmp.height} px)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Source",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }

            val previewStr = if (finalString.length > 200) finalString.take(200) + "..." else finalString
            ResultCard(
                label = "Base64 String (${finalString.length} characters)",
                value = previewStr,
                subtitle = "Click copy icon to copy complete ${finalString.length} chars to clipboard",
                onCopy = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Base64", finalString))
                    Toast.makeText(context, "Copied Base64 string to clipboard!", Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            EmptyStateView(
                icon = Icons.Default.AddPhotoAlternate,
                title = "No Image Encoded",
                subtitle = "Select any picture to generate its raw Base64 string"
            )
        }
    }
}

@Composable
private fun Base64ToImageView(
    inputBase64: String,
    onInputBase64Change: (String) -> Unit,
    decodedBitmap: Bitmap?,
    decodedBytes: ByteArray?,
    decodedMimeType: String?,
    errorMessage: String?,
    onDecodeResult: (Bitmap?, ByteArray?, String?, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    fun decode() {
        try {
            val clean = inputBase64.substringAfter("base64,").trim()
            if (clean.isBlank()) {
                onDecodeResult(null, null, null, "Please enter a base64 string.")
                return
            }
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                val detectedMime = boundsOpts.outMimeType?.takeIf { it.isNotBlank() }
                onDecodeResult(bmp, bytes, detectedMime, null)
            } else {
                onDecodeResult(null, null, null, "Invalid image data in Base64 string.")
            }
        } catch (e: Exception) {
            onDecodeResult(null, null, null, "Decode error: ${e.localizedMessage}")
        }
    }

    fun performSave(bmp: Bitmap, rawBytes: ByteArray, mime: String?) {
        if (isSaving) return
        isSaving = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                val (bytesToSave, ext, outMime) = when {
                    mime.equals("image/jpeg", ignoreCase = true) ->
                        Triple(rawBytes, "jpg", "image/jpeg")
                    mime.equals("image/png", ignoreCase = true) ->
                        Triple(rawBytes, "png", "image/png")
                    mime.equals("image/webp", ignoreCase = true) ->
                        Triple(rawBytes, "webp", "image/webp")
                    else -> {
                        val stream = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                        Triple(stream.toByteArray(), "png", "image/png")
                    }
                }
                val fileName = "ToolixHub_Base64_${System.currentTimeMillis()}.$ext"
                MediaSaver.saveBytesToGallery(context, bytesToSave, fileName, outMime)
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
            val bmp = decodedBitmap
            val bytes = decodedBytes
            if (bmp != null && bytes != null) {
                performSave(bmp, bytes, decodedMimeType)
            }
        } else {
            Toast.makeText(context, "Storage permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveDecodedImage() {
        val bmp = decodedBitmap ?: return
        val bytes = decodedBytes ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            performSave(bmp, bytes, decodedMimeType)
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                performSave(bmp, bytes, decodedMimeType)
            } else {
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToolixCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paste Base64 Image Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = inputBase64,
                    onValueChange = onInputBase64Change,
                    placeholder = { Text("data:image/png;base64,iVBORw0KGgo...") },
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )

                Button(
                    onClick = { decode() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Decode & Render Image")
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

        decodedBitmap?.let { bmp ->
            ToolixCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Decoded Image Result", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Decoded",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            ResultCard(
                label = "Rendered Dimensions",
                value = "${bmp.width} × ${bmp.height} px",
                subtitle = "Successfully reconstructed from Base64"
            )

            if (decodedBytes != null) {
                Button(
                    onClick = { saveDecodedImage() },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("save_base64_image_button")
                ) {
                    Text(if (isSaving) "Saving..." else "Save to Gallery")
                }
            }
        }
    }
}
