package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileBlobRepository
import com.example.data.SavedNote
import com.example.data.SavedNotesRepository
import com.example.data.UiState
import com.example.utils.decodeSafeBitmapFromUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

class SavedNotesViewModel(
    private val repository: SavedNotesRepository,
    val blobRepository: FileBlobRepository,
    private val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _notesState = MutableStateFlow<UiState<List<SavedNote>>>(UiState.Loading)
    val notesState: StateFlow<UiState<List<SavedNote>>> = _notesState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private var observeJob: Job? = null

    init {
        startObserving()
    }

    fun retry() {
        startObserving()
    }

    private fun startObserving() {
        observeJob?.cancel()
        _notesState.value = UiState.Loading
        observeJob = viewModelScope.launch {
            repository.observeNotes(currentUserId)
                .catch { e ->
                    _notesState.value = UiState.Error(
                        e.localizedMessage ?: "تعذر تحميل محفوظاتك السحابية حالياً.",
                    )
                }
                .collect { list ->
                    _notesState.value = UiState.Success(list)
                }
        }
    }

    fun addTextNote(
        title: String,
        body: String,
        subject: String,
        pinned: Boolean = false,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.createNote(
                type = "TEXT",
                title = title,
                body = body,
                subject = subject,
                pinned = pinned,
            )
            _isSaving.value = false
            res.onSuccess {
                onNotify("تم الحفظ في محفوظاتك السحابية.")
                onComplete(true)
            }.onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر حفظ الملاحظة.")
                onComplete(false)
            }
        }
    }

    fun addImageNote(
        context: Context,
        uri: Uri,
        title: String,
        body: String,
        subject: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _uploadProgress.value = 0.05f
            val prepared = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = decodeSafeBitmapFromUri(context, uri, maxDimension = 1600)
                        ?: error("تعذر قراءة الصورة المختارة.")
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    bmp.recycle()
                    out.toByteArray()
                }
            }
            val bytes = prepared.getOrElse { err ->
                _isSaving.value = false
                _uploadProgress.value = null
                onNotify(err.localizedMessage ?: "تعذر تجهيز الصورة.")
                onComplete(false)
                return@launch
            }
            val fileName = "note_${System.currentTimeMillis()}.jpg"
            val uploadRes = blobRepository.uploadBytes(
                kind = "PRIVATE_NOTE_IMAGE",
                name = fileName,
                mime = "image/jpeg",
                bytes = bytes,
                onProgress = { done, total ->
                    if (total > 0) _uploadProgress.value = (done.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)
                },
            )
            val blob = uploadRes.getOrElse { err ->
                _isSaving.value = false
                _uploadProgress.value = null
                onNotify(err.localizedMessage ?: "تعذر رفع الصورة للسحابة.")
                onComplete(false)
                return@launch
            }
            blobRepository.preCacheUploadedBlob(context, blob.blobId, blob.name, bytes)
            val saveRes = repository.createNote(
                type = "IMAGE",
                title = title.ifBlank { "صورة محفوظة" },
                body = body,
                subject = subject,
                mediaBlobId = blob.blobId,
                mediaMime = blob.mime,
                mediaName = blob.name,
                mediaSizeBytes = blob.sizeBytes,
            )
            _isSaving.value = false
            _uploadProgress.value = null
            saveRes.onSuccess {
                onNotify("تم حفظ الصورة في محفوظاتك السحابية.")
                onComplete(true)
            }.onFailure { err ->
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                onNotify(err.localizedMessage ?: "تعذر حفظ بيانات الصورة.")
                onComplete(false)
            }
        }
    }

    fun addVoiceNote(
        context: Context,
        audioFile: File,
        durationSec: Long,
        title: String,
        body: String,
        subject: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _uploadProgress.value = 0.05f
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    require(audioFile.exists() && audioFile.length() > 0L) { "ملف التسجيل غير متاح." }
                    audioFile.readBytes()
                }
            }.getOrElse { err ->
                _isSaving.value = false
                _uploadProgress.value = null
                onNotify(err.localizedMessage ?: "تعذر قراءة التسجيل الصوتي.")
                onComplete(false)
                return@launch
            }
            val fileName = "voice_note_${System.currentTimeMillis()}.m4a"
            val uploadRes = blobRepository.uploadBytes(
                kind = "PRIVATE_NOTE_AUDIO",
                name = fileName,
                mime = "audio/mp4",
                bytes = bytes,
                durationSec = durationSec,
                onProgress = { done, total ->
                    if (total > 0) _uploadProgress.value = (done.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)
                },
            )
            val blob = uploadRes.getOrElse { err ->
                _isSaving.value = false
                _uploadProgress.value = null
                onNotify(err.localizedMessage ?: "تعذر رفع التسجيل الصوتي للسحابة.")
                onComplete(false)
                return@launch
            }
            blobRepository.preCacheUploadedBlob(context, blob.blobId, blob.name, bytes)
            runCatching { audioFile.delete() }
            val saveRes = repository.createNote(
                type = "VOICE",
                title = title.ifBlank { "ملاحظة صوتية" },
                body = body,
                subject = subject,
                mediaBlobId = blob.blobId,
                mediaMime = blob.mime,
                mediaName = blob.name,
                mediaDurationSec = durationSec,
                mediaSizeBytes = blob.sizeBytes,
            )
            _isSaving.value = false
            _uploadProgress.value = null
            saveRes.onSuccess {
                onNotify("تم حفظ التسجيل الصوتي في محفوظاتك السحابية.")
                onComplete(true)
            }.onFailure { err ->
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                onNotify(err.localizedMessage ?: "تعذر حفظ بيانات التسجيل الصوتي.")
                onComplete(false)
            }
        }
    }

    fun updateNote(
        noteId: String,
        title: String,
        body: String,
        subject: String,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateNote(noteId, title, body, subject, pinned)
            _isSaving.value = false
            res.onSuccess {
                onNotify("تم تحديث الملاحظة بنجاح.")
                onComplete(true)
            }.onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر تحديث الملاحظة.")
                onComplete(false)
            }
        }
    }

    fun togglePin(note: SavedNote) {
        viewModelScope.launch {
            repository.togglePin(note.id, !note.pinned).onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر تحديث التثبيت.")
            }
        }
    }

    fun deleteNote(note: SavedNote) {
        viewModelScope.launch {
            repository.deleteNote(note.id, note.mediaBlobId, blobRepository)
                .onSuccess { onNotify("تم حذف العنصر من محفوظاتك.") }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر الحذف.") }
        }
    }
}
