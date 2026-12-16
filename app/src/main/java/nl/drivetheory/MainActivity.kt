package nl.drivetheory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

sealed class Screen(val title: String) {
    object Home : Screen("NL Driving Theory")
    object Lessons : Screen("Lessons")
    class LessonS(val id: String) : Screen("Lesson")
    object Signs : Screen("Traffic signs")
    object Flashcards : Screen("Sign flashcards")
    object Puzzles : Screen("Junction puzzles")
    class PuzzleS(val index: Int) : Screen("Who goes first?")
    class Quiz(val topic: String?, val exam: Boolean, val key: Long = System.nanoTime()) :
        Screen(if (exam) "Mock exam" else "Practice")
    object Progress : Screen("Progress")
    object About : Screen("About & sources")
}

class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = stack.last()
    fun go(s: Screen) { stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(s: Screen) { stack[stack.lastIndex] = s }
}

private val AppColors = lightColorScheme(
    primary = Color(0xFF1F4E9C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F7),
    onPrimaryContainer = Color(0xFF0E2A57),
    secondary = Color(0xFFF5B800),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFFFFF0C2),
    onSecondaryContainer = Color(0xFF3D2E00),
    error = Color(0xFFC62828),
    background = Color(0xFFF6F7F9),
    surface = Color(0xFFFFFFFF)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Content.load(applicationContext)
        setContent {
            MaterialTheme(colorScheme = AppColors) { App() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val nav = remember { Nav() }
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
    val screen = nav.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screen.title) },
                navigationIcon = {
                    if (nav.stack.size > 1) {
                        IconButton(onClick = { nav.back() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (screen) {
                is Screen.Home -> HomeScreen(nav, store)
                is Screen.Lessons -> LessonsScreen(nav, store)
                is Screen.LessonS -> LessonScreen(screen.id, nav, store)
                is Screen.Signs -> SignsScreen(nav)
                is Screen.Flashcards -> FlashcardScreen(store)
                is Screen.Puzzles -> PuzzleListScreen(nav, store)
                is Screen.PuzzleS -> PuzzleScreen(screen.index, nav, store)
                is Screen.Quiz -> QuizScreen(screen, nav, store)
                is Screen.Progress -> ProgressScreen(store)
                is Screen.About -> AboutScreen()
            }
        }
    }
}
