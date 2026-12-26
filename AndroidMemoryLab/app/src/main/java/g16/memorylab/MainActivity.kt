package g16.memorylab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import g16.memorylab.labs.Lab1LeakChurnScreen
import g16.memorylab.labs.Lab2BitmapFgsScreen
import g16.memorylab.labs.Lab3Native16KbScreen
import g16.memorylab.labs.Lab4LifecycleExitScreen
import g16.memorylab.metrics.MemoryMetricsReader
import g16.memorylab.ui.MemoryHudBar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    MemoryLabRoot()
                }
            }
        }
    }
}

@Composable
private fun MemoryLabRoot() {
    val tabs = listOf("Lab 1\nLeak & GC", "Lab 2\nBitmap", "Lab 3\nNDK 16KB", "Lab 4\nKill & Exit")
    var selectedTab by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(MemoryMetricsReader.capture()) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = MemoryMetricsReader.capture()
            delay(500L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MemoryHudBar(snapshot = snapshot)
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                val isSelected = selectedTab == idx
                Tab(
                    selected = isSelected,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                    }
                )
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> Lab1LeakChurnScreen()
                1 -> Lab2BitmapFgsScreen()
                2 -> Lab3Native16KbScreen()
                else -> Lab4LifecycleExitScreen()
            }
        }
    }
}
