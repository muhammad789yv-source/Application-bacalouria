package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileBlobRepository
import com.example.data.LibraryBook
import com.example.data.LibraryRepository
import com.example.data.LocalPdfItem
import com.example.data.SavedBook
import com.example.data.UiState
import com.example.data.friendlyArabicFirestoreError
import com.example.utils.isValidHttpUrl
import com.example.utils.normalizeCoverImageUrl
import com.example.utils.normalizePdfDownloadUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: LibraryRepository,
    private val currentUserId: String,
    private val onNotify: (String) -> Unit,
    private val blobRepository: FileBlobRepository? = null,
) : ViewModel() {

    private val _booksState = MutableStateFlow<UiState<List<LibraryBook>>>(UiState.Loading)
    val booksState: StateFlow<UiState<List<LibraryBook>>> = _booksState.asStateFlow()

    private val _savedBooksState = MutableStateFlow<UiState<List<SavedBook>>>(UiState.Loading)
    val savedBooksState: StateFlow<UiState<List<SavedBook>>> = _savedBooksState.asStateFlow()

    private val _localPdfs = MutableStateFlow<List<LocalPdfItem>>(emptyList())
    val localPdfs: StateFlow<List<LocalPdfItem>> = _localPdfs.asStateFlow()

    private var booksJob: Job? = null
    private var currentAdminAccess: Boolean = false

    init {
        observeBooks(includeUnpublished = false)
        observeSavedBooks()
    }

    fun setAdminAccess(isAdmin: Boolean) {
        if (currentAdminAccess == isAdmin && booksJob != null) return
        currentAdminAccess = isAdmin
        observeBooks(includeUnpublished = isAdmin)
    }

    private fun observeBooks(includeUnpublished: Boolean) {
        booksJob?.cancel()
        _booksState.value = UiState.Loading
        booksJob = viewModelScope.launch {
            repository.observeBooks(includeUnpublished)
                .catch { error ->
                    _booksState.value = UiState.Error(friendlyArabicFirestoreError(error))
                }
                .collect { list ->
                    _booksState.value = UiState.Success(list)
                }
        }
    }

    fun retryBooks() {
        observeBooks(includeUnpublished = currentAdminAccess)
    }

    private fun observeSavedBooks() {
        viewModelScope.launch {
            repository.observeSavedBooks(currentUserId)
                .catch { error ->
                    _savedBooksState.value = UiState.Error(friendlyArabicFirestoreError(error))
                }
                .collect { list ->
                    _savedBooksState.value = UiState.Success(list)
                }
        }
    }

    fun addLocalPdf(uriString: String, title: String) {
        val current = _localPdfs.value
        if (current.any { it.uriString == uriString }) return
        _localPdfs.value = listOf(LocalPdfItem(uriString = uriString, title = title)) + current
    }

    fun removeLocalPdf(uriString: String) {
        _localPdfs.value = _localPdfs.value.filterNot { it.uriString == uriString }
    }

    fun saveBook(
        existingBookId: String?,
        title: String,
        subject: String,
        academicYear: String,
        grade: String,
        term: String,
        track: String,
        category: String,
        description: String,
        pdfUrl: String,
        pdfBlobId: String? = null,
        coverUrl: String?,
        coverBlobId: String? = null,
        coverTheme: String,
        fileSizeLabel: String?,
        pagesCount: Long,
        published: Boolean,
        onDone: () -> Unit = {},
    ) {
        val cleanTitle = title.trim()
        val cleanPdfBlobId = pdfBlobId?.trim().orEmpty()
        val cleanCoverBlobId = coverBlobId?.trim().orEmpty()
        val rawPdfUrl = pdfUrl.trim()
        val normalizedPdf = if (rawPdfUrl.isBlank()) "" else normalizePdfDownloadUrl(rawPdfUrl)
        val normalizedCover = coverUrl?.takeIf { it.isNotBlank() }?.let { normalizeCoverImageUrl(it) }.orEmpty()

        if (cleanTitle.length < 2) {
            onNotify("اكتب اسم الكتاب أو الملزمة (حرفين على الأقل).")
            return
        }
        val hasDirectPdf = cleanPdfBlobId.isNotEmpty()
        val hasValidUrl = normalizedPdf.isNotBlank() && isValidHttpUrl(normalizedPdf)
        if (!hasDirectPdf && !hasValidUrl) {
            onNotify("ارفع ملف PDF مباشرة من جهازك أو ضع رابط تحميل يبدأ بـ https://.")
            return
        }
        if (normalizedPdf.isNotBlank() && !isValidHttpUrl(normalizedPdf)) {
            onNotify("رابط ملف PDF يجب أن يبدأ بـ https:// أو رابط Google Drive صحيح.")
            return
        }
        if (normalizedCover.isNotBlank() && !isValidHttpUrl(normalizedCover)) {
            onNotify("رابط الغلاف يجب أن يبدأ بـ https:// أو اتركه فارغاً لاستخدام غلاف مرفوع أو ملون.")
            return
        }

        viewModelScope.launch {
            runCatching {
                repository.saveBook(
                    adminUid = currentUserId,
                    existingBookId = existingBookId,
                    title = cleanTitle,
                    subject = subject,
                    academicYear = academicYear,
                    grade = grade,
                    term = term,
                    track = track,
                    category = category,
                    description = description,
                    pdfUrl = if (hasValidUrl) normalizedPdf else "",
                    pdfBlobId = cleanPdfBlobId.ifBlank { null },
                    coverUrl = normalizedCover,
                    coverBlobId = cleanCoverBlobId.ifBlank { null },
                    coverTheme = coverTheme,
                    fileSizeLabel = fileSizeLabel,
                    pagesCount = pagesCount,
                    published = published,
                )
            }.onSuccess {
                onNotify(if (existingBookId.isNullOrBlank()) "تمت إضافة الملف للمكتبة بنجاح 📚" else "تم تحديث بيانات الكتاب")
                onDone()
            }.onFailure { error ->
                onNotify(friendlyArabicFirestoreError(error))
            }
        }
    }

    fun toggleBookPublished(book: LibraryBook) {
        viewModelScope.launch {
            runCatching {
                repository.toggleBookPublished(book.id, !book.published)
            }.onSuccess {
                onNotify(if (!book.published) "تم نشر الملف للطلاب" else "تم إخفاء الملف مؤقتاً")
            }.onFailure { error ->
                onNotify(friendlyArabicFirestoreError(error))
            }
        }
    }

    fun deleteBook(bookId: String) {
        val target = (_booksState.value as? UiState.Success)?.data?.firstOrNull { it.id == bookId }
        viewModelScope.launch {
            runCatching {
                repository.deleteBook(bookId)
                if (blobRepository != null && target != null) {
                    target.pdfBlobId?.takeIf { it.isNotBlank() }?.let { blobRepository.deleteBlob(it) }
                    target.coverBlobId?.takeIf { it.isNotBlank() }?.let { blobRepository.deleteBlob(it) }
                }
            }.onSuccess {
                onNotify("تم حذف الملف من المكتبة")
            }.onFailure { error ->
                onNotify(friendlyArabicFirestoreError(error))
            }
        }
    }

    fun recordDownload(book: LibraryBook) {
        viewModelScope.launch {
            runCatching {
                repository.incrementDownloadCount(book.id)
            }
        }
    }

    fun toggleBookmark(bookId: String, currentlySaved: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setBookSaved(currentUserId, bookId, !currentlySaved)
            }.onSuccess {
                onNotify(if (!currentlySaved) "تم حفظ الكتاب في مكتبتي المحفوظة" else "تمت إزالته من المحفوظات")
            }.onFailure { error ->
                onNotify(friendlyArabicFirestoreError(error))
            }
        }
    }
}
