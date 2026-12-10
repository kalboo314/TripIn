package com.njxzu.tripin.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.njxzu.tripin.core.util.ImageUtils
import com.njxzu.tripin.ui.theme.TripTheme
import kotlinx.coroutines.launch
import java.io.File

class PhotoInput(val cameraAvailable: Boolean, val takePhoto: () -> Unit, val pickFromGallery: () -> Unit)

/** Camera + gallery launchers that deliver a decoded, downscaled Bitmap to [onPicked]. */
@Composable
fun rememberPhotoInput(onPicked: (Bitmap) -> Unit): PhotoInput {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun deliver(uri: Uri) {
        scope.launch { ImageUtils.load(context, uri)?.let(onPicked) }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(::deliver)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri?.let(Uri::parse)
        if (ok && uri != null) deliver(uri)
    }

    val cameraAvailable = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    return PhotoInput(
        cameraAvailable = cameraAvailable,
        takePhoto = {
            val uri = newCameraUri(context)
            pendingCameraUri = uri.toString()
            camera.launch(uri)
        },
        pickFromGallery = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
    )
}

private fun newCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** Large outlined tile used for "Take a Photo" / "Choose from Gallery". */
@Composable
fun PhotoSourceTile(title: String, camera: Boolean, height: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(TripTheme.cardRadius)
    Column(
        Modifier.fillMaxWidth().height(height).cardSurface(elevation = 5.dp)
            .border(1.5.dp, TripTheme.coral.copy(alpha = 0.3f), shape).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(
            if (camera) Icons.Filled.PhotoCamera else Icons.Filled.PhotoLibrary, null,
            tint = TripTheme.coral, modifier = Modifier.size(44.dp),
        )
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
    }
}
