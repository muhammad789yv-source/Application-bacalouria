package com.example.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class LibraryRepository(private val db: FirebaseFirestore) {

    private val booksCollection = db.collection("library_books")

    private fun savedBooksCollection(userId: String) =
        db.collection("users").document(userId).collection("saved_books")

    private fun Throwable.isPermissionDenied(): Boolean =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .any { it.code == FirebaseFirestoreException.Code.PERMISSION_DENIED }

    /**
     * قايمة الكتب.
     *
     * الطالب بيقرأ الكتب المنشورة بس. لو القواعد المستضافة على السيرفر لسه قديمة
     * ورفضت الاستعلام المقيّد، بنقرأ المجموعة بطريقة القواعد القديمة ونفلتر
     * «منشور» هنا. الفلترة دي بتشتغل على أي مسار، فالكتب غير المنشورة عمرها
     * ما توصل للشاشة، ولو القواعد الجديدة اتسطبت الاستعلام الأول بينجح
     * والخطة البديلة مبتشتغلش أصلاً.
     */
    fun observeBooks(includeUnpublished: Boolean): Flow<List<LibraryBook>> = callbackFlow {
        var registration: ListenerRegistration? = null
        var usedFallback = false

        fun attach(query: Query) {
            registration?.remove()
            registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (!usedFallback && error?.isPermissionDenied() == true) {
                        usedFallback = true
                        attach(booksCollection)
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { doc -> doc.toObject(LibraryBook::class.java) }
                    .orEmpty()
                    .filter { includeUnpublished || it.published }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        }

        val firstQuery: Query = if (includeUnpublished) {
            booksCollection.orderBy("createdAt", Query.Direction.DESCENDING)
        } else {
            booksCollection.whereEqualTo("published", true)
        }
        attach(firstQuery)

        awaitClose { registration?.remove() }
    }

    fun observeSavedBooks(userId: String): Flow<List<SavedBook>> = callbackFlow {
        val registration = savedBooksCollection(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // المحفوظات اختيارية: لو القواعد رفضتها، الشاشة تفضل شغالة بقايمة فاضية
                    // بدل ما الطالب يشوف رسالة صلاحيات.
                    if (error?.isPermissionDenied() == true) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { doc -> doc.toObject(SavedBook::class.java) }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun saveBook(
        adminUid: String,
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
    ): String {
        val cleanTitle = title.trim().take(140)
        val cleanPdfBlobId = pdfBlobId?.trim()?.take(128).orEmpty()
        val cleanPdf = if (pdfUrl.isBlank() && cleanPdfBlobId.isNotEmpty()) "" else pdfUrl.trim().take(800)
        val cleanCover = coverUrl?.trim()?.take(800).orEmpty()
        val cleanCoverBlobId = coverBlobId?.trim()?.take(128).orEmpty()
        val cleanSize = fileSizeLabel?.trim()?.take(30).orEmpty()

        return if (existingBookId.isNullOrBlank()) {
            val docRef = booksCollection.document()
            val payload = hashMapOf<String, Any>(
                "title" to cleanTitle,
                "subject" to subject.trim().take(50),
                "academicYear" to academicYear.trim().take(24),
                "grade" to grade.trim().take(60),
                "term" to term.trim().take(40),
                "track" to track.trim().take(40),
                "category" to category.trim().take(30),
                "description" to description.trim().take(600),
                "pdfUrl" to cleanPdf,
                "pdfBlobId" to cleanPdfBlobId,
                "coverUrl" to cleanCover,
                "coverBlobId" to cleanCoverBlobId,
                "coverTheme" to coverTheme.trim().take(30).ifBlank { "indigo" },
                "fileSizeLabel" to cleanSize,
                "pagesCount" to pagesCount.coerceIn(0L, 5000L),
                "published" to published,
                "downloadCount" to 0L,
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            docRef.id
        } else {
            val updates = hashMapOf<String, Any>(
                "title" to cleanTitle,
                "subject" to subject.trim().take(50),
                "academicYear" to academicYear.trim().take(24),
                "grade" to grade.trim().take(60),
                "term" to term.trim().take(40),
                "track" to track.trim().take(40),
                "category" to category.trim().take(30),
                "description" to description.trim().take(600),
                "pdfUrl" to cleanPdf,
                "pdfBlobId" to cleanPdfBlobId,
                "coverUrl" to cleanCover,
                "coverBlobId" to cleanCoverBlobId,
                "coverTheme" to coverTheme.trim().take(30).ifBlank { "indigo" },
                "fileSizeLabel" to cleanSize,
                "pagesCount" to pagesCount.coerceIn(0L, 5000L),
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            booksCollection.document(existingBookId).update(updates).await()
            existingBookId
        }
    }

    suspend fun toggleBookPublished(bookId: String, published: Boolean) {
        booksCollection.document(bookId).update(
            mapOf(
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    suspend fun deleteBook(bookId: String) {
        booksCollection.document(bookId).delete().await()
    }

    suspend fun incrementDownloadCount(bookId: String) {
        booksCollection.document(bookId).update(
            mapOf(
                "downloadCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    suspend fun setBookSaved(userId: String, bookId: String, saved: Boolean) {
        val doc = savedBooksCollection(userId).document(bookId)
        if (saved) {
            doc.set(
                mapOf(
                    "userId" to userId,
                    "bookId" to bookId,
                    "lastPage" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            doc.delete().await()
        }
    }

    suspend fun updateSavedBookPage(userId: String, bookId: String, lastPage: Long) {
        savedBooksCollection(userId).document(bookId).update(
            mapOf(
                "lastPage" to lastPage.coerceIn(0L, 5000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }
}
