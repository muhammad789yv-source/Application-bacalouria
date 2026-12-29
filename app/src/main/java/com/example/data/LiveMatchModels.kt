package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class LiveMatchMode(val labelAr: String) {
    DUEL("مواجهة 1 ضد 1"),
    TEAM("فرق العباقرة");

    companion object {
        fun fromRaw(raw: String): LiveMatchMode =
            entries.firstOrNull { it.name == raw } ?: TEAM
    }
}

enum class LiveMatchStatus(val labelAr: String) {
    LOBBY("غرفة الانتظار"),
    LIVE("مباشر الآن"),
    PAUSED("متوقف مؤقتاً"),
    FINISHED("انتهت المباراة");

    companion object {
        fun fromRaw(raw: String): LiveMatchStatus =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class LiveMatchPhase(val labelAr: String) {
    WAITING("بانتظار السؤال"),
    QUESTION_OPEN("السؤال مفتوح"),
    BUZZED("ضغط البازر!"),
    REVEALED("كشف الإجابة"),
    SUMMARY("الملخص النهائي");

    companion object {
        fun fromRaw(raw: String): LiveMatchPhase =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class LiveVoiceMode(val labelAr: String, val shortAr: String) {
    HOST_ONLY("المالك فقط", "المالك"),
    BUZZED_ONLY("اللي ضغط البازر", "البازر"),
    TEAM_A("ميك الفريق الأول", "فريق أ"),
    TEAM_B("ميك الفريق الثاني", "فريق ب"),
    OPEN_STAGE("صوت مفتوح للطرفين", "مفتوح");

    companion object {
        fun fromRaw(raw: String): LiveVoiceMode =
            entries.firstOrNull { it.name == raw } ?: HOST_ONLY
    }
}

enum class LiveQuestionType(val labelAr: String) {
    MCQ("اختيار من متعدد"),
    TRUE_FALSE("صح أو خطأ"),
    ORAL_BUZZER("شفهي مباشر / بازر");

    companion object {
        fun fromRaw(raw: String): LiveQuestionType =
            entries.firstOrNull { it.name == raw } ?: MCQ
    }
}

enum class LiveDifficulty(val labelAr: String, val defaultPoints: Long) {
    EASY("سهل", 10L),
    MEDIUM("متوسط", 20L),
    HARD("صعب", 30L);

    companion object {
        fun fromRaw(raw: String): LiveDifficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class AudienceReaction(val emoji: String, val labelAr: String) {
    CLAP("👏", "تصفيق"),
    FIRE("🔥", "حماس"),
    HEART("❤️", "إعجاب"),
    BRAIN("🧠", "عبقري"),
    TROPHY("🏆", "بطل"),
    WOW("😮", "واو");

    companion object {
        fun fromRaw(raw: String): AudienceReaction? =
            entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class LiveMatch(
    @DocumentId val id: String = "",
    val title: String = "",
    val joinCode: String = "",
    val mode: String = LiveMatchMode.TEAM.name,
    val visibility: String = "PUBLIC",
    val status: String = LiveMatchStatus.LOBBY.name,
    val phase: String = LiveMatchPhase.WAITING.name,
    val hostId: String = "",
    val hostName: String = "",
    val hostPresent: Boolean = true,
    val roundName: String = "جولة المعلومات العامة",
    val teamAName: String = "الفريق الأول",
    val teamBName: String = "الفريق الثاني",
    val teamACaptainId: String = "",
    val teamACaptainName: String = "",
    val teamBCaptainId: String = "",
    val teamBCaptainName: String = "",
    val teamAMemberUids: List<String> = emptyList(),
    val teamBMemberUids: List<String> = emptyList(),
    val teamAMemberNames: List<String> = emptyList(),
    val teamBMemberNames: List<String> = emptyList(),
    val teamAScore: Long = 0L,
    val teamBScore: Long = 0L,
    val teamACorrect: Long = 0L,
    val teamBCorrect: Long = 0L,
    val teamAAnswered: Long = 0L,
    val teamBAnswered: Long = 0L,
    val teamAStreak: Long = 0L,
    val teamBStreak: Long = 0L,
    val teamAAvgMs: Long = 0L,
    val teamBAvgMs: Long = 0L,
    val currentQuestionIndex: Long = -1L,
    val questionCount: Long = 0L,
    val timerSecondsPerQuestion: Long = 30L,
    val timerEndsAtMs: Long = 0L,
    val timerPausedRemainingSec: Long = 0L,
    val timerRunning: Boolean = false,
    val buzzerOpen: Boolean = false,
    val buzzedTeam: String = "NONE",
    val buzzedByUid: String = "",
    val buzzedByName: String = "",
    val buzzedAtMs: Long = 0L,
    val teamASelectedOption: Long = -1L,
    val teamBSelectedOption: Long = -1L,
    val teamAAnswerTimeMs: Long = 0L,
    val teamBAnswerTimeMs: Long = 0L,
    val stealAllowed: Boolean = true,
    val allowLateJoin: Boolean = true,
    val winnerTeam: String = "NONE",
    val voiceEnabled: Boolean = true,
    val voiceMode: String = LiveVoiceMode.OPEN_STAGE.name,
    val mutedUids: List<String> = emptyList(),
    val activeSpeakerUid: String = "",
    val activeSpeakerName: String = "",
    val activeSpeakerRole: String = "NONE",
    val activeSpeakerLevel: Long = 0L,
    val activeSpeakerUpdatedAtMs: Long = 0L,
    val questionOpenedAtMs: Long = 0L,
    // Audience & flexible team/capacity configuration (all safely defaulted for legacy docs)
    val teamCount: Long = 2L,
    val maxPlayersPerTeam: Long = 5L,
    val maxSpectators: Long = 100L,
    val audienceEnabled: Boolean = true,
    val audienceChatEnabled: Boolean = true,
    val audiencePollActive: Boolean = false,
    val audiencePollQuestionIndex: Long = -1L,
    val eliminatedOptions: List<Long> = emptyList(),
    val doublePointsActive: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val modeEnum: LiveMatchMode get() = LiveMatchMode.fromRaw(mode)
    val statusEnum: LiveMatchStatus get() = LiveMatchStatus.fromRaw(status)
    val phaseEnum: LiveMatchPhase get() = LiveMatchPhase.fromRaw(phase)
    val voiceModeEnum: LiveVoiceMode get() = LiveVoiceMode.fromRaw(voiceMode)
    val safeTeamCount: Int get() = teamCount.toInt().coerceIn(2, 4)
    val safeMaxPlayersPerTeam: Int get() = maxPlayersPerTeam.toInt().coerceIn(1, 15)
    val safeMaxSpectators: Int get() = maxSpectators.toInt().coerceIn(0, 200)

    fun teamOfUser(uid: String, extraTeams: List<LiveExtraTeam> = emptyList()): String = when {
        uid in teamAMemberUids -> "A"
        uid in teamBMemberUids -> "B"
        else -> extraTeams.firstOrNull { uid in it.memberUids }?.teamKey ?: "NONE"
    }

    fun allTeamSlots(extraTeams: List<LiveExtraTeam>): List<LiveTeamSlot> {
        val out = mutableListOf(
            LiveTeamSlot(
                key = "A",
                name = teamAName,
                captainId = teamACaptainId,
                captainName = teamACaptainName,
                memberUids = teamAMemberUids,
                memberNames = teamAMemberNames,
                score = teamAScore,
                correct = teamACorrect,
                answered = teamAAnswered,
                streak = teamAStreak,
                avgMs = teamAAvgMs,
                selectedOption = teamASelectedOption,
                answerTimeMs = teamAAnswerTimeMs,
            ),
            LiveTeamSlot(
                key = "B",
                name = teamBName,
                captainId = teamBCaptainId,
                captainName = teamBCaptainName,
                memberUids = teamBMemberUids,
                memberNames = teamBMemberNames,
                score = teamBScore,
                correct = teamBCorrect,
                answered = teamBAnswered,
                streak = teamBStreak,
                avgMs = teamBAvgMs,
                selectedOption = teamBSelectedOption,
                answerTimeMs = teamBAnswerTimeMs,
            ),
        )
        if (safeTeamCount >= 3) {
            extraTeams.firstOrNull { it.teamKey == "C" }?.let { c ->
                out.add(c.toSlot())
            }
        }
        if (safeTeamCount >= 4) {
            extraTeams.firstOrNull { it.teamKey == "D" }?.let { d ->
                out.add(d.toSlot())
            }
        }
        return out
    }

    fun canUserSpeak(uid: String, isAdmin: Boolean, extraTeams: List<LiveExtraTeam> = emptyList()): Boolean {
        if (!voiceEnabled) return false
        if (isAdmin) return true
        if (uid in mutedUids) return false
        val inExtra = extraTeams.any { uid in it.memberUids }
        return when (voiceModeEnum) {
            LiveVoiceMode.HOST_ONLY -> false
            LiveVoiceMode.OPEN_STAGE -> uid in teamAMemberUids || uid in teamBMemberUids || inExtra
            LiveVoiceMode.TEAM_A -> uid in teamAMemberUids
            LiveVoiceMode.TEAM_B -> uid in teamBMemberUids
            LiveVoiceMode.BUZZED_ONLY -> buzzedByUid == uid
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LiveExtraTeam(
    @DocumentId val id: String = "",
    val teamKey: String = "C",
    val teamName: String = "الفريق الثالث",
    val captainId: String = "",
    val captainName: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val score: Long = 0L,
    val correct: Long = 0L,
    val answered: Long = 0L,
    val streak: Long = 0L,
    val avgMs: Long = 0L,
    val selectedOption: Long = -1L,
    val answerTimeMs: Long = 0L,
    val updatedAt: Timestamp? = null,
) {
    fun toSlot(): LiveTeamSlot = LiveTeamSlot(
        key = teamKey,
        name = teamName,
        captainId = captainId,
        captainName = captainName,
        memberUids = memberUids,
        memberNames = memberNames,
        score = score,
        correct = correct,
        answered = answered,
        streak = streak,
        avgMs = avgMs,
        selectedOption = selectedOption,
        answerTimeMs = answerTimeMs,
    )
}

data class LiveTeamSlot(
    val key: String,
    val name: String,
    val captainId: String,
    val captainName: String,
    val memberUids: List<String>,
    val memberNames: List<String>,
    val score: Long,
    val correct: Long,
    val answered: Long,
    val streak: Long,
    val avgMs: Long,
    val selectedOption: Long,
    val answerTimeMs: Long,
)

@Keep
@IgnoreExtraProperties
data class LiveAudienceMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "مشاهد",
    val cheeringTeam: String = "NONE",
    val reaction: String = "",
    val reactionAtMs: Long = 0L,
    val pollQuestionIndex: Long = -1L,
    val pollOption: Long = -1L,
    val joinedAtMs: Long = 0L,
    val lastSeenAtMs: Long = 0L,
) {
    val reactionEnum: AudienceReaction? get() = AudienceReaction.fromRaw(reaction)
}

@Keep
@IgnoreExtraProperties
data class LiveMatchQuestion(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val category: String = "معلومات عامة",
    val questionType: String = LiveQuestionType.MCQ.name,
    val difficulty: String = LiveDifficulty.MEDIUM.name,
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val oralAnswer: String = "",
    val explanation: String = "",
    val hint: String = "",
    val points: Long = 20L,
    val timeSeconds: Long = 30L,
    val orderIndex: Long = 0L,
    val imageBase64: String = "",
    val imageUrl: String = "",
    val createdAt: Timestamp? = null,
) {
    val typeEnum: LiveQuestionType get() = LiveQuestionType.fromRaw(questionType)
    val difficultyEnum: LiveDifficulty get() = LiveDifficulty.fromRaw(difficulty)
    val hasHeaderImage: Boolean get() = imageBase64.isNotBlank() || imageUrl.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class LiveVoicePacket(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "TEAM_A",
    val seq: Long = 0L,
    val audioBase64: String = "",
    val sampleRate: Long = 8000L,
    val level: Long = 0L,
    val createdAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveMatchEvent(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val questionId: String = "",
    val questionIndex: Long = 0L,
    val category: String = "معلومات عامة",
    val difficulty: String = LiveDifficulty.MEDIUM.name,
    val team: String = "A",
    val userId: String = "",
    val userName: String = "",
    val correct: Boolean = false,
    val pointsDelta: Long = 0L,
    val responseMs: Long = 0L,
    val selectedOption: Long = -1L,
    val isSteal: Boolean = false,
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveMatchMessage(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "SPECTATOR",
    val text: String = "",
    val createdAt: Timestamp? = null,
)

data class CategoryStat(
    val category: String,
    val teamAAnswered: Int,
    val teamACorrect: Int,
    val teamBAnswered: Int,
    val teamBCorrect: Int,
) {
    val teamAAccuracy: Float get() = if (teamAAnswered == 0) 0f else teamACorrect.toFloat() / teamAAnswered
    val teamBAccuracy: Float get() = if (teamBAnswered == 0) 0f else teamBCorrect.toFloat() / teamBAnswered
}

data class PlayerMvpStat(
    val userId: String,
    val userName: String,
    val team: String,
    val correctCount: Int,
    val totalCount: Int,
    val netPoints: Long,
    val avgResponseMs: Long,
)

data class ScoreProgressionPoint(
    val stepIndex: Int,
    val label: String,
    val teamAScore: Long,
    val teamBScore: Long,
)

data class LiveMatchAnalytics(
    val totalEvents: Int,
    val teamAAccuracy: Float,
    val teamBAccuracy: Float,
    val teamAAvgSec: Float,
    val teamBAvgSec: Float,
    val teamASteals: Int,
    val teamBSteals: Int,
    val categoryStats: List<CategoryStat>,
    val mvpList: List<PlayerMvpStat>,
    val scoreTimeline: List<ScoreProgressionPoint>,
    val teamAStrongestCategory: String?,
    val teamBStrongestCategory: String?,
)

data class DraftLiveQuestion(
    val category: String,
    val type: LiveQuestionType,
    val difficulty: LiveDifficulty,
    val questionText: String,
    val options: List<String>,
    val correctIndex: Int,
    val oralAnswer: String = "",
    val explanation: String = "",
    val hint: String = "",
    val points: Long = difficulty.defaultPoints,
    val timeSeconds: Long = 30L,
    val imageBase64: String = "",
    val imageUrl: String = "",
)

object AbaqiraQuestionBank {
    val categories = listOf(
        "العلم",
        "الأدب",
        "التاريخ",
        "الجغرافيا",
        "الثقافة الإسلامية",
        "الرياضة",
        "معلومات عامة",
        "الفيزياء",
        "الكيمياء",
        "الأحياء",
        "الرياضيات",
        "اللغة العربية",
        "اللغة الإنجليزية",
    )

    val starterPack: List<DraftLiveQuestion> = listOf(
        DraftLiveQuestion(
            category = "العلم",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.EASY,
            questionText = "ما هو الكوكب المعروف باسم الكوكب الأحمر في المجموعة الشمسية؟",
            options = listOf("الزهرة", "المريخ", "المشتري", "عطارد"),
            correctIndex = 1,
            explanation = "يرجع لونه الأحمر إلى وفرة أكسيد الحديد (الصدأ) على سطحه.",
            hint = "يقع مباشرة بعد كوكب الأرض.",
            points = 10L,
            timeSeconds = 20L,
        ),
        DraftLiveQuestion(
            category = "التاريخ",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.MEDIUM,
            questionText = "من هو القائد المسلم الذي فتح مصر عام 20 هـ؟",
            options = listOf("خالد بن الوليد", "عمرو بن العاص", "صلاح الدين الأيوبي", "طارق بن زياد"),
            correctIndex = 1,
            explanation = "فتح عمرو بن العاص مصر في عهد الخليفة عمر بن الخطاب رضي الله عنه.",
            hint = "أسس مدينة الفسطاط.",
            points = 20L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "الأدب",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.EASY,
            questionText = "من الأديب المصري الوحيد الحائز على جائزة نوبل في الأدب؟",
            options = listOf("طه حسين", "نجيب محفوظ", "عباس العقاد", "توفيق الحكيم"),
            correctIndex = 1,
            explanation = "فاز نجيب محفوظ بجائزة نوبل في الأدب عام 1988.",
            hint = "صاحب ثلاثية القاهرة (بين القصرين، قصر الشوق، السكرية).",
            points = 10L,
            timeSeconds = 20L,
        ),
        DraftLiveQuestion(
            category = "الفيزياء",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.MEDIUM,
            questionText = "ما وحدة قياس شدة التيار الكهربائي في النظام الدولي (SI)؟",
            options = listOf("الفولت", "الأوم", "الأمبير", "الواط"),
            correctIndex = 2,
            explanation = "الأمبير = كولوم / ثانية.",
            hint = "نسبةً للعالم الفرنسي أندريه ماري أمبير.",
            points = 20L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "الجغرافيا",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.EASY,
            questionText = "أي الدول الآتية تقع فيها منابع النيل الأزرق؟",
            options = listOf("أوغندا", "إثيوبيا", "السودان", "كينيا"),
            correctIndex = 1,
            explanation = "ينبع النيل الأزرق من بحيرة تانا في إثيوبيا.",
            hint = "تقع في القرن الأفريقي.",
            points = 10L,
            timeSeconds = 20L,
        ),
        DraftLiveQuestion(
            category = "الثقافة الإسلامية",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.EASY,
            questionText = "ما السورة القرآنية التي تُعرف بأنها تعدل ثلث القرآن؟",
            options = listOf("الفاتحة", "الإخلاص", "يس", "الكوثر"),
            correctIndex = 1,
            explanation = "قال النبي ﷺ إن سورة الإخلاص (قل هو الله أحد) تعدل ثلث القرآن.",
            hint = "أربع آيات قصيرة عن التوحيد.",
            points = 10L,
            timeSeconds = 20L,
        ),
        DraftLiveQuestion(
            category = "الكيمياء",
            type = LiveQuestionType.TRUE_FALSE,
            difficulty = LiveDifficulty.EASY,
            questionText = "صح أم خطأ: الرمز الكيميائي لعنصر الذهب هو Ag.",
            options = listOf("صح", "خطأ"),
            correctIndex = 1,
            explanation = "رمز الذهب هو Au، بينما Ag هو رمز الفضة.",
            hint = "الفضة تبدأ بحرف الألف والغين في اللاتينية Argentum.",
            points = 10L,
            timeSeconds = 15L,
        ),
        DraftLiveQuestion(
            category = "الأحياء",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.MEDIUM,
            questionText = "ما العضو المسؤول عن إنتاج هرمون الإنسولين في جسم الإنسان؟",
            options = listOf("الكبد", "البنكرياس", "الكُلى", "الطحال"),
            correctIndex = 1,
            explanation = "تُفرز خلايا بيتا في جزر لانجرهانز بالبنكرياس هرمون الإنسولين.",
            hint = "يقع خلف المعدة.",
            points = 20L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "الرياضيات",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.MEDIUM,
            questionText = "إذا كانت 3س + 5 = 20، فما قيمة س؟",
            options = listOf("3", "4", "5", "6"),
            correctIndex = 2,
            explanation = "3س = 15، إذن س = 5.",
            hint = "اطرح 5 من الطرفين أولاً.",
            points = 20L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "الرياضة",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.EASY,
            questionText = "كم عدد مرات فوز منتخب مصر بكأس الأمم الأفريقية (الرقم القياسي)؟",
            options = listOf("5 مرات", "6 مرات", "7 مرات", "8 مرات"),
            correctIndex = 2,
            explanation = "يتصدر منتخب مصر القارة بسبعة ألقاب كان آخرها عام 2010.",
            hint = "فاز بها ثلاث مرات متتالية 2006، 2008، 2010.",
            points = 10L,
            timeSeconds = 20L,
        ),
        DraftLiveQuestion(
            category = "اللغة العربية",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.HARD,
            questionText = "ما نوع المشتق في كلمة (مِفتاح) في قولنا: «القراءة مِفتاح المعرفة»؟",
            options = listOf("اسم فاعل", "اسم مفعول", "اسم آلة", "صيغة مبالغة"),
            correctIndex = 2,
            explanation = "مِفتاح على وزن مِفعال وهو من أوزان اسم الآلة القياسية.",
            hint = "أداة يُستخدم بها الفعل.",
            points = 30L,
            timeSeconds = 30L,
        ),
        DraftLiveQuestion(
            category = "العلم",
            type = LiveQuestionType.ORAL_BUZZER,
            difficulty = LiveDifficulty.HARD,
            questionText = "جولة البازر الشفهية: ما اسم الظاهرة التي ينحني فيها الضوء عند انتقاله بين وسطين مختلفين في الكثافة الضوئية؟",
            options = emptyList(),
            correctIndex = -1,
            oralAnswer = "انكسار الضوء (Refraction)",
            explanation = "يحدث انكسار الضوء بسبب تغيّر سرعة الضوء عند انتقاله من وسط إلى آخر.",
            hint = "لذلك يبدو القلم مكسوراً داخل كوب ماء.",
            points = 30L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "التاريخ",
            type = LiveQuestionType.ORAL_BUZZER,
            difficulty = LiveDifficulty.HARD,
            questionText = "جولة البازر الشفهية: في أي عام تم افتتاح قناة السويس للملاحة العالمية؟",
            options = emptyList(),
            correctIndex = -1,
            oralAnswer = "عام 1869م",
            explanation = "افتُتحت قناة السويس في 17 نوفمبر 1869 في عهد الخديوي إسماعيل.",
            hint = "في النصف الثاني من القرن التاسع عشر.",
            points = 30L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "معلومات عامة",
            type = LiveQuestionType.TRUE_FALSE,
            difficulty = LiveDifficulty.MEDIUM,
            questionText = "صح أم خطأ: عاصمة أستراليا هي مدينة سيدني.",
            options = listOf("صح", "خطأ"),
            correctIndex = 1,
            explanation = "عاصمة أستراليا الرسمية هي كانبرا وليست سيدني.",
            hint = "أكبر مدينة ليست دائماً العاصمة.",
            points = 20L,
            timeSeconds = 15L,
        ),
        DraftLiveQuestion(
            category = "الأدب",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.HARD,
            questionText = "من الشاعر الذي لُقّب بـ «أمير الشعراء»؟",
            options = listOf("حافظ إبراهيم", "أحمد شوقي", "المتنبي", "محمود سامي البارودي"),
            correctIndex = 1,
            explanation = "بايع الشعراء العرب أحمد شوقي أميراً للشعراء عام 1927.",
            hint = "كتب مسرحيات شعرية شهيرة مثل مجنون ليلى.",
            points = 30L,
            timeSeconds = 25L,
        ),
        DraftLiveQuestion(
            category = "العلوم",
            type = LiveQuestionType.MCQ,
            difficulty = LiveDifficulty.HARD,
            questionText = "ما أسرع جسم أو موجة في الفراغ وفق قوانين الفيزياء الحديثة؟",
            options = listOf("الصوت", "الضوء", "النيوترون", "الموجة الزلزالية"),
            correctIndex = 1,
            explanation = "تبلغ سرعة الضوء في الفراغ نحو 300,000 كم/ثانية.",
            hint = "الأساس في النظرية النسبية لأينشتاين.",
            points = 30L,
            timeSeconds = 20L,
        ),
    )

    fun parseBulkQuestions(rawText: String, defaultCategory: String, defaultDifficulty: LiveDifficulty): List<DraftLiveQuestion> {
        val out = mutableListOf<DraftLiveQuestion>()
        rawText.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isBlank()) return@forEach
            val parts = trimmed.split("|").map { it.trim() }
            if (parts.size < 6) return@forEach
            val qText = parts[0]
            if (qText.length < 3) return@forEach
            val opts = listOf(parts[1], parts[2], parts[3], parts[4])
            if (opts.any { it.isBlank() }) return@forEach
            val rawAns = parts[5].toIntOrNull() ?: 1
            val correctIdx = if (rawAns in 1..4) rawAns - 1 else rawAns.coerceIn(0, 3)
            val cat = parts.getOrNull(6)?.takeIf { it.isNotBlank() } ?: defaultCategory
            val diff = when (parts.getOrNull(7)?.trim()?.uppercase()) {
                "EASY", "سهل" -> LiveDifficulty.EASY
                "HARD", "صعب" -> LiveDifficulty.HARD
                else -> defaultDifficulty
            }
            val expl = parts.getOrNull(8).orEmpty()
            out.add(
                DraftLiveQuestion(
                    category = cat.take(60),
                    type = LiveQuestionType.MCQ,
                    difficulty = diff,
                    questionText = qText.take(800),
                    options = opts.map { it.take(200) },
                    correctIndex = correctIdx,
                    explanation = expl.take(800),
                    points = diff.defaultPoints,
                    timeSeconds = 30L,
                ),
            )
        }
        return out
    }
}

fun computeLiveMatchAnalytics(match: LiveMatch, events: List<LiveMatchEvent>): LiveMatchAnalytics {
    val sortedEvents = events.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    val teamAEvents = sortedEvents.filter { it.team == "A" }
    val teamBEvents = sortedEvents.filter { it.team == "B" }

    val teamAAcc = if (teamAEvents.isEmpty()) 0f else teamAEvents.count { it.correct }.toFloat() / teamAEvents.size
    val teamBAcc = if (teamBEvents.isEmpty()) 0f else teamBEvents.count { it.correct }.toFloat() / teamBEvents.size
    val teamAAvg = if (teamAEvents.isEmpty()) 0f else teamAEvents.filter { it.responseMs > 0 }.map { it.responseMs }.average().takeIf { !it.isNaN() }?.toFloat()?.div(1000f) ?: 0f
    val teamBAvg = if (teamBEvents.isEmpty()) 0f else teamBEvents.filter { it.responseMs > 0 }.map { it.responseMs }.average().takeIf { !it.isNaN() }?.toFloat()?.div(1000f) ?: 0f

    val categoryStats = sortedEvents.groupBy { it.category }.map { (cat, list) ->
        val aList = list.filter { it.team == "A" }
        val bList = list.filter { it.team == "B" }
        CategoryStat(
            category = cat,
            teamAAnswered = aList.size,
            teamACorrect = aList.count { it.correct },
            teamBAnswered = bList.size,
            teamBCorrect = bList.count { it.correct },
        )
    }.sortedByDescending { it.teamAAnswered + it.teamBAnswered }

    val strongestA = categoryStats.filter { it.teamAAnswered > 0 }.maxByOrNull { it.teamAAccuracy * 10 + it.teamACorrect }?.category
    val strongestB = categoryStats.filter { it.teamBAnswered > 0 }.maxByOrNull { it.teamBAccuracy * 10 + it.teamBCorrect }?.category

    val mvpList = sortedEvents
        .filter { it.userName.isNotBlank() }
        .groupBy { "${it.team}_${it.userId.ifBlank { it.userName }}" }
        .map { (_, list) ->
            val first = list.first()
            val times = list.mapNotNull { it.responseMs.takeIf { ms -> ms > 0 } }
            PlayerMvpStat(
                userId = first.userId,
                userName = first.userName,
                team = first.team,
                correctCount = list.count { it.correct },
                totalCount = list.size,
                netPoints = list.sumOf { it.pointsDelta },
                avgResponseMs = if (times.isEmpty()) 0L else times.average().toLong(),
            )
        }
        .sortedWith(compareByDescending<PlayerMvpStat> { it.netPoints }.thenByDescending { it.correctCount }.thenBy { it.avgResponseMs })

    var runA = 0L
    var runB = 0L
    val timeline = mutableListOf(ScoreProgressionPoint(0, "البداية", 0L, 0L))
    sortedEvents.forEachIndexed { idx, ev ->
        if (ev.team == "A") runA += ev.pointsDelta else runB += ev.pointsDelta
        timeline.add(
            ScoreProgressionPoint(
                stepIndex = idx + 1,
                label = "س${(ev.questionIndex + 1).coerceAtLeast(1)}",
                teamAScore = runA,
                teamBScore = runB,
            ),
        )
    }
    if (timeline.size == 1 && (match.teamAScore != 0L || match.teamBScore != 0L)) {
        timeline.add(ScoreProgressionPoint(1, "الحالي", match.teamAScore, match.teamBScore))
    }

    return LiveMatchAnalytics(
        totalEvents = sortedEvents.size,
        teamAAccuracy = teamAAcc,
        teamBAccuracy = teamBAcc,
        teamAAvgSec = teamAAvg,
        teamBAvgSec = teamBAvg,
        teamASteals = teamAEvents.count { it.isSteal && it.correct },
        teamBSteals = teamBEvents.count { it.isSteal && it.correct },
        categoryStats = categoryStats,
        mvpList = mvpList,
        scoreTimeline = timeline,
        teamAStrongestCategory = strongestA,
        teamBStrongestCategory = strongestB,
    )
}
