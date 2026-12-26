package com.example.utils

import android.content.Context
import com.example.data.BaccalaureateDefaults
import org.json.JSONArray
import java.io.File

/**
 * قايمة مواد الفيديوهات: مواد البكالوريا المعروفة + أي مادة المستخدم ضافها بنفسه.
 *
 * كانت القايمة ثابتة في الكود، فأي مادة مش موجودة فيها مكانش ينفع يختارها ولا يفلتر
 * بيها. المواد المضافة بتتحفظ على الجهاز وبتظهر في نفس الأماكن اللي بتظهر فيها
 * المواد الأصلية: اختيار المادة في فورم الإضافة والتعديل، وشريط الفلترة.
 */
object VideoSubjectsStore {

    private const val FILE_NAME = "video_subjects.json"

    /** كل المواد: المعروفة الأول، وبعدها اللي المستخدم ضافها (من غير تكرار). */
    fun subjects(context: Context): List<String> {
        val defaults = BaccalaureateDefaults.subjects
        val custom = loadCustom(context)
        return (defaults + custom)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.trim() }
    }

    fun customSubjects(context: Context): List<String> = loadCustom(context)

    /** بيضيف مادة جديدة ويرجّع القايمة المحدّثة. لو موجودة خلاص بيرجّع القايمة زي ما هي. */
    fun addSubject(context: Context, name: String): List<String> {
        val clean = name.trim().take(50)
        if (clean.isEmpty()) return subjects(context)
        val current = loadCustom(context)
        if (current.none { it.equals(clean, ignoreCase = true) } &&
            BaccalaureateDefaults.subjects.none { it.equals(clean, ignoreCase = true) }
        ) {
            saveCustom(context, current + clean)
        }
        return subjects(context)
    }

    fun removeSubject(context: Context, name: String): List<String> {
        val current = loadCustom(context)
        saveCustom(context, current.filterNot { it.equals(name, ignoreCase = true) })
        return subjects(context)
    }

    private fun loadCustom(context: Context): List<String> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return emptyList()
        val array = JSONArray(raw)
        val result = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i).trim()
            if (value.isNotEmpty()) result.add(value)
        }
        result
    }.getOrDefault(emptyList())

    private fun saveCustom(context: Context, subjects: List<String>) {
        runCatching {
            val array = JSONArray()
            subjects.distinct().forEach { array.put(it) }
            val target = File(context.filesDir, FILE_NAME)
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(array.toString(), Charsets.UTF_8)
            if (target.exists()) target.delete()
            temp.renameTo(target)
        }
    }
}
