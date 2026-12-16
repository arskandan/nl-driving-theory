package nl.drivetheory

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun PuzzleListScreen(nav: Nav, store: Store) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Each puzzle shows a junction from above. Tap the road users in the order they may go. You are the blue car A.",
                color = Color(0xFF5F6368), lineHeight = 20.sp
            )
        }
        itemsIndexed(Content.scenes) { i, sc ->
            Card(
                Modifier.fillMaxWidth().clickable { nav.go(Screen.PuzzleS(i)) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    val solved = store.puzzleSolved(sc.id)
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (solved) Color(0xFF2E9E3E) else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (solved) "✓" else "${i + 1}", color = if (solved) Color.White else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(sc.title, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun PuzzleScreen(index: Int, nav: Nav, store: Store) {
    val scene = Content.scenes[index]
    val picked = remember(index) { mutableStateListOf<String>() }
    var checked by remember(index) { mutableStateOf(false) }
    var correct by remember(index) { mutableStateOf(false) }
    val approach = remember(index) { Animatable(0f) }
    val play = remember(index) { Animatable(-1f) }
    var playKey by remember(index) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(index) { approach.snapTo(0f); approach.animateTo(1f, tween(2200)) }
    LaunchedEffect(index, playKey) {
        if (playKey > 0) {
            play.snapTo(0f)
            play.animateTo(scene.order.size.toFloat(), tween(1900 * scene.order.size, easing = LinearEasing))
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Puzzle ${index + 1} of ${Content.scenes.size}: ${scene.title}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        SceneView(
            scene,
            approach = approach.value,
            play = if (playKey > 0) play.value else -1f,
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp).aspectRatio(1f),
            highlight = picked.toSet()
        )
        Spacer(Modifier.height(10.dp))
        Text("Tap the road users in the order they may go:", color = Color(0xFF5F6368))
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (v in scene.vehicles) {
                val pos = picked.indexOf(v.label)
                val chosen = pos >= 0
                OutlinedButton(
                    onClick = { if (!checked && !chosen) picked.add(v.label) },
                    enabled = !checked,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (chosen) "${pos + 1}. ${QuestionGen.vehicleName(v)}" else QuestionGen.vehicleName(v), fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (picked.isEmpty()) "Your order: -" else "Your order: " + picked.joinToString(" → "),
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        if (!checked) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { picked.clear() }, enabled = picked.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Reset") }
                Button(
                    onClick = {
                        checked = true
                        correct = picked.toList() == scene.order
                        if (correct) store.setPuzzleSolved(scene.id)
                        playKey++
                    },
                    enabled = picked.size == scene.vehicles.size,
                    modifier = Modifier.weight(1f)
                ) { Text("Check") }
            }
        } else {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (correct) Color(0xFFE6F4EA) else Color(0xFFFDECEA))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        if (correct) "Correct!" else "Not quite.",
                        fontWeight = FontWeight.Bold, fontSize = 17.sp,
                        color = if (correct) Color(0xFF2E9E3E) else Color(0xFFC62828)
                    )
                    Text("Correct order: " + scene.order.joinToString(" → "), fontWeight = FontWeight.SemiBold)
                    Text(scene.explain, modifier = Modifier.padding(top = 4.dp), lineHeight = 20.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { playKey++ }, modifier = Modifier.weight(1f)) { Text("Replay") }
                OutlinedButton(onClick = {
                    picked.clear(); checked = false; playKey = 0
                    scope.launch { play.snapTo(-1f); approach.snapTo(0f); approach.animateTo(1f, tween(1500)) }
                }, modifier = Modifier.weight(1f)) { Text("Try again") }
            }
            Spacer(Modifier.height(8.dp))
            if (index < Content.scenes.size - 1) {
                Button(onClick = { nav.replace(Screen.PuzzleS(index + 1)) }, modifier = Modifier.fillMaxWidth()) { Text("Next puzzle") }
            } else {
                Button(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Back to list") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
