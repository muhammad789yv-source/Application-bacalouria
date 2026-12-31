package com.example.utils

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** نوع الحاجة المحفوظة في «محفوظاتي». */
enum class SavedItemKind(val storageName: String, val labelAr: String) {
    TEXT("text", "ملاحظة"),
    IMAGE("image", "صورة"),
    AUDIO("audio", "تسجيل"),
}

/**
 * حاجة واحدة محفوظة: ملاحظة نص، أو صورة، أو تسجيل صوتي.
 *
 * الملاحظة النصية بتتخزن في [body]، والصورة والتسجيل بيتخزنوا كملفات جوه مجلد
 * التطبيق ومسارهم في [filePath]. كل حاجة ليها تاريخ إنشاء بنرتّب بيه القائمة.
 */
data class SavedItem(
    val id: String,
    val kind: SavedItemKind,
    val title: String,
    val body: String = "",
    val filePath: String = "",
    val durationMs: Long = 0L,
    val createdAt: Long = 0L,
)

/**
 * تخزين «محفوظاتي» على الجهاز نفسه.
 *
 * كل حاجة بتتخزن جوه مساحة التطبيق (filesDir) مش في التخزين العام ولا على السيرفر،
 * فمحتاجاش أي صلاحية ولا قواعد Firestore، وباقية موجودة بعد قفل التطبيق وتحديثه.
 * الفهرس ملف JSON صغير، وبنكتبه في ملف مؤقت الأول وبعدين نستبدل عشان مايتلفش
 * لو التطبيق اتقفل في نص الكتابة.
 */
object SavedItemsStore {

    private const val INDEX_FILE = "saved_items.json"
    private const val FOLDER = "saved_items"

    fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    fun folder(context: Context): File {
        val directory = File(context.filesDir, FOLDER)
        if (!directory.exists()) directory.mkdirs()
        return directory
    }

    fun load(context: Context): List<SavedItem> = runCatching {
        val file = File(context.filesDir, INDEX_FILE)
        if (!file.exists()) return emptyList()
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return emptyList()
        val array = JSONArray(raw)
        val result = ArrayList<SavedItem>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isEmpty()) continue
            val kind = SavedItemKind.entries.firstOrNull { it.storageName == item.optString("kind") }
                ?: SavedItemKind.TEXT
            result.add(
                SavedItem(
                    id = id,
                    kind = kind,
                    title = item.optString("title"),
                    body = item.optString("body"),
                    filePath = item.optString("path"),
                    durationMs = item.optLong("dur"),
                    createdAt = item.optLong("at"),
                ),
            )
        }
        result.sortedByDescending { it.createdAt }
    }.getOrDefault(emptyList())

    fun save(context: Context, items: List<SavedItem>) {
        runCatching {
            val array = JSONArray()
            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("kind", item.kind.storageName)
                        put("title", item.title)
                        put("body", item.body)
                        put("path", item.filePath)
                        put("dur", item.durationMs)
                        put("at", item.createdAt)
                    },
                )
            }
            val target = File(context.filesDir, INDEX_FILE)
            val temp = File(context.filesDir, "$INDEX_FILE.tmp")
            temp.writeText(array.toString(), Charsets.UTF_8)
            if (target.exists()) target.delete()
            temp.renameTo(target)
        }
    }

    private val writeLock = Any()

    /** يضيف ملاحظة نصية جديدة بأعلى القائمة (تستخدمها شاشات المعلم الذكي وقارئ PDF). */
    fun addTextNote(
        context: Context,
        title: String,
        body: String,
        subject: String? = null,
    ): SavedItem = synchronized(writeLock) {
        val cleanSubject = subject?.trim().orEmpty().takeIf { it.isNotBlank() && it != "عام" }
        val cleanTitle = title.trim().ifBlank { "ملاحظة ذكية" }.take(120)
        val prefixedTitle = if (cleanSubject != null && !cleanTitle.startsWith("[$cleanSubject]")) {
            "[$cleanSubject] $cleanTitle"
        } else {
            cleanTitle
        }
        val item = SavedItem(
            id = newId(),
            kind = SavedItemKind.TEXT,
            title = prefixedTitle,
            body = body.trim().take(12_000),
            createdAt = System.currentTimeMillis(),
        )
        val next = (listOf(item) + load(context)).sortedByDescending { it.createdAt }
        save(context, next)
        item
    }

    /**
     * ينسخ صورة من معرض الجهاز جوه مساحة التطبيق.
     * النسخ مهم: الصورة الأصلية ممكن تتحذف من المعرض بعد كده.
     */
    fun importImage(context: Context, uri: Uri, id: String): String? = runCatching {
        val target = File(folder(context), "img_$id.jpg")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
            true
        } ?: false
        if (!copied || target.length() <= 0L) {
            runCatching { target.delete() }
            return null
        }
        target.absolutePath
    }.getOrNull()

    fun deleteFile(item: SavedItem) {
        if (item.filePath.isBlank()) return
        runCatching { File(item.filePath).delete() }
    }

    /** حجم الملف بصيغة مقروءة، للعرض على الكارت. */
    fun readableSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes بايت"
        bytes < 1024L * 1024L -> "${bytes / 1024L} كيلو"
        else -> String.format(java.util.Locale.US, "%.1f ميجا", bytes / (1024.0 * 1024.0))
    }
}
