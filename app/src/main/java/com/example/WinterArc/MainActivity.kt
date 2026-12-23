package com.example.winterarc

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

data class QuestItem(
    val name: String,
    val reps: String,
    val stat: String,
    val xp: Int,
    val done: Boolean = false
)

data class Dungeon(
    val id: String,
    val name: String,
    val level: Int,
    val rewardXp: Int,
    val drainXp: Int,
    val items: List<QuestItem>,
    val timeLeftSeconds: Int
)

enum class ScreenTab { DAILY, QUESTS, DUNGEONS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                WinterArcApp()
            }
        }
    }
}

@Composable
fun WinterArcApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("winter_arc_save", Context.MODE_PRIVATE) }

    var level by remember { mutableIntStateOf(prefs.getInt("level", 7)) }
    var xp by remember { mutableIntStateOf(prefs.getInt("xp", 0)) }
    var streak by remember { mutableIntStateOf(prefs.getInt("streak", 3)) }
    var day by remember { mutableIntStateOf(prefs.getInt("day", 4)) }
    var str by remember { mutableIntStateOf(prefs.getInt("str", 19)) }
    var end by remember { mutableIntStateOf(prefs.getInt("end", 17)) }
    var cor by remember { mutableIntStateOf(prefs.getInt("cor", 22)) }

    var currentTab by remember { mutableStateOf(ScreenTab.DAILY) }
    var statusMsg by remember { mutableStateOf("System live. Watch the gate timer.") }

    var enteredDungeon by remember { mutableStateOf<Dungeon?>(null) }
    var spawnedDungeons by remember { mutableStateOf<List<Dungeon>>(emptyList()) }

    val dailyPool = remember {
        listOf(
            listOf(
                QuestItem("Incline/Knee Push-Ups", "14", "STR", 12),
                QuestItem("Bodyweight Squats", "25", "END", 12),
                QuestItem("Russian Sit-Ups", "14", "COR", 12),
                QuestItem("Mountain Climbers", "40s", "END", 12),
                QuestItem("V-Sits", "10", "COR", 12)
            ),
            listOf(
                QuestItem("Reverse Lunges", "12 each", "STR", 12),
                QuestItem("Dead Bugs", "16", "COR", 12),
                QuestItem("Glute Bridges", "20", "STR", 12),
                QuestItem("High Knees", "45s", "END", 12),
                QuestItem("Hollow Body Hold", "30s", "COR", 12)
            ),
            listOf(
                QuestItem("Wall Sit", "45s", "STR", 12),
                QuestItem("Bicycle Crunches", "24", "COR", 12),
                QuestItem("Pike Push-Ups", "8", "STR", 12),
                QuestItem("Jumping Jacks", "1m 15s", "END", 12),
                QuestItem("Bear Crawl", "30s", "END", 12)
            )
        )
    }

    val customQuestBase = remember {
        listOf(
            QuestItem("Push-Ups", "10", "STR", 30),
            QuestItem("V-Sits", "12", "COR", 30),
            QuestItem("Leg Raises", "10", "COR", 30),
            QuestItem("Russian Sit-Ups", "12", "COR", 30),
            QuestItem("Push-Ups", "5", "STR", 30)
        )
    }

    val dungeonTemplates = remember {
        listOf(
            Triple("Frost Gate (Abs)", 1, Pair(90, 25)) to listOf(
                QuestItem("Crunches", "20", "COR", 30),
                QuestItem("Dead Bugs", "14", "COR", 30),
                QuestItem("Forearm Plank", "35s", "COR", 30)
            ),
            Triple("Iron Cellar", 2, Pair(120, 40)) to listOf(
                QuestItem("Push-Ups (or Knee)", "12", "STR", 30),
                QuestItem("V-Sits", "12", "COR", 30),
                QuestItem("Squats", "25", "END", 30),
                QuestItem("Leg Raises", "12", "COR", 30)
            ),
            Triple("Ash Corridor", 3, Pair(160, 60)) to listOf(
                QuestItem("Russian Sit-Ups", "16", "COR", 32),
                QuestItem("Mountain Climbers", "45s", "END", 32),
                QuestItem("Pike Push-Ups", "10", "STR", 32),
                QuestItem("Bicycle Crunches", "26", "COR", 32),
                QuestItem("Plank", "45s", "COR", 32)
            )
        )
    }

    var dailyQuests by remember { mutableStateOf(dailyPool[(day - 1) % dailyPool.size]) }
    var customQuests by remember { mutableStateOf(customQuestBase) }

    fun save() {
        prefs.edit()
            .putInt("level", level)
            .putInt("xp", xp)
            .putInt("streak", streak)
            .putInt("day", day)
            .putInt("str", str)
            .putInt("end", end)
            .putInt("cor", cor)
            .apply()
    }

    fun gainXp(amount: Int) {
        xp += amount
        while (xp >= 100) {
            xp -= 100
            level += 1
        }
        save()
    }

    fun swallowXp(amount: Int, reason: String) {
        xp = (xp - amount).coerceAtLeast(0)
        save()
        statusMsg = "$reason Swallowed -$amount XP."
    }

    fun trySpawnRandomDungeon() {
        if (spawnedDungeons.size >= 2) return
        val pick = dungeonTemplates.random()
        val (name, lvl, rewardDrain) = pick.first
        val mins = Random.nextInt(10, 30)
        val newGate = Dungeon(
            id = "${System.currentTimeMillis()}_${Random.nextInt(1000)}",
            name = name,
            level = lvl,
            rewardXp = rewardDrain.first,
            drainXp = rewardDrain.second,
            items = pick.second.map { it.copy(done = false) },
            timeLeftSeconds = mins * 60
        )
        spawnedDungeons = spawnedDungeons + newGate
        statusMsg = "ALERT: ${newGate.name} (Lv.${newGate.level}) spawned! ${mins}m left."
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            enteredDungeon?.let { d ->
                val nextTime = d.timeLeftSeconds - 1
                if (nextTime <= 0) {
                    swallowXp(d.drainXp, "${d.name} closed!")
                    enteredDungeon = null
                } else {
                    enteredDungeon = d.copy(timeLeftSeconds = nextTime)
                }
            }
            if (spawnedDungeons.isNotEmpty()) {
                val updated = mutableListOf<Dungeon>()
                for (d in spawnedDungeons) {
                    val nextTime = d.timeLeftSeconds - 1
                    if (nextTime <= 0) {
                        swallowXp(d.drainXp, "${d.name} expired & closed!")
                    } else {
                        updated.add(d.copy(timeLeftSeconds = nextTime))
                    }
                }
                spawnedDungeons = updated
            }
            if (spawnedDungeons.isEmpty() && enteredDungeon == null && Random.nextInt(45) == 0) {
                trySpawnRandomDungeon()
            }
        }
    }

    fun formatTime(totalSec: Int): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    val bg = Color(0xFF0A0D12)
    val card = Color(0xFF131922)
    val accent = Color(0xFF38BDF8)
    val danger = Color(0xFFF87171)
    val border = Color(0xFF243041)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(14.dp)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .background(card, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "WINTER ARC • LVL $level",
                    color = accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    "STREAK: $streak",
                    color = Color(0xFFFACC15),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { xp / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = accent,
                trackColor = Color(0xFF1E293B)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "XP: $xp/100   STR: $str   END: $end   COR: $cor",
                color = Color(0xFFCBD5E1),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            statusMsg,
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(card, RoundedCornerShape(6.dp))
                .padding(10.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (enteredDungeon == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TabButton("Daily", currentTab == ScreenTab.DAILY, Modifier.weight(1f)) {
                    currentTab = ScreenTab.DAILY
                }
                TabButton("Quests", currentTab == ScreenTab.QUESTS, Modifier.weight(1f)) {
                    currentTab = ScreenTab.QUESTS
                }
                val dLabel = if (spawnedDungeons.isNotEmpty()) "Dungeons (${spawnedDungeons.size})" else "Dungeons"
                TabButton(dLabel, currentTab == ScreenTab.DUNGEONS, Modifier.weight(1f)) {
                    currentTab = ScreenTab.DUNGEONS
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Box(modifier = Modifier.weight(1f)) {
            if (enteredDungeon != null) {
                val d = enteredDungeon!!
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "GATE: ${d.name} (LV.${d.level})",
                            color = danger,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            "TIME: ${formatTime(d.timeLeftSeconds)}",
                            color = Color(0xFFFACC15),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        itemsIndexed(d.items) { idx, q ->
                            QuestRow(idx, q, border, card) {
                                if (!q.done) {
                                    val updatedItems = d.items.toMutableList()
                                    updatedItems[idx] = q.copy(done = true)
                                    when (q.stat) {
                                        "STR" -> str++
                                        "END" -> end++
                                        "COR" -> cor++
                                    }
                                    gainXp(q.xp)
                                    if (updatedItems.all { it.done }) {
                                        statusMsg = "${d.name} SEALED! Zero XP lost."
                                        enteredDungeon = null
                                    } else {
                                        enteredDungeon = d.copy(items = updatedItems)
                                        statusMsg = "Room ${idx + 1} cleared. +${q.xp} XP, ${q.stat} +1."
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            swallowXp(d.drainXp, "Abandoned ${d.name}.")
                            enteredDungeon = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Exit Gate (-${d.drainXp} XP)")
                    }
                }
            } else {
                when (currentTab) {
                    ScreenTab.DAILY -> {
                        Column(Modifier.fillMaxSize()) {
                            Text(
                                "DAILY QUEST • DAY $day",
                                color = accent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                itemsIndexed(dailyQuests) { idx, q ->
                                    QuestRow(idx, q, border, card) {
                                        if (!q.done) {
                                            val updated = dailyQuests.toMutableList()
                                            updated[idx] = q.copy(done = true)
                                            dailyQuests = updated
                                            when (q.stat) {
                                                "STR" -> str++
                                                "END" -> end++
                                                "COR" -> cor++
                                            }
                                            gainXp(q.xp)
                                            statusMsg = "Daily Q${idx + 1} cleared. +${q.xp} XP, ${q.stat} +1."
                                            if (updated.all { it.done }) {
                                                streak++
                                                save()
                                                statusMsg = "Day $day cleared! Streak is now $streak."
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    day++
                                    save()
                                    dailyQuests = dailyPool[(day - 1) % dailyPool.size]
                                    statusMsg = "Day $day live. Knock out Q1."
                                    if (Random.nextFloat() < 0.4f) {
                                        trySpawnRandomDungeon()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Text("Next Day", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ScreenTab.QUESTS -> {
                        Column(Modifier.fillMaxSize()) {
                            Text(
                                "CUSTOM QUEST (AMBUSH • +150 XP)",
                                color = accent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                itemsIndexed(customQuests) { idx, q ->
                                    QuestRow(idx, q, border, card) {
                                        if (!q.done) {
                                            val updated = customQuests.toMutableList()
                                            updated[idx] = q.copy(done = true)
                                            customQuests = updated
                                            when (q.stat) {
                                                "STR" -> str++
                                                "END" -> end++
                                                "COR" -> cor++
                                            }
                                            gainXp(q.xp)
                                            statusMsg = if (updated.all { it.done }) {
                                                "Custom ambush cleared! +150 XP banked."
                                            } else {
                                                "Custom Q${idx + 1} cleared. +${q.xp} XP."
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    customQuests = customQuestBase.map { it.copy(done = false) }
                                    statusMsg = "Custom quest reset. Don't whine."
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                            ) {
                                Text("Reset Custom Quest", color = Color.White)
                            }
                        }
                    }

                    ScreenTab.DUNGEONS -> {
                        Column(Modifier.fillMaxSize()) {
                            Text(
                                "ACTIVE DUNGEONS",
                                color = danger,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            if (spawnedDungeons.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .border(1.dp, border, RoundedCornerShape(8.dp))
                                        .background(card, RoundedCornerShape(8.dp))
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No active gates right now.\nDungeons spawn randomly (<30m timer).",
                                        color = Color(0xFF94A3B8),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    items(spawnedDungeons, key = { it.id }) { d ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, danger.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                                .background(card, RoundedCornerShape(8.dp))
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    "${d.name} (LV.${d.level})",
                                                    color = Color.White,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                                Text(
                                                    "Closes in ${formatTime(d.timeLeftSeconds)} • Drain: -${d.drainXp} XP",
                                                    color = danger,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    spawnedDungeons = spawnedDungeons.filterNot { it.id == d.id }
                                                    enteredDungeon = d
                                                    statusMsg = "Entered ${d.name}. Beat the clock."
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = danger),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("Select", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { trySpawnRandomDungeon() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Scan for Gate (Test Spawn)", color = accent, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TabButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B)
        ),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun QuestRow(idx: Int, q: QuestItem, border: Color, card: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (q.done) Color(0xFF22C55E) else border, RoundedCornerShape(8.dp))
            .background(card, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            "${if (q.done) "[x]" else "[ ]"} Q${idx + 1}: ${q.name}",
            color = if (q.done) Color(0xFF86EFAC) else Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp
        )
        Text(
            "${q.reps} (+${q.xp})",
            color = Color(0xFF94A3B8),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
    }
}
