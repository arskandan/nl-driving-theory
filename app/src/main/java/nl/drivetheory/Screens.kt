package nl.drivetheory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------- Home ----------------

@Composable
fun HomeScreen(nav: Nav, store: Store) {
    val exams = store.exams()
    val last = exams.lastOrNull()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Content.sign("priorityroad")?.let { SignView(it, Modifier.size(56.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Dutch car theory (B)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            if (last == null) "Start with the lessons, then try a mock exam."
                            else "Last mock exam: ${last.second}/${QuestionGen.EXAM_SIZE} " +
                                    if (last.second >= QuestionGen.PASS_MARK) "- pass" else "- not yet",
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
        item {
            MenuCard("Lessons", "${store.lessonsDoneCount()}/${Content.lessons.size} done", "📘") { nav.go(Screen.Lessons) }
        }
        item {
            MenuCard("Traffic signs", "${store.signsMastered()}/${Content.signs.size} mastered · flashcards & overview", "🛑") { nav.go(Screen.Signs) }
        }
        item {
            MenuCard("Junction puzzles", "${store.puzzlesSolvedCount()}/${Content.scenes.size} solved · tap who goes first", "🚦") { nav.go(Screen.Puzzles) }
        }
        item {
            MenuCard("Practice weak spots", "10 questions: new and often-wrong first", "🎯") { nav.go(Screen.Quiz(null, false)) }
        }
        item {
            MenuCard("Mock exam", "${QuestionGen.EXAM_SIZE} questions · ${QuestionGen.EXAM_MINUTES} min · pass with ${QuestionGen.PASS_MARK}", "📝") {
                nav.go(Screen.Quiz(null, true))
            }
        }
        item { MenuCard("Progress", "Exam history and statistics", "📈") { nav.go(Screen.Progress) } }
        item { MenuCard("About & sources", "Where the rules come from", "ℹ️") { nav.go(Screen.About) } }
    }
}

@Composable
fun MenuCard(title: String, sub: String, emoji: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 28.sp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(sub, fontSize = 13.sp, color = Color(0xFF5F6368))
            }
            Text("›", fontSize = 26.sp, color = Color(0xFF9AA0A6))
        }
    }
}

// ---------------- Lessons ----------------

@Composable
fun LessonsScreen(nav: Nav, store: Store) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(Content.lessons) { l ->
            val idx = Content.lessons.indexOf(l) + 1
            Card(
                Modifier.fillMaxWidth().clickable { nav.go(Screen.LessonS(l.id)) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(if (store.lessonDone(l.id)) Color(0xFF2E9E3E) else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (store.lessonDone(l.id)) "✓" else "$idx", color = if (store.lessonDone(l.id)) Color.White else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(l.title, fontWeight = FontWeight.SemiBold)
                        Text(l.summary, fontSize = 13.sp, color = Color(0xFF5F6368))
                    }
                }
            }
        }
    }
}

@Composable
fun LessonScreen(id: String, nav: Nav, store: Store) {
    val lesson = Content.lesson(id) ?: return
    var selectedSign by remember { mutableStateOf<Sign?>(null) }
    val signs = if (lesson.id == "signs") Content.signs else lesson.signs.mapNotNull { Content.sign(it) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(lesson.title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(lesson.summary, color = Color(0xFF5F6368))
        Spacer(Modifier.height(12.dp))
        for (s in lesson.sections) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(s.heading, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(s.text, fontSize = 15.sp, lineHeight = 21.sp)
                    for (p in s.points) {
                        Row(Modifier.padding(top = 6.dp)) {
                            Text("•", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(p, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
        }
        if (signs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Signs in this lesson (tap one)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(signs) { sg ->
                    Column(
                        Modifier.width(84.dp).clickable { selectedSign = sg },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SignView(sg, Modifier.size(64.dp))
                        Text(sg.name, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { store.setLessonDone(lesson.id); nav.replace(Screen.Quiz(lesson.id, false)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Done - practise this topic") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { store.setLessonDone(lesson.id); nav.back() }, modifier = Modifier.fillMaxWidth()) {
            Text("Mark as done")
        }
        Spacer(Modifier.height(24.dp))
    }
    selectedSign?.let { SignDialog(it) { selectedSign = null } }
}

@Composable
fun SignDialog(sign: Sign, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(sign.name) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SignView(sign, Modifier.size(140.dp))
                Spacer(Modifier.height(12.dp))
                Text(sign.meaning, fontSize = 16.sp)
                if (sign.tip.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(sign.tip, fontSize = 14.sp, color = Color(0xFF5F6368))
                }
            }
        }
    )
}

// ---------------- Signs ----------------

@Composable
fun SignsScreen(nav: Nav) {
    var selected by remember { mutableStateOf<Sign?>(null) }
    val groups = Content.signs.groupBy { it.cat }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Button(onClick = { nav.go(Screen.Flashcards) }, modifier = Modifier.fillMaxWidth()) { Text("Start flashcards") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { nav.go(Screen.Quiz("signs", false)) }, modifier = Modifier.fillMaxWidth()) { Text("Sign quiz (10 questions)") }
            }
        }
        for ((cat, list) in groups) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(cat, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 10.dp))
            }
            items(list) { s ->
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).clickable { selected = s }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SignView(s, Modifier.size(72.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(s.name, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 3, lineHeight = 13.sp)
                }
            }
        }
    }
    selected?.let { SignDialog(it) { selected = null } }
}

@Composable
fun FlashcardScreen(store: Store) {
    var current by remember { mutableStateOf(nextSign(store, null)) }
    var revealed by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val mastered = store.signsMastered()
        Text("Mastered: $mastered / ${Content.signs.size}   ·   this session: $count", color = Color(0xFF5F6368))
        LinearProgressIndicator(
            progress = { mastered / Content.signs.size.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        Spacer(Modifier.height(12.dp))
        Card(
            Modifier.fillMaxWidth().clickable { revealed = true },
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SignView(current, Modifier.size(200.dp))
                Spacer(Modifier.height(16.dp))
                if (!revealed) {
                    Text("What does this sign mean?", fontSize = 17.sp)
                    Text("Tap to reveal", color = Color(0xFF9AA0A6), fontSize = 13.sp)
                } else {
                    Text(current.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(current.meaning, fontSize = 15.sp, textAlign = TextAlign.Center)
                    if (current.tip.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(current.tip, fontSize = 13.sp, color = Color(0xFF5F6368), textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!revealed) {
            Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { store.answerSign(current.id, false); count++; current = nextSign(store, current.id); revealed = false },
                    modifier = Modifier.weight(1f)
                ) { Text("Didn't know") }
                Button(
                    onClick = { store.answerSign(current.id, true); count++; current = nextSign(store, current.id); revealed = false },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E9E3E))
                ) { Text("Knew it") }
            }
        }
    }
}

private fun nextSign(store: Store, previous: String?): Sign {
    val pool = Content.signs.filter { it.id != previous }
    val minBox = pool.minOf { store.signBox(it.id) }
    // mostly the weakest box, sometimes a random review
    val candidates = if (Math.random() < 0.8) pool.filter { store.signBox(it.id) == minBox } else pool
    return candidates.random()
}

// ---------------- Progress ----------------

@Composable
fun ProgressScreen(store: Store) {
    var confirm by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val fmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        @Suppress("UNUSED_VARIABLE") val tick = refresh
        StatRow("Lessons done", "${store.lessonsDoneCount()} / ${Content.lessons.size}")
        StatRow("Signs mastered", "${store.signsMastered()} / ${Content.signs.size}")
        StatRow("Junction puzzles solved", "${store.puzzlesSolvedCount()} / ${Content.scenes.size}")
        val answered = Content.questions.count { store.right(it.id) + store.wrong(it.id) > 0 }
        StatRow("Questions answered at least once", "$answered / ${Content.questions.size}")
        Spacer(Modifier.height(16.dp))
        Text("Mock exams", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        val exams = store.exams().reversed()
        if (exams.isEmpty()) Text("No mock exams yet.", color = Color(0xFF5F6368))
        for ((t, s) in exams) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(fmt.format(Date(t)), Modifier.weight(1f))
                Text(
                    "$s/${QuestionGen.EXAM_SIZE}", fontWeight = FontWeight.Bold,
                    color = if (s >= QuestionGen.PASS_MARK) Color(0xFF2E9E3E) else Color(0xFFC62828)
                )
            }
            HorizontalDivider()
        }
        Spacer(Modifier.height(16.dp))
        Text("Weakest topics", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        val topics = Content.questions.groupBy { it.topic }.map { (t, qs) ->
            val r = qs.sumOf { store.right(it.id) }; val w = qs.sumOf { store.wrong(it.id) }
            Triple(t, r, w)
        }.filter { it.second + it.third > 0 }.sortedBy { it.second.toDouble() / (it.second + it.third) }
        if (topics.isEmpty()) Text("Answer some questions first.", color = Color(0xFF5F6368))
        for ((t, r, w) in topics.take(5)) {
            val title = Content.lesson(t)?.title ?: t
            StatRow(title, "${(100 * r / (r + w))}% correct")
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) { Text("Reset all progress") }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            confirmButton = { TextButton(onClick = { store.resetAll(); confirm = false; refresh++ }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
            title = { Text("Reset progress?") },
            text = { Text("This deletes all your progress on this phone. It can't be undone.") }
        )
    }
}

@Composable
fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------- About ----------------

@Composable
fun AboutScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("A study aid, not an official CBR product", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "The lessons and questions in this app are written in our own words. The rules were checked against these official sources:",
            lineHeight = 21.sp
        )
        val src = listOf(
            "RVV 1990 - Reglement verkeersregels en verkeerstekens (official English translation, government.nl, 2024)",
            "Wegenverkeerswet 1994 (art. 5 and art. 7)",
            "Rijksoverheid.nl - alcohol limits, beginnersrijbewijs, phone use, car lights, trailers",
            "Openbaar Ministerie (om.nl) - starter licence and alcohol limits",
            "SWOV - Dutch speed limits",
            "CBR exam format since 7 April 2025: 50 questions, 30 minutes, pass with 44 correct"
        )
        for (s in src) Text("• $s", modifier = Modifier.padding(top = 6.dp), lineHeight = 20.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Traffic signs are drawn by this app and simplified; check the official RVV sign list for exact designs. " +
                    "Rules can change - always check cbr.nl and rijksoverheid.nl before your exam.",
            color = Color(0xFF5F6368), lineHeight = 20.sp
        )
        Spacer(Modifier.height(12.dp))
        Text("The real CBR exam uses short animated traffic videos. The junction puzzles here are simplified top-down drawings.", color = Color(0xFF5F6368))
    }
}
