package com.njxzu.tripin.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.njxzu.tripin.core.ml.SceneClassifierService
import com.njxzu.tripin.core.util.ImageUtils
import com.njxzu.tripin.core.util.capitalizedWords
import com.njxzu.tripin.core.util.formatDiaryDate
import com.njxzu.tripin.core.util.sceneEmoji
import com.njxzu.tripin.model.DiaryEntry
import com.njxzu.tripin.ui.components.CenteredProgress
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.Pill
import com.njxzu.tripin.ui.components.PhotoSourceTile
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RoundedField
import com.njxzu.tripin.ui.components.ScreenTitle
import com.njxzu.tripin.ui.components.cardSurface
import com.njxzu.tripin.ui.components.rememberPhotoInput
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.navigation.Routes
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.DiaryViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(nav: NavHostController) {
    val auth = LocalAuthViewModel.current
    val vm: DiaryViewModel = viewModel()
    val uid = auth.currentUser?.id
    var pendingDelete by remember { mutableStateOf<DiaryEntry?>(null) }

    LaunchedEffect(Unit) { uid?.let(vm::load) }

    GradientBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("Travel Diary") {
                IconButton(onClick = { nav.navigate(Routes.DIARY_ADD) }) {
                    Icon(Icons.Filled.AddCircle, "Add memory", tint = TripTheme.coral, modifier = Modifier.size(30.dp))
                }
            }
            when {
                vm.isLoading && vm.entries.isEmpty() -> CenteredProgress()
                vm.entries.isEmpty() -> EmptyDiary { nav.navigate(Routes.DIARY_ADD) }
                else -> PullToRefreshBox(
                    isRefreshing = vm.isLoading,
                    onRefresh = { uid?.let(vm::load) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = TabBarClearance + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(vm.entries, key = { it.id }) { entry ->
                            DiaryCard(entry, onLongPress = { pendingDelete = entry })
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this memory?") },
            confirmButton = {
                TextButton(onClick = {
                    uid?.let { vm.delete(entry, it) }
                    pendingDelete = null
                }) { Text("Delete", color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiaryCard(entry: DiaryEntry, onLongPress: () -> Unit) {
    val bitmap = remember(entry.id) { ImageUtils.decodeBase64(entry.id, entry.imageData) }
    Column(Modifier.fillMaxWidth().cardSurface().combinedClickable(onClick = {}, onLongClick = onLongPress)) {
        Box(Modifier.fillMaxWidth().height(260.dp).background(TripTheme.gray5), contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.Image, null, tint = Color.Gray)
            }
        }
        Column(Modifier.padding(TripTheme.padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("${sceneEmoji(entry.sceneTag)} ${entry.sceneTag.capitalizedWords()}", TripTheme.coral.copy(alpha = 0.15f), TripTheme.coral)
                Box(Modifier.weight(1f))
                Text(formatDiaryDate(entry.createdAt), fontSize = 12.sp, color = TripTheme.textSecondary)
            }
            if (entry.caption.isNotEmpty()) Text(entry.caption, fontSize = 15.sp, color = TripTheme.navy)
            if (entry.place.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Place, null, tint = TripTheme.textSecondary, modifier = Modifier.size(14.dp))
                    Text(entry.place, fontSize = 12.sp, color = TripTheme.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun EmptyDiary(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp).padding(bottom = TabBarClearance),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = TripTheme.textSecondary, modifier = Modifier.size(44.dp))
        Text("Your travel diary is empty", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = TripTheme.navy)
        Text("Tap + to add your first travel memory.", fontSize = 15.sp, color = TripTheme.textSecondary, textAlign = TextAlign.Center)
        PrimaryButton("Add a memory", onClick = onAdd, icon = Icons.Filled.Add, modifier = Modifier.width(220.dp).padding(top = 4.dp))
    }
}

@Composable
fun AddDiaryEntryScreen(viewModel: DiaryViewModel, onDone: () -> Unit) {
    val auth = LocalAuthViewModel.current
    val scope = rememberCoroutineScope()
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var caption by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var detectedTag by remember { mutableStateOf("") }
    var isClassifying by remember { mutableStateOf(false) }

    val photoInput = rememberPhotoInput { picked ->
        image = picked
        detectedTag = ""
        isClassifying = true
        scope.launch {
            detectedTag = runCatching { SceneClassifierService.classify(picked) }.getOrDefault("outdoor")
            isClassifying = false
        }
    }
    LaunchedEffect(Unit) { viewModel.errorMessage = null }

    TopBarScaffold(title = "New Memory", onBack = onDone, backLabel = "Cancel") { padding ->
        GradientBackground(Modifier.padding(padding)) {
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(TripTheme.padding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val img = image
                if (img == null) {
                    if (photoInput.cameraAvailable) PhotoSourceTile("Take a Photo", camera = true, height = 130.dp, onClick = photoInput.takePhoto)
                    PhotoSourceTile("Choose from Gallery", camera = false, height = 130.dp, onClick = photoInput.pickFromGallery)
                } else {
                    Box(Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(TripTheme.cardRadius))) {
                        Image(img.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Row(
                            Modifier.align(Alignment.BottomStart).padding(12.dp).clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isClassifying) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                Text("Detecting…", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("${sceneEmoji(detectedTag)} ${detectedTag.capitalizedWords()}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { image = null; detectedTag = "" }, modifier = Modifier.align(Alignment.TopEnd)) {
                            Icon(Icons.Filled.Cancel, "Remove photo", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    Column(Modifier.fillMaxWidth().cardSurface().padding(TripTheme.padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundedField(caption, { caption = it }, "Write a caption…", singleLine = false, minLines = 2, maxLines = 5)
                        HorizontalDivider()
                        RoundedField(place, { place = it }, "Place (optional)", leadingIcon = Icons.Outlined.Place)
                    }
                }

                viewModel.errorMessage?.let { Text(it, color = Color.Red, fontSize = 13.sp) }

                PrimaryButton(
                    text = if (viewModel.isUploading) "Saving…" else "Save to Diary",
                    icon = Icons.Filled.Check,
                    loading = viewModel.isUploading,
                    enabled = image != null && !isClassifying,
                    onClick = {
                        val uid = auth.currentUser?.id
                        val img2 = image
                        if (uid != null && img2 != null) {
                            viewModel.addEntry(img2, caption, place, detectedTag, uid, onDone = onDone)
                        }
                    },
                )
            }
        }
    }
}
