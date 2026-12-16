package nl.drivetheory

import android.content.Context
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import org.json.JSONArray
import org.json.JSONObject

// ---------- Signs ----------
sealed class Layer {
    class Circle(val cx: Float, val cy: Float, val r: Float, val fill: Int?, val stroke: Int?, val sw: Float) : Layer()
    class PathLayer(val d: String, val fill: Int?, val stroke: Int?, val sw: Float, val roundCap: Boolean) : Layer() {
        val path: Path by lazy { PathParser().parsePathString(d).toPath() }
    }
    class Text(val x: Float, val y: Float, val size: Float, val text: String, val fill: Int, val bold: Boolean) : Layer()
}

class Sign(
    val id: String, val cat: String, val name: String,
    val meaning: String, val tip: String, val layers: List<Layer>
)

// ---------- Lessons ----------
class Section(val heading: String, val text: String, val points: List<String>)
class Lesson(val id: String, val title: String, val summary: String, val sections: List<Section>, val signs: List<String>)

// ---------- Questions ----------
enum class QType { MC, YESNO, NUMBER }

class Question(
    val id: String,
    val topic: String,
    val type: QType,
    val text: String,
    val options: List<String>,
    val answerIndex: Int,
    val answerNumber: Double,
    val unit: String,
    val explain: String,
    val signId: String?,
    val sceneId: String? = null
)

// ---------- Scenes ----------
class Arm(val mark: String, val zebra: Boolean)
class Vehicle(val label: String, val type: String, val from: String, val to: String, val ring: Boolean)
class Scene(
    val id: String, val title: String, val kind: String,
    val arms: Map<String, Arm>, val tram: String?,
    val vehicles: List<Vehicle>, val order: List<String>, val explain: String
)

object Content {
    lateinit var signs: List<Sign>
    lateinit var lessons: List<Lesson>
    lateinit var questions: List<Question>
    lateinit var scenes: List<Scene>
    private var loaded = false

    fun sign(id: String?): Sign? = if (id == null) null else signs.firstOrNull { it.id == id }
    fun lesson(id: String): Lesson? = lessons.firstOrNull { it.id == id }
    fun scene(id: String?): Scene? = if (id == null) null else scenes.firstOrNull { it.id == id }

    fun load(ctx: Context) {
        if (loaded) return
        signs = parseSigns(JSONArray(read(ctx, "signs.json")))
        lessons = parseLessons(JSONArray(read(ctx, "lessons.json")))
        questions = parseQuestions(JSONArray(read(ctx, "questions.json")))
        scenes = parseScenes(JSONArray(read(ctx, "scenes.json")))
        loaded = true
    }

    private fun read(ctx: Context, name: String): String =
        ctx.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun color(o: JSONObject, key: String): Int? {
        if (!o.has(key) || o.isNull(key)) return null
        return android.graphics.Color.parseColor(o.getString(key))
    }

    private fun strings(a: JSONArray?): List<String> {
        if (a == null) return emptyList()
        return List(a.length()) { a.getString(it) }
    }

    private fun parseSigns(a: JSONArray): List<Sign> = List(a.length()) { i ->
        val o = a.getJSONObject(i)
        val la = o.getJSONArray("layers")
        val layers = List(la.length()) { j ->
            val l = la.getJSONObject(j)
            when (l.getString("t")) {
                "circle" -> Layer.Circle(
                    l.getDouble("cx").toFloat(), l.getDouble("cy").toFloat(), l.getDouble("r").toFloat(),
                    color(l, "fill"), color(l, "stroke"), l.optDouble("sw", 0.0).toFloat()
                )
                "path" -> Layer.PathLayer(
                    l.getString("d"), color(l, "fill"), color(l, "stroke"),
                    l.optDouble("sw", 0.0).toFloat(), l.optString("cap", "round") == "round"
                )
                else -> Layer.Text(
                    l.getDouble("x").toFloat(), l.getDouble("y").toFloat(), l.getDouble("s").toFloat(),
                    l.getString("text"), color(l, "fill") ?: android.graphics.Color.BLACK, l.optBoolean("bold", true)
                )
            }
        }
        Sign(o.getString("id"), o.getString("cat"), o.getString("name"), o.getString("meaning"), o.optString("tip", ""), layers)
    }

    private fun parseLessons(a: JSONArray): List<Lesson> = List(a.length()) { i ->
        val o = a.getJSONObject(i)
        val sa = o.getJSONArray("sections")
        val sections = List(sa.length()) { j ->
            val s = sa.getJSONObject(j)
            Section(s.getString("h"), s.getString("text"), strings(s.optJSONArray("points")))
        }
        Lesson(o.getString("id"), o.getString("title"), o.getString("summary"), sections, strings(o.optJSONArray("signs")))
    }

    private fun parseQuestions(a: JSONArray): List<Question> = List(a.length()) { i ->
        val o = a.getJSONObject(i)
        val type = when (o.getString("type")) {
            "mc" -> QType.MC
            "yesno" -> QType.YESNO
            else -> QType.NUMBER
        }
        val options = when (type) {
            QType.MC -> strings(o.optJSONArray("options"))
            QType.YESNO -> listOf("No", "Yes")
            QType.NUMBER -> emptyList()
        }
        Question(
            id = o.getString("id"),
            topic = o.getString("topic"),
            type = type,
            text = o.getString("q"),
            options = options,
            answerIndex = if (type == QType.NUMBER) -1 else o.getInt("answer"),
            answerNumber = if (type == QType.NUMBER) o.getDouble("answer") else 0.0,
            unit = o.optString("unit", ""),
            explain = o.optString("explain", ""),
            signId = if (o.isNull("sign")) null else o.optString("sign", "").ifEmpty { null }
        )
    }

    private fun parseScenes(a: JSONArray): List<Scene> = List(a.length()) { i ->
        val o = a.getJSONObject(i)
        val armsObj = o.getJSONObject("arms")
        val arms = HashMap<String, Arm>()
        for (k in armsObj.keys()) {
            val ao = armsObj.getJSONObject(k)
            arms[k] = Arm(ao.optString("mark", "none"), ao.optBoolean("zebra", false))
        }
        val va = o.getJSONArray("vehicles")
        val vehicles = List(va.length()) { j ->
            val v = va.getJSONObject(j)
            Vehicle(v.getString("label"), v.getString("type"), v.getString("from"), v.getString("to"), v.optBoolean("ring", false))
        }
        Scene(
            o.getString("id"), o.getString("title"), o.getString("kind"), arms,
            if (o.isNull("tram")) null else o.optString("tram", "").ifEmpty { null },
            vehicles, strings(o.getJSONArray("order")), o.getString("explain")
        )
    }
}
