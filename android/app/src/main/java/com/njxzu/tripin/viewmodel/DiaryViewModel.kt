package com.njxzu.tripin.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.util.ImageUtils
import com.njxzu.tripin.model.DiaryEntry
import com.njxzu.tripin.model.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DiaryViewModel : ViewModel() {
    var entries by mutableStateOf<List<DiaryEntry>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isUploading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    fun load(userId: String) {
        errorMessage = null
        isLoading = true
        viewModelScope.launch {
            try {
                entries = FirestoreService.fetchDiaryEntries(userId)
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not load your diary. Please try again.")
            } finally {
                isLoading = false
            }
        }
    }

    /** Compresses the photo, then saves the entry (with the ML scene tag). Calls [onDone] on success. */
    fun addEntry(image: Bitmap, caption: String, place: String, sceneTag: String, userId: String, onDone: () -> Unit) {
        errorMessage = null
        isUploading = true
        viewModelScope.launch {
            try {
                // Keep the JPEG small so the base64 string fits Firestore's 1 MB doc limit.
                val base64 = withContext(Dispatchers.Default) {
                    ImageUtils.toBase64(ImageUtils.jpegUnder(image, maxBytes = 550_000))
                }
                val entry = DiaryEntry(
                    id = newId(), imageData = base64, caption = caption,
                    place = place.trim(), sceneTag = sceneTag.ifEmpty { "outdoor" },
                    createdAt = System.currentTimeMillis(),
                )
                FirestoreService.saveDiaryEntry(entry, userId)
                entries = listOf(entry) + entries
                onDone()
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not save your diary entry. Please try again.")
            } finally {
                isUploading = false
            }
        }
    }

    fun delete(entry: DiaryEntry, userId: String) {
        viewModelScope.launch {
            try {
                FirestoreService.deleteDiaryEntry(entry.id, userId)
                entries = entries.filterNot { it.id == entry.id }
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not delete that entry. Please try again.")
            }
        }
    }
}
