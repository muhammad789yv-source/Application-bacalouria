package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val authInfoJson = JSONObject().apply {
        put("signedIn", currentUser != null)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
    }

    val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: rootError.javaClass.simpleName
    val errorInfoJson = JSONObject().apply {
        put("errorCode", errorCode)
        put("operationType", operationType.value)
        put("path", path?.take(160))
        put("message", rootError.message?.take(300))
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyArabicFirestoreError(exception: Throwable): String {
    val causes = generateSequence(exception) { it.cause }.toList()
    val root = causes.firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException
    val rawMessage = (root?.message ?: exception.localizedMessage).orEmpty()
    val lower = rawMessage.lowercase()

    // Preserve explicit Arabic validation errors thrown by repositories/UI
    if (root == null && rawMessage.any { it in '\u0600'..'\u06FF' }) {
        return rawMessage
    }

    return when {
        "quota" in lower || root?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "تم تجاوز الحصة المؤقتة لقاعدة البيانات. يرجى المحاولة بعد قليل."
        root?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "انتهت جلسة تسجيل الدخول. يرجى تسجيل الدخول بحساب Google مرة أخرى."
        root?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || "permission" in lower ->
            "رفض السيرفر العملية لعدم كفاية الصلاحيات أو عدم مطابقة البيانات لقواعد الأمان. تأكد من حسابك وصحة الروابط."
        root?.code == FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
            "البيانات المرسلة غير صالحة أو حجم الملف/الصورة أكبر من المسموح به."
        root?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "العملية تحتاج تهيئة أو فهرس في قاعدة البيانات (FAILED_PRECONDITION). يرجى المحاولة لاحقاً."
        root?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED || "timeout" in lower || "deadline" in lower ->
            "تأخر السيرفر في الرد (انتهت المهلة). قد يكون الاتصال بطيئاً — يرجى المحاولة مرة أخرى."
        root?.code == FirebaseFirestoreException.Code.UNAVAILABLE || "unavailable" in lower ->
            "تعذر الوصول إلى السيرفر حالياً. تأكد من الاتصال بالإنترنت وحاول مرة أخرى."
        root?.code == FirebaseFirestoreException.Code.NOT_FOUND ->
            "العنصر المطلوب غير موجود على السيرفر."
        root?.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "هذا العنصر مسجّل بالفعل على السيرفر."
        else -> "تعذر إتمام المزامنة السحابية (${root?.code?.name ?: "ERROR"}). يرجى المحاولة مرة أخرى."
    }
}
