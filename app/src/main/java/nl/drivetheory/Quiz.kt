package nl.drivetheory

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val GREEN = Color(0xFF2E9E3E)
private val RED = Color(0xFFC62828)

class Answer(val choice: Int?, val typed: String, val correct: Boolean)

@Composable
fun QuizScreen(screen: Screen.Quiz, nav: Nav, store: Store) {
    val questions = remember(screen.key) {
        if (screen.exam) QuestionGen.exam() else QuestionGen.practice(store, screen.topic)
    }
    val answers = remember(screen.key) { mutableStateListOf<Answer?>().apply { repeat(questions.size) { add(null) } } }
    var index by remember(screen.key) { mutableIntStateOf(0) }
    var finished by remember(screen.key) { mutableStateOf(false) }
    var secondsLeft by remember(screen.key) { mutableIntStateOf(QuestionGen.EXAM_MINUTES * 60) }
    var confirmQuit by remember { mutableStateOf(false) }

    fun finish() {
        if (finished) return
        finished = true
        if (screen.exam) {
            questions.forEachIndexed { i, q -> answers[i]?.let { store.recordAnswer(q, it.correct) } ?: store.recordAnswer(q, false) }
            store.addExam(answers.count { it?.correct == true })
        }
    }

    if (screen.exam && !finished) {
        LaunchedEffect(screen.key) {
            while (secondsLeft > 0 && !finished) {
                delay(1000)
                secondsLeft--
            }
            if (!finished) finish()
        }
        BackHandler { confirmQuit = true }
    }

    if (finished) {
        ResultView(screen, questions, answers, nav)
        return
    }

    val q = questions[index]
    var choice by remember(screen.key, index) { mutableStateOf<Int?>(null) }
    var typed by remember(screen.key, index) { mutableStateOf("") }
    var checked by remember(screen.key, index) { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Question ${index + 1} of ${questions.size}", Modifier.weight(1f), color = Color(0xFF5F6368))
            if (screen.exam) {
                val m = secondsLeft / 60; val s = secondsLeft % 60
                Text(
                    "⏱ %d:%02d".format(m, s), fontWeight = FontWeight.Bold,
                    color = if (secondsLeft < 120) RED else MaterialTheme.colorScheme.primary
                )
            }
        }
        LinearProgressIndicator(
            progress = { (index + 1) / questions.size.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        QuestionBody(q, choice, typed, checked, onChoice = { if (!checked) choice = it }, onTyped = { if (!checked) typed = it })

        if (checked) {
            val ok = QuestionGen.isCorrect(q, choice, typed)
            Card(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = CardDefaults.cardColors(containerColor = if (ok) Color(0xFFE6F4EA) else Color(0xFFFDECEA))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(if (ok) "Correct!" else "Not quite.", fontWeight = FontWeight.Bold, color = if (ok) GREEN else RED, fontSize = 17.sp)
                    if (!ok) Text("Answer: ${QuestionGen.answerText(q)}", fontWeight = FontWeight.SemiBold)
                    if (q.explain.isNotBlank()) Text(q.explain, modifier = Modifier.padding(top = 4.dp), lineHeight = 20.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        val hasAnswer = if (q.type == QType.NUMBER) typed.isNotBlank() else choice != null
        if (screen.exam) {
            Button(
                onClick = {
                    answers[index] = Answer(choice, typed, QuestionGen.isCorrect(q, choice, typed))
                    if (index < questions.size - 1) index++ else finish()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (index < questions.size - 1) (if (hasAnswer) "Next" else "Skip") else "Finish exam") }
        } else {
            if (!checked) {
                Button(onClick = {
                    checked = true
                    val ok = QuestionGen.isCorrect(q, choice, typed)
                    answers[index] = Answer(choice, typed, ok)
                    store.recordAnswer(q, ok)
                }, enabled = hasAnswer, modifier = Modifier.fillMaxWidth()) { Text("Check") }
            } else {
                Button(
                    onClick = { if (index < questions.size - 1) index++ else finish() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (index < questions.size - 1) "Next" else "See results") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            confirmButton = { TextButton(onClick = { confirmQuit = false; nav.back() }) { Text("Quit") } },
            dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text("Continue exam") } },
            title = { Text("Quit the mock exam?") },
            text = { Text("Your answers so far will not be saved.") }
        )
    }
}

@Composable
fun QuestionBody(
    q: Question, choice: Int?, typed: String, checked: Boolean,
    onChoice: (Int) -> Unit, onTyped: (String) -> Unit
) {
    val scene = Content.scene(q.sceneId)
    val sign = Content.sign(q.signId)
    if (scene != null) {
        val anim = remember(q.id) { Animatable(0f) }
        LaunchedEffect(q.id) { anim.snapTo(0f); anim.animateTo(1f, tween(2200)) }
        SceneView(
            scene, approach = anim.value, play = -1f,
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp).aspectRatio(1f)
        )
        Spacer(Modifier.height(10.dp))
        Text("You are the blue car (A).", fontSize = 13.sp, color = Color(0xFF5F6368))
    } else if (sign != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            SignView(sign, Modifier.size(150.dp))
        }
        Spacer(Modifier.height(10.dp))
    }
    Text(q.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
    Spacer(Modifier.height(12.dp))
    when (q.type) {
        QType.NUMBER -> OutlinedTextField(
            value = typed, onValueChange = onTyped,
            label = { Text(if (q.unit.isNotEmpty()) "Your answer (${q.unit})" else "Your answer") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true, enabled = !checked, modifier = Modifier.fillMaxWidth()
        )
        else -> {
            val order = if (q.type == QType.YESNO) listOf(1, 0) else q.options.indices.toList()
            for (i in order) {
                val selected = choice == i
                val border = when {
                    checked && i == q.answerIndex -> GREEN
                    checked && selected -> RED
                    selected -> MaterialTheme.colorScheme.primary
                    else -> Color(0xFFDADCE0)
                }
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onChoice(i) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (selected || (checked && i == q.answerIndex)) 2.dp else 1.dp, border),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.White
                    )
                ) {
                    Text(q.options[i], Modifier.padding(16.dp), fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
fun ResultView(screen: Screen.Quiz, questions: List<Question>, answers: List<Answer?>, nav: Nav) {
    val score = answers.count { it?.correct == true }
    val passed = score >= QuestionGen.PASS_MARK
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (!screen.exam) MaterialTheme.colorScheme.primaryContainer
                else if (passed) Color(0xFFE6F4EA) else Color(0xFFFDECEA)
            )
        ) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$score / ${questions.size}", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                if (screen.exam) {
                    Text(
                        if (passed) "Passed! (need ${QuestionGen.PASS_MARK})" else "Not passed - you need ${QuestionGen.PASS_MARK} correct",
                        fontWeight = FontWeight.SemiBold, color = if (passed) GREEN else RED
                    )
                } else Text("correct")
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { nav.replace(Screen.Quiz(screen.topic, screen.exam)) }, modifier = Modifier.weight(1f)) {
                Text(if (screen.exam) "New exam" else "Practise again")
            }
            OutlinedButton(onClick = { nav.back() }, modifier = Modifier.weight(1f)) { Text("Done") }
        }
        Spacer(Modifier.height(16.dp))
        val wrong = questions.indices.filter { answers[it]?.correct != true }
        Text(if (wrong.isEmpty()) "No mistakes - well done!" else "Review your mistakes", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        for (i in wrong) {
            val q = questions[i]
            val a = answers[i]
            Column(Modifier.padding(vertical = 10.dp)) {
                Content.sign(q.signId)?.let { SignView(it, Modifier.size(56.dp)) }
                Content.scene(q.sceneId)?.let { Text("Junction: ${it.title}", color = Color(0xFF5F6368), fontSize = 13.sp) }
                Text(q.text, fontWeight = FontWeight.SemiBold)
                val yours = when {
                    a == null -> "no answer"
                    q.type == QType.NUMBER -> a.typed.ifBlank { "no answer" }
                    else -> a.choice?.let { q.options.getOrNull(it) } ?: "no answer"
                }
                Text("Your answer: $yours", color = RED)
                Text("Correct: ${QuestionGen.answerText(q)}", color = GREEN)
                if (q.explain.isNotBlank()) Text(q.explain, fontSize = 14.sp, color = Color(0xFF3C4043))
            }
            HorizontalDivider()
        }
        Spacer(Modifier.height(24.dp))
    }
}
