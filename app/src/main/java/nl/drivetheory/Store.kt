package nl.drivetheory

import android.content.Context
import android.content.SharedPreferences
import kotlin.random.Random

/** All progress lives on the device in SharedPreferences. */
class Store(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("progress", Context.MODE_PRIVATE)

    // lessons
    fun lessonDone(id: String) = p.getBoolean("lesson_$id", false)
    fun setLessonDone(id: String) = p.edit().putBoolean("lesson_$id", true).apply()
    fun lessonsDoneCount() = Content.lessons.count { lessonDone(it.id) }

    // signs (Leitner box 0..5)
    fun signBox(id: String) = p.getInt("sign_$id", 0)
    fun signSeen(id: String) = p.contains("sign_$id")
    fun answerSign(id: String, knew: Boolean) {
        val b = if (knew) (signBox(id) + 1).coerceAtMost(5) else 0
        p.edit().putInt("sign_$id", b).apply()
    }
    fun signsMastered() = Content.signs.count { signBox(it.id) >= 3 }

    // questions
    fun right(id: String) = p.getInt("qr_$id", 0)
    fun wrong(id: String) = p.getInt("qw_$id", 0)
    fun recordAnswer(q: Question, correct: Boolean) {
        val key = (if (correct) "qr_" else "qw_") + q.id
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply()
        q.signId?.let { if (q.id.startsWith("sign_")) answerSign(it, correct) }
    }

    // puzzles
    fun puzzleSolved(id: String) = p.getBoolean("pz_$id", false)
    fun setPuzzleSolved(id: String) = p.edit().putBoolean("pz_$id", true).apply()
    fun puzzlesSolvedCount() = Content.scenes.count { puzzleSolved(it.id) }

    // exams: "epochMillis:score" joined with ';'
    fun exams(): List<Pair<Long, Int>> =
        (p.getString("exams", "") ?: "").split(";").filter { it.contains(":") }.mapNotNull {
            val parts = it.split(":")
            val t = parts[0].toLongOrNull(); val s = parts[1].toIntOrNull()
            if (t != null && s != null) t to s else null
        }
    fun addExam(score: Int) {
        val cur = p.getString("exams", "") ?: ""
        val entry = "${System.currentTimeMillis()}:$score"
        val list = (cur.split(";").filter { it.isNotBlank() } + entry).takeLast(30)
        p.edit().putString("exams", list.joinToString(";")).apply()
    }

    fun resetAll() = p.edit().clear().apply()
}

object QuestionGen {
    const val EXAM_SIZE = 50
    const val PASS_MARK = 44
    const val EXAM_MINUTES = 30

    /** "What does this sign mean?" for every sign, with 2 distractors from the same category. */
    fun signQuestion(s: Sign, rnd: Random): Question {
        val same = Content.signs.filter { it.cat == s.cat && it.id != s.id }.shuffled(rnd)
        val others = Content.signs.filter { it.cat != s.cat }.shuffled(rnd)
        val distract = (same + others).map { it.name }.filter { it != s.name }.distinct().take(2)
        val opts = (distract + s.name).shuffled(rnd)
        return Question(
            id = "sign_${s.id}", topic = "signs", type = QType.MC,
            text = "What does this sign mean?", options = opts, answerIndex = opts.indexOf(s.name),
            answerNumber = 0.0, unit = "", explain = s.meaning, signId = s.id
        )
    }

    fun vehicleName(v: Vehicle): String = when (v.type) {
        "me" -> "${v.label} (you)"
        "bike" -> "${v.label} (cyclist)"
        "ped" -> "${v.label} (pedestrian)"
        "tram" -> "${v.label} (tram)"
        "police" -> "${v.label} (ambulance)"
        "truck" -> "${v.label} (lorry)"
        else -> "${v.label} (car)"
    }

    /** "Who goes first?" from a junction scene. */
    fun sceneQuestion(sc: Scene): Question {
        val opts = sc.vehicles.map { vehicleName(it) }
        val first = sc.vehicles.indexOfFirst { it.label == sc.order.first() }
        return Question(
            id = "scene_${sc.id}", topic = "priority", type = QType.MC,
            text = "Who may go first?", options = opts, answerIndex = first,
            answerNumber = 0.0, unit = "", explain = sc.explain, signId = null, sceneId = sc.id
        )
    }

    fun exam(seed: Long = System.nanoTime()): List<Question> {
        val rnd = Random(seed)
        val signs = Content.signs.shuffled(rnd).take(10).map { signQuestion(it, rnd) }
        val scenes = Content.scenes.shuffled(rnd).take(8).map { sceneQuestion(it) }
        val rest = EXAM_SIZE - signs.size - scenes.size
        // spread the authored questions over the topics
        val byTopic = Content.questions.groupBy { it.topic }.mapValues { it.value.shuffled(rnd) }
        val picked = ArrayList<Question>()
        var round = 0
        while (picked.size < rest && round < 50) {
            for ((_, list) in byTopic) {
                if (round < list.size && picked.size < rest) picked.add(list[round])
            }
            round++
        }
        return (signs + scenes + picked).shuffled(rnd)
    }

    /** Practice set: unseen and often-wrong questions first. */
    fun practice(store: Store, topic: String?, n: Int = 10): List<Question> {
        val rnd = Random(System.nanoTime())
        val pool: List<Question> = when (topic) {
            null -> Content.questions + Content.scenes.map { sceneQuestion(it) }
            "signs" -> Content.signs.map { signQuestion(it, rnd) }
            "priority" -> Content.questions.filter { it.topic == topic } + Content.scenes.map { sceneQuestion(it) }
            else -> Content.questions.filter { it.topic == topic }
        }
        return pool.shuffled(rnd)
            .sortedByDescending { q ->
                val r = store.right(q.id); val w = store.wrong(q.id)
                (if (r + w == 0) 1.5 else 0.0) + (w - r).toDouble()
            }
            .take(n)
            .shuffled(rnd)
    }

    fun isCorrect(q: Question, choice: Int?, typed: String): Boolean = when (q.type) {
        QType.NUMBER -> {
            val v = typed.trim().replace(",", ".").replace(Regex("[^0-9.]"), "").toDoubleOrNull()
            v != null && kotlin.math.abs(v - q.answerNumber) < 1e-6
        }
        else -> choice == q.answerIndex
    }

    fun answerText(q: Question): String = when (q.type) {
        QType.NUMBER -> {
            val n = q.answerNumber
            val s = if (n == Math.floor(n)) n.toLong().toString() else n.toString().replace(".", ",")
            if (q.unit.isNotEmpty()) "$s ${q.unit}" else s
        }
        else -> q.options.getOrElse(q.answerIndex) { "" }
    }
}
