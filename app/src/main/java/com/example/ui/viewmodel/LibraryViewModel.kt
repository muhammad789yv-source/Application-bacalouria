package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
        coverUrl: String?,
        coverTheme: String,
        fileSizeLabel: String?,
        pagesCount: Long,
        published: Boolean,
        onDone: () -> Unit = {},
    ) {
        val cleanTitle = title.trim()
        val normalizedPdf = normalizePdfDownloadUrl(pdfUrl)
        val normalizedCover = coverUrl?.let { normalizeCoverImageUrl(it) }.orEmpty()

        if (cleanTitle.length < 2) {
            onNotify("اكتب اسم الكتاب أو الملزمة (حرفين على الأقل).")
            return
        }
        if (!isValidHttpUrl(normalizedPdf)) {
            onNotify("رابط ملف PDF يجب أن يبدأ بـ https:// أو رابط Google Drive صحيح.")
            return
        }
        if (normalizedCover.isNotBlank() && !isValidHttpUrl(normalizedCover)) {
            onNotify("رابط الغلاف يجب أن يبدأ بـ https:// أو اتركه فارغاً لاستخدام غلاف ملون جاهز.")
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
                    pdfUrl = normalizedPdf,
                    coverUrl = normalizedCover,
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
        viewModelScope.launch {
            runCatching {
                repository.deleteBook(bookId)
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
