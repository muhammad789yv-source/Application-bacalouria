package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SubjectArabic
import com.example.ui.theme.SubjectBiology
import com.example.ui.theme.SubjectChemistry
import com.example.ui.theme.SubjectDefault
import com.example.ui.theme.SubjectEnglish
import com.example.ui.theme.SubjectGeography
import com.example.ui.theme.SubjectHistory
import com.example.ui.theme.SubjectMath
import com.example.ui.theme.SubjectPhilosophy
import com.example.ui.theme.SubjectPhysics
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LessonPriority(val labelAr: String) {
    HIGH("أولوية قصوى"),
    MEDIUM("متوسطة"),
    LOW("هادئة");

    companion object {
        fun fromRaw(raw: String): LessonPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class LessonStatus(val labelAr: String) {
    PENDING("متراكم"),
    IN_PROGRESS("قيد المذاكرة"),
    COMPLETED("تم الإنجاز");

    companion object {
        fun fromRaw(raw: String): LessonStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ScheduleStatus(val labelAr: String) {
    PLANNED("مخطط"),
    DONE("منجز");

    companion object {
        fun fromRaw(raw: String): ScheduleStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNED
    }
}

enum class AccountStatus(val labelAr: String) {
    ACTIVE("نشط"),
    MUTED("مكتوم"),
    BANNED("محظور");

    companion object {
        fun fromRaw(raw: String): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class UserRole(val labelAr: String) {
    STUDENT("طالب"),
    MODERATOR("مشرف"),
    OWNER("المالك الأساسي");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class ChatRoom(val id: String, val labelAr: String, val subtitleAr: String) {
    GENERAL("general", "عام للجميع", "مناقشات ونصائح لكل الشعب"),
    SCI_SCIENCE("sci_science", "علمي علوم", "أحياء • كيمياء • فيزياء • جيولوجيا"),
    SCI_MATH("sci_math", "علمي رياضة", "رياضيات • فيزياء • كيمياء"),
    LITERARY("literary", "أدبي", "تاريخ • جغرافيا • فلسفة • لغات"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "طالب بكالوريا",
    val email: String? = null,
    val studentTrack: String = "علمي علوم",
    val dailyGoalMinutes: Long = 180L,
    val examDateEpochDays: Long = 0L,
    val streakDays: Long = 0L,
    val totalStudyMinutes: Long = 0L,
    val schoolName: String? = null,
    val governorate: String? = null,
    val academicYear: String? = null,
    val address: String? = null,
    val phoneNumber: String? = null,
    val preferredDarkMode: Boolean = false,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val role: String = UserRole.STUDENT.name,
    val adminNote: String? = null,
    val securityResetAtMs: Long = 0L,
    val ownerPinSalt: String? = null,
    val ownerPinHash: String? = null,
    val ownerPinLength: Long = 0L,
    val ownerPinUpdatedAtMs: Long = 0L,
    val accountPhotoUrl: String? = null,
    val adminPhotoBase64: String? = null,
    val avatarSource: String = "ACCOUNT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val accountStatusEnum: AccountStatus get() = AccountStatus.fromRaw(accountStatus)
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
    val useAdminPhoto: Boolean
        get() = avatarSource.equals("ADMIN", ignoreCase = true) && !adminPhotoBase64.isNullOrBlank()
    val isContactVerified: Boolean
        get() = !governorate.isNullOrBlank() &&
            !academicYear.isNullOrBlank() &&
            !address.isNullOrBlank() &&
            !phoneNumber.isNullOrBlank()
    val completedContactCount: Int
        get() = listOf(governorate, academicYear, address, phoneNumber).count { !it.isNullOrBlank() }
}

@Keep
@IgnoreExtraProperties
data class BacklogLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "فيزياء",
    val title: String = "",
    val unitName: String = "",
    val priority: String = LessonPriority.MEDIUM.name,
    val status: String = LessonStatus.PENDING.name,
    val estimatedMinutes: Long = 45L,
    val notes: String? = null,
    val resourceUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val priorityEnum: LessonPriority get() = LessonPriority.fromRaw(priority)
    val statusEnum: LessonStatus get() = LessonStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ScheduleItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: Long = 1L,
    val startTime: String = "16:00",
    val durationMinutes: Long = 60L,
    val subject: String = "فيزياء",
    val title: String = "",
    val status: String = ScheduleStatus.PLANNED.name,
    val lessonId: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: ScheduleStatus get() = ScheduleStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val durationMinutes: Long = 25L,
    val lessonTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

/** مهمة واحدة في خطة مذاكرة اليوم. */
@Keep
@IgnoreExtraProperties
data class DailyPlanTask(
    val subject: String = "",
    val topic: String = "",
    val minutes: Long = 30L,
    val reason: String = "",
    val done: Boolean = false,
)

/** خطة مذاكرة يوم واحد، متخزنة باسم رقم اليوم عشان تفضل موجودة لو قفل التطبيق. */
@Keep
@IgnoreExtraProperties
data class DailyPlan(
    @DocumentId val id: String = "",
    val epochDay: Long = 0L,
    val headline: String = "",
    val tip: String = "",
    val tasks: List<DailyPlanTask> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val totalMinutes: Long get() = tasks.sumOf { it.minutes }
    val doneCount: Int get() = tasks.count { it.done }
}

/**
 * تجميع جلسات المذاكرة بالأيام. شاشة اليوم وملف الطالب والتقرير الأسبوعي
 * كلهم بيستخدموا الحساب ده، عشان الأرقام تبقى واحدة في كل مكان.
 */
object StudyStats {

    /** رقم اليوم المحلي (منذ 1970) للوقت ده، بنفس حساب currentEpochDay في StudyHelpers. */
    fun epochDayOf(millis: Long): Long {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = millis
        val localMillis = cal.timeInMillis + cal.timeZone.getOffset(cal.timeInMillis)
        return java.util.concurrent.TimeUnit.MILLISECONDS.toDays(localMillis)
    }

    fun epochDayOf(session: StudySession): Long? =
        session.createdAt?.toDate()?.time?.let { epochDayOf(it) }

    /** إجمالي دقائق كل يوم. */
    fun minutesByDay(sessions: List<StudySession>): Map<Long, Long> =
        sessions
            .mapNotNull { session ->
                val day = epochDayOf(session) ?: return@mapNotNull null
                day to session.durationMinutes.coerceAtLeast(0L)
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, minutes) -> minutes.sum() }

    fun minutesOnDay(sessions: List<StudySession>, epochDay: Long): Long =
        sessions.sumOf { session ->
            if (epochDayOf(session) == epochDay) session.durationMinutes.coerceAtLeast(0L) else 0L
        }

    /** دقائق آخر [days] يوم شامل النهاردة، الأقدم الأول — أساس التقرير الأسبوعي. */
    fun lastDaysMinutes(sessions: List<StudySession>, days: Int, todayEpoch: Long): List<Pair<Long, Long>> {
        val wanted = days.coerceIn(1, 90)
        val byDay = minutesByDay(sessions)
        return (wanted - 1 downTo 0).map { offset ->
            val day = todayEpoch - offset
            day to (byDay[day] ?: 0L)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LiveAppConfig(
    @DocumentId val id: String = "",
    val configVersion: Long = 1L,
    val bannerTitle: String = "تحديثات سحابية فورية",
    val bannerMessage: String = "أهلاً بك في تطبيق متراكم البكالوريا برعاية وتطوير محمد رمضان الحرباوي. تصلك التحديثات والنصائح مباشرة دون إعادة تثبيت التطبيق.",
    val dailyQuote: String = "الطريق إلى القمة يبدأ بخطوة واحدة ثابتة اليوم.",
    val changelogNote: String = "الإصدار السحابي الأول — جاهز للتحكم والتحديث المباشر.",
    val aiTutorEnabled: Boolean = true,
    val pomodoroEnabled: Boolean = true,
    val forumEnabled: Boolean = true,
    val chatLocked: Boolean = false,
    val forumWelcomeMessage: String = "أهلاً بكم في منتدى ومحادثة طلاب البكالوريا! ساعدوا بعضكم باحترام وتركيز.",
    val maintenanceMode: Boolean = false,
    val forceUpdateEnabled: Boolean = false,
    val minRequiredVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val updateUrl: String = "",
    val updateMessage: String = "يتوفر تحديث جديد يحتوي على تحسينات وميزات مهمة. يرجى التحديث الآن لمتابعة استخدام التطبيق.",
    val updatedBy: String = "محمد رمضان الحرباوي",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicResource(
    @DocumentId val id: String = "",
    val subject: String = "نصائح عامة",
    val title: String = "",
    val summary: String = "",
    val url: String? = null,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
data class MediaAttachment(
    val type: String = "NONE", // "NONE", "IMAGE", "FILE", "AUDIO"
    val name: String = "",
    val mime: String = "",
    val url: String? = null,
    val base64: String? = null,
    val blobId: String? = null,
    val sizeBytes: Long = 0L,
    val durationSec: Long = 0L,
) {
    val hasContent: Boolean
        get() = type != "NONE" && (!blobId.isNullOrBlank() || !base64.isNullOrBlank() || !url.isNullOrBlank())
}

@Keep
@IgnoreExtraProperties
data class GroupChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = ChatRoom.GENERAL.id,
    val authorId: String = "",
    val authorName: String = "",
    val authorTrack: String = "",
    val authorRole: String = UserRole.STUDENT.name,
    val text: String = "",
    val replyToId: String? = null,
    val replyToName: String? = null,
    val replyToText: String? = null,
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val attachmentDurationSec: Long = 0L,
    val pinned: Boolean = false,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val authorRoleEnum: UserRole get() = UserRole.fromRaw(authorRole)
    val attachment: MediaAttachment?
        get() = MediaAttachment(
            type = attachmentType,
            name = attachmentName.orEmpty(),
            mime = attachmentMime.orEmpty(),
            url = attachmentUrl,
            base64 = attachmentBase64,
            blobId = attachmentBlobId,
            sizeBytes = attachmentSizeBytes,
            durationSec = attachmentDurationSec,
        ).takeIf { it.hasContent }
}

@Keep
@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTrack: String = "",
    val authorRole: String = UserRole.STUDENT.name,
    val subject: String = "فيزياء",
    val title: String = "",
    val body: String = "",
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val attachmentDurationSec: Long = 0L,
    val pinned: Boolean = false,
    val solved: Boolean = false,
    val replyCount: Long = 0L,
    val upvotedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val authorRoleEnum: UserRole get() = UserRole.fromRaw(authorRole)
    val attachment: MediaAttachment?
        get() = MediaAttachment(
            type = attachmentType,
            name = attachmentName.orEmpty(),
            mime = attachmentMime.orEmpty(),
            url = attachmentUrl,
            base64 = attachmentBase64,
            blobId = attachmentBlobId,
            sizeBytes = attachmentSizeBytes,
            durationSec = attachmentDurationSec,
        ).takeIf { it.hasContent }
}

@Keep
@IgnoreExtraProperties
data class ForumReply(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTrack: String = "",
    val authorRole: String = UserRole.STUDENT.name,
    val text: String = "",
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val attachmentDurationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val authorRoleEnum: UserRole get() = UserRole.fromRaw(authorRole)
    val attachment: MediaAttachment?
        get() = MediaAttachment(
            type = attachmentType,
            name = attachmentName.orEmpty(),
            mime = attachmentMime.orEmpty(),
            url = attachmentUrl,
            base64 = attachmentBase64,
            blobId = attachmentBlobId,
            sizeBytes = attachmentSizeBytes,
            durationSec = attachmentDurationSec,
        ).takeIf { it.hasContent }
}

@Keep
@IgnoreExtraProperties
data class ForumReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = "POST",
    val targetId: String = "",
    val parentPostId: String? = null,
    val targetAuthorId: String = "",
    val targetAuthorName: String = "",
    val targetSnippet: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "محادثة جديدة",
    val studyMode: String = AiStudyMode.EXPLAIN.name,
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiSavedMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromUser: Boolean = false,
    val text: String = "",
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Competition(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "فيزياء",
    val description: String = "",
    val track: String = "الكل",
    val active: Boolean = true,
    val timeLimitMinutes: Long = 10L,
    val questionCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CompetitionQuestion(
    @DocumentId val id: String = "",
    val competitionId: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val points: Long = 10L,
    val orderIndex: Long = 0L,
    val imageBase64: String = "",
    val imageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val hasHeaderImage: Boolean get() = imageBase64.isNotBlank() || imageUrl.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class CompetitionEntry(
    @DocumentId val id: String = "",
    val competitionId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val studentTrack: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val pointsEarned: Long = 0L,
    val elapsedSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LibraryBook(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "فيزياء",
    val academicYear: String = "2025/2026",
    val grade: String = "تانية بكالوريا",
    val term: String = "الترم الأول",
    val track: String = "الكل",
    val category: String = "ملخص",
    val description: String = "",
    val pdfUrl: String = "",
    val pdfBlobId: String? = null,
    val coverUrl: String? = null,
    val coverBlobId: String? = null,
    val coverTheme: String = "indigo",
    val fileSizeLabel: String? = null,
    val pagesCount: Long = 0L,
    val published: Boolean = true,
    val downloadCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val hasDirectPdf: Boolean get() = !pdfBlobId.isNullOrBlank()
    val hasUploadedCover: Boolean get() = !coverBlobId.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class SavedBook(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val lastPage: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class LocalPdfItem(
    val uriString: String,
    val title: String,
    val addedAtMillis: Long = System.currentTimeMillis(),
)

data class CoverThemePreset(
    val key: String,
    val labelAr: String,
    val startColor: Color,
    val endColor: Color,
    val accentColor: Color,
)

object LibraryDefaults {
    val academicYears = listOf("2025/2026", "2024/2025", "2026/2027", "2023/2024")
    // الصفوف المتاحة في التطبيق: أولى بكالوريا وتانية بكالوريا وأزهر.
    val grades = listOf(
        "أولى بكالوريا",
        "تانية بكالوريا",
        "أزهر",
    )

    // الكتب القديمة اتحفظت بأسماء صفوف قديمة. الدالة دي بترجّع أي قيمة قديمة
    // لاسم من الأسماء الثلاثة، عشان الكتب ماتختفيش من الفلتر ولا نحتاج نعيد حفظها.
    private val gradeAliases: Map<String, String> = mapOf(
        "أولى بكالوريا" to "أولى بكالوريا",
        "اولى بكالوريا" to "أولى بكالوريا",
        "تانية بكالوريا" to "تانية بكالوريا",
        "الثانية بكالوريا" to "تانية بكالوريا",
        "ثانية بكالوريا" to "تانية بكالوريا",
        "الصف الثالث الثانوي" to "تانية بكالوريا",
        "الصف الثالث الثانوى" to "تانية بكالوريا",
        "الثالث الثانوي" to "تانية بكالوريا",
        "ثالثة ثانوي" to "تانية بكالوريا",
        "تالتة ثانوي" to "تانية بكالوريا",
        "الثانوية العامة" to "تانية بكالوريا",
        "الصف الثاني الثانوي" to "أولى بكالوريا",
        "الصف الثانى الثانوى" to "أولى بكالوريا",
        "الثاني الثانوي" to "أولى بكالوريا",
        "ثانية ثانوي" to "أولى بكالوريا",
        "تانية ثانوي" to "أولى بكالوريا",
        "الصف الأول الثانوي" to "أولى بكالوريا",
        "الصف الاول الثانوي" to "أولى بكالوريا",
        "الأول الثانوي" to "أولى بكالوريا",
        "أولى ثانوي" to "أولى بكالوريا",
        "اولى ثانوي" to "أولى بكالوريا",
        "تانية عام" to "أولى بكالوريا",
        "ثانية عام" to "أولى بكالوريا",
        "أزهر" to "أزهر",
        "ازهري" to "أزهر",
        "أزهري" to "أزهر",
        "الأزهري" to "أزهر",
        "الثالث الأزهري" to "أزهر",
        "الصف الثالث الأزهري" to "أزهر",
        "أزهري علمي" to "أزهر",
        "أزهري أدبي" to "أزهر",
    )

    /** بيرجّع الاسم الجديد لأي صف قديم، وأي قيمة مش معروفة بترجع زي ما هي. */
    fun normalizeGrade(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return grades.first()
        gradeAliases[clean]?.let { return it }
        val compact = clean.replace("ال", "").replace(" ", "")
        gradeAliases.entries.firstOrNull { (key, _) ->
            key.replace("ال", "").replace(" ", "") == compact
        }?.let { return it.value }
        return when {
            compact.contains("ازهر") || compact.contains("أزهر") -> "أزهر"
            compact.contains("بكالوريا") -> "تانية بكالوريا"
            compact.contains("ثالث") || compact.contains("تالت") -> "تانية بكالوريا"
            compact.contains("اول") -> "أولى بكالوريا"
            compact.contains("ثاني") || compact.contains("تاني") -> "تانية بكالوريا"
            else -> clean
        }
    }
    val terms = listOf(
        "الترم الأول",
        "الترم الثاني",
        "المراجعة النهائية",
        "العام كامل",
    )
    val categories = listOf(
        "كتاب",
        "ملخص",
        "مراجعة",
        "امتحانات",
        "مذكرة",
    )
    val tracks = listOf("الكل") + BaccalaureateDefaults.tracks

    val coverThemes = listOf(
        CoverThemePreset("indigo", "نيلي ملكي", Color(0xFF1E1B4B), Color(0xFF4338CA), Color(0xFF5EEAD4)),
        CoverThemePreset("emerald", "زمردي", Color(0xFF064E3B), Color(0xFF0F766E), Color(0xFFFDE68A)),
        CoverThemePreset("crimson", "ياقوتي", Color(0xFF7F1D1D), Color(0xFFBE123C), Color(0xFFFECDD3)),
        CoverThemePreset("amber", "ذهبي دافئ", Color(0xFF78350F), Color(0xFFD97706), Color(0xFFFEF3C7)),
        CoverThemePreset("ocean", "أزرق بحري", Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFFBAE6FD)),
        CoverThemePreset("plum", "أرجواني", Color(0xFF4C1D95), Color(0xFF7C3AED), Color(0xFFDDD6FE)),
    )

    fun coverTheme(key: String): CoverThemePreset =
        coverThemes.firstOrNull { it.key == key } ?: coverThemes.first()
}

// Domain helper constants
object BaccalaureateDefaults {
    const val DEVELOPER_CREDIT = "محمد رمضان الحرباوي"
    const val PRIMARY_OWNER_EMAIL = "mhmdrmdanalhrbawy03@gmail.com"
    const val BOOTSTRAPPED_ADMIN_EMAIL = "muhammad789yv@gmail.com"
    const val APP_CLIENT_VERSION = "1.1"
    const val LIVE_CONFIG_DOC_ID = "live"

    // التطبيق مخصص للبكالوريا: شعب البكالوريا بس، من غير أي شعبة أزهرية.
    val tracks = listOf(
        "علمي علوم",
        "علمي رياضة",
        "أدبي",
    )

    val academicYears = listOf(
        "الصف الأول الثانوي",
        "الصف الثاني الثانوي (بكالوريا 2027)",
        "الصف الثالث الثانوي",
        "دراسة حرة / أخرى",
    )

    val egyptGovernorates = listOf(
        "القاهرة",
        "الجيزة",
        "الإسكندرية",
        "الدقهلية",
        "الشرقية",
        "المنوفية",
        "القليوبية",
        "البحيرة",
        "الغربية",
        "كفر الشيخ",
        "دمياط",
        "بورسعيد",
        "الإسماعيلية",
        "السويس",
        "الفيوم",
        "بني سويف",
        "المنيا",
        "أسيوط",
        "سوهاج",
        "قنا",
        "الأقصر",
        "أسوان",
        "البحر الأحمر",
        "الوادي الجديد",
        "مطروح",
        "شمال سيناء",
        "جنوب سيناء",
    )

    val subjects = listOf(
        "لغة عربية",
        "لغة إنجليزية",
        "رياضيات",
        "فيزياء",
        "كيمياء",
        "أحياء",
        "تاريخ",
        "جغرافيا",
        "فلسفة",
        "لغة ثانية",
        "تربية دينية",
        "جيولوجيا",
    )

    val dayLabels = listOf(
        1 to "السبت",
        2 to "الأحد",
        3 to "الاثنين",
        4 to "الثلاثاء",
        5 to "الأربعاء",
        6 to "الخميس",
        7 to "الجمعة",
    )

    fun dayName(dayOfWeek: Int): String =
        dayLabels.firstOrNull { it.first == dayOfWeek }?.second ?: "السبت"

    fun subjectColor(subject: String): Color = when {
        "عربي" in subject -> SubjectArabic
        "إنجليزي" in subject || "ثانية" in subject -> SubjectEnglish
        "رياض" in subject -> SubjectMath
        "فيزي" in subject -> SubjectPhysics
        "كيمي" in subject -> SubjectChemistry
        "أحي" in subject || "جيولو" in subject -> SubjectBiology
        "تاريخ" in subject -> SubjectHistory
        "جغراف" in subject -> SubjectGeography
        "فلسف" in subject -> SubjectPhilosophy
        else -> SubjectDefault
    }
}

// Structured AI Models
data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    /** نوع السؤال: "mcq" اختيار من متعدد، أو "essay" سؤال مقالي مفتوح. */
    val format: String = "mcq",
    /** نقاط لازم تتواجد في الإجابة المقالية عشان تتقبل. */
    val keyPoints: List<String> = emptyList(),
    /** إجابة نموذجية مختصرة للسؤال المقالي. */
    val modelAnswer: String = "",
    /** رقم الصفحة اللي السؤال اتولد منها، 0 لو مش معروف. */
    val page: Int = 0,
)

data class AiScheduleSuggestion(
    val dayOfWeek: Int,
    val startTime: String,
    val durationMinutes: Int,
    val subject: String,
    val title: String,
    val tip: String,
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val hasImage: Boolean = false,
)

data class Flashcard(
    val front: String,
    val back: String,
    val hint: String = "",
)

enum class AiStudyMode(val labelAr: String, val instructionAr: String) {
    EXPLAIN("شرح مبسط", "اشرح بأسلوب مبسط جداً مع تشبيه يومي ونقاط واضحة."),
    SOLVE("حل مسألة", "حل المسألة خطوة بخطوة بوضوح مع ذكر القانون المستخدم في كل خطوة والناتج النهائي."),
    EXAM_TIP("سؤال امتحاني", "وضح كيف يأتي هذا الجزء في الامتحان وأهم التركات والأخطاء الشائعة التي يقع فيها الطلاب."),
    PLAN("خطة سريعة", "ضع خطة مذاكرة تنفيذية سريعة بالدقائق لإتقان هذا الموضوع بأقل توتر."),
    MOTIVATE("تحفيز", "قدم نصيحة عملية محفزة وهادئة تساعد الطالب على التغلب على التراكم والتسويف."),
}

/** تحدي بين طالبين على نفس الأسئلة: صاحب التحدي بيلعب الأول، وأول طالب يقبل بيلعب بعده. */
data class Challenge(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val topic: String = "",
    val questionCount: Long = 0L,
    val timeLimitMinutes: Long = 10L,
    val pointsPerQuestion: Long = 10L,
    val createdBy: String = "",
    val createdByName: String = "",
    val status: String = "OPEN",
    val visibility: String = "PUBLIC",
    val challengerScore: Long = 0L,
    val challengerPoints: Long = 0L,
    val challengerSeconds: Long = 0L,
    val opponentId: String = "",
    val opponentName: String = "",
    val opponentScore: Long = 0L,
    val opponentPoints: Long = 0L,
    val opponentSeconds: Long = 0L,
    val winnerId: String = "",
    val questions: List<ChallengeQuestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/** سؤال جوه التحدي، متخزن مع التحدي نفسه. */
data class ChallengeQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val points: Long = 10L,
    /** "mcq" أو "essay". الوثائق القديمة مفيهاش الحقل ده فبتتقرأ كاختيار من متعدد. */
    val format: String = "mcq",
    /** نقاط الإجابة النموذجية للسؤال المقالي. */
    val keyPoints: List<String> = emptyList(),
    /** إجابة نموذجية مختصرة للسؤال المقالي. */
    val modelAnswer: String = "",
    /** رقم الصفحة اللي السؤال اتولد منها، 0 لو مش معروف. */
    val page: Int = 0,
)

/** كتاب من مكتبة بوتي بنستخدمه مصدر لأسئلة الذكاء الاصطناعي. */
data class BookSource(
    val title: String,
    val description: String = "",
    val category: String = "",
    val section: String = "",
    /** مسار النسخة المنزّلة على الجهاز، اللي بنقرا منه الصفحات. */
    val localUri: String = "",
)

/** تصحيح الذكاء الاصطناعي لإجابة سؤال مقالي. */
data class EssayGrade(
    val score: Int = 0,
    val maxScore: Int = 10,
    val verdict: String = "",
    val missing: List<String> = emptyList(),
    val modelAnswer: String = "",
) {
    /** الدرجة من 10 بتتحسب ناجحة من 6. */
    val passed: Boolean get() = score >= 6
}

enum class QuizDifficulty(val labelAr: String, val promptLabel: String) {
    BASIC("أساسي", "مستوى أساسي لتثبيت الفهم"),
    MEDIUM("متوسط", "مستوى متوسط مناسب للتدريب"),
    EXAM("امتحاني صعب", "مستوى أسئلة امتحانات البكالوريا المتقدمة والتركات"),
}

data class AchievementBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val unlocked: Boolean,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class StudyVideo(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val grade: String = "تانية بكالوريا",
    val term: String = "الترم الأول",
    val description: String = "",
    /** "YOUTUBE", "DIRECT_URL", or "UPLOADED" */
    val sourceType: String = "YOUTUBE",
    val videoUrl: String = "",
    val videoBlobId: String? = null,
    val youtubeId: String? = null,
    val thumbnailUrl: String? = null,
    val fileSizeLabel: String? = null,
    val durationLabel: String = "",
    val published: Boolean = true,
    val viewsCount: Long = 0L,
    val likedBy: List<String> = emptyList(),
    val createdBy: String = "",
    val createdByName: String = "",
    /** الوحدة اللي الدرس جواها (video_units)، وترتيبه جوه الوحدة. */
    val unitId: String? = null,
    val order: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object YouTubeUrlHelper {
    private val validIdRegex = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val patterns = listOf(
        Regex("""(?:youtube\.com/watch\?.*?v=|youtube\.com/embed/|youtube\.com/shorts/|youtube\.com/live/|youtu\.be/)([A-Za-z0-9_-]{11})"""),
        Regex("""^([A-Za-z0-9_-]{11})$"""),
    )

    fun isValidVideoId(videoId: String?): Boolean =
        videoId != null && validIdRegex.matches(videoId.trim())

    fun extractVideoId(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        for (pattern in patterns) {
            val match = pattern.find(cleaned)
            val id = match?.groupValues?.getOrNull(1)
            if (!id.isNullOrBlank()) return id
        }
        return null
    }

    fun thumbnailUrl(videoId: String): String =
        "https://img.youtube.com/vi/$videoId/maxresdefault.jpg"

    fun thumbnailFallbackUrls(videoId: String): List<String> = listOf(
        "https://img.youtube.com/vi/$videoId/maxresdefault.jpg",
        "https://img.youtube.com/vi/$videoId/sddefault.jpg",
        "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
    )

    fun extractVideoIdFromThumbnailUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val match = Regex("""img\.youtube\.com/vi/([A-Za-z0-9_-]{11})/""").find(url)
        return match?.groupValues?.getOrNull(1)
    }

    fun embedUrl(
        videoId: String,
        useNoCookie: Boolean = true,
        startSeconds: Int = 0,
        origin: String? = null,
    ): String {
        val host = if (useNoCookie) "www.youtube-nocookie.com" else "www.youtube.com"
        val base = "https://$host/embed/$videoId?playsinline=1&rel=0&modestbranding=1&fs=1&enablejsapi=1"
        val withStart = if (startSeconds > 0) "$base&start=$startSeconds" else base
        return if (!origin.isNullOrBlank() && origin.startsWith("https://")) {
            "$withStart&origin=$origin&widget_referrer=$origin"
        } else {
            withStart
        }
    }

    fun watchUrl(videoId: String, startSeconds: Int = 0): String =
        if (startSeconds > 0) {
            "https://www.youtube.com/watch?v=$videoId&t=${startSeconds}s"
        } else {
            "https://www.youtube.com/watch?v=$videoId"
        }

    fun isAllowedEmbedHost(host: String?): Boolean {
        val h = host?.lowercase().orEmpty()
        return h == "youtube.com" ||
            h == "www.youtube.com" ||
            h == "m.youtube.com" ||
            h == "youtube-nocookie.com" ||
            h == "www.youtube-nocookie.com" ||
            h == "youtu.be" ||
            h.endsWith(".youtube.com") ||
            h.endsWith(".youtube-nocookie.com") ||
            h.endsWith(".googlevideo.com") ||
            h.endsWith(".ytimg.com") ||
            h.endsWith(".gstatic.com") ||
            h.endsWith(".googleapis.com")
    }
}

@Keep
@IgnoreExtraProperties
data class SavedNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    /** "TEXT", "IMAGE", or "VOICE" */
    val type: String = "TEXT",
    val title: String = "",
    val body: String = "",
    val subject: String = "عام",
    val mediaBlobId: String? = null,
    val mediaMime: String? = null,
    val mediaName: String? = null,
    val mediaDurationSec: Long = 0L,
    val mediaSizeBytes: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isImage: Boolean get() = type == "IMAGE"
    val isVoice: Boolean get() = type == "VOICE"
    val isText: Boolean get() = type == "TEXT"
}
