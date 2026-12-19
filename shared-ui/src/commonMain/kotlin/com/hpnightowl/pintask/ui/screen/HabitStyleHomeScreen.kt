package com.hpnightowl.pintask.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.initial
import com.hpnightowl.pintask.data.model.today
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.ic_add
import com.hpnightowl.pintask.ui.resources.ic_check
import com.hpnightowl.pintask.ui.resources.ic_list
import com.hpnightowl.pintask.ui.resources.ic_settings
import com.hpnightowl.pintask.ui.resources.ic_water_drop
import com.hpnightowl.pintask.ui.theme.HankenGrotesk
import com.hpnightowl.pintask.viewmodel.HomeViewModel
import com.hpnightowl.pintask.viewmodel.WaterToday
import com.hpnightowl.pintask.viewmodel.WaterViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.painterResource

/**
 * Builds [HabitStyleHomeScreen] from the real repositories, the same way [HomeRoute] builds
 * [HomeScreen] — this is an alternate Home layout, not a demo. Wired in behind the
 * "New home look" Settings toggle (`ThemeViewModel.homeLayoutV2`), so switching to it is the
 * user's choice rather than an unannounced change to the shipped Home screen.
 */
@Composable
fun HabitStyleHomeRoute(
    onNavigateToEditor: (String?) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToWater: () -> Unit,
) {
    val services = LocalAppServices.current
    val viewModel: HomeViewModel = viewModel { HomeViewModel(services.taskRepository, services.pinnedLists) }
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val waterViewModel: WaterViewModel = viewModel { WaterViewModel(services.waterRepository) }
    val water by waterViewModel.state.collectAsStateWithLifecycle()

    HabitStyleHomeScreen(
        lists = lists ?: persistentListOf(),
        water = water?.takeIf { it.settings.showOnHome },
        onToggleTask = { list, task -> viewModel.toggleTask(list, task.id) },
        onAddWater = { waterViewModel.addDrink() },
        onOpenWater = onNavigateToWater,
        onNewTask = { onNavigateToEditor(null) },
        onOpenSettings = onNavigateToSettings
    )
}

/**
 * A big-percentage, day-strip "habit tracker" alternative to [HomeScreen], in pintask's own
 * dark theme colors. Every control here does the real thing it looks like it does: the water
 * pill logs a glass, the task circles toggle real tasks, and the bottom bar navigates to the
 * real Water and Settings screens — see [HabitStyleHomeRoute] for how it's wired to live data.
 *
 * Deliberately out of scope for this layout (use the classic [HomeScreen] for these): per-list
 * pin/unpin, swipe-to-delete, and search — it groups all lists into one scrollable list of
 * sections instead.
 */
@Composable
fun HabitStyleHomeScreen(
    lists: ImmutableList<TaskList>,
    water: WaterToday?,
    onToggleTask: (TaskList, Task) -> Unit,
    onAddWater: () -> Unit,
    onOpenWater: () -> Unit,
    onNewTask: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val allTasks = lists.flatMap { list -> list.tasks.map { list to it } }
    val done = allTasks.count { (_, task) -> task.isDone }
    val percent = if (allTasks.isEmpty()) 0 else done * 100 / allTasks.size

    Surface(color = Color(0xFF141317), contentColor = Color(0xFFE5E1E7), modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("pintask", style = MaterialTheme.typography.labelLarge, color = Color(0xFFCBC4D2))
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF2B292D),
                    modifier = Modifier.clip(CircleShape).clickable(
                        role = Role.Button,
                        onClickLabel = "Settings",
                        onClick = onOpenSettings
                    )
                ) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Text("PT", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBC4D2))
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "TODAY",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF948E9C),
                letterSpacing = 1.5.sp
            )
            Text(
                "$percent%",
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Black,
                fontSize = 56.sp,
                letterSpacing = (-1).sp,
                color = Color(0xFFCFBCFF)
            )
            Text(
                "$done of ${allTasks.size} tasks" +
                    (water?.let { " \u00b7 ${it.totalMl} of ${it.settings.goalMl} ml" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBC4D2)
            )

            Spacer(Modifier.height(20.dp))
            WeekStrip()

            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(
                    label = water?.let { "+ ${it.settings.glassMl} ml" } ?: "Water",
                    modifier = Modifier.weight(1f),
                    onClick = onAddWater
                )
                Pill(label = "New task", modifier = Modifier.weight(1f), onClick = onNewTask)
            }

            Spacer(Modifier.height(20.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1C1B1F),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                if (lists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No tasks yet", color = Color(0xFF948E9C))
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 4.dp)
                    ) {
                        lists.forEachIndexed { index, list ->
                            if (index > 0) Spacer(Modifier.height(8.dp))
                            Text(
                                list.name.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6F6A76),
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                            list.tasks.forEach { task ->
                                TaskRowItem(task, onToggle = { onToggleTask(list, task) })
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            BottomBar(onOpenWater = onOpenWater, onAdd = onNewTask, onSettings = onOpenSettings)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WeekStrip() {
    val now = today()
    val monday = now.minus(DatePeriod(days = now.dayOfWeek.isoDayNumber - 1))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(7) { offset ->
            val day = monday.plus(DatePeriod(days = offset))
            val isToday = day == now
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    day.dayOfWeek.initial(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) Color(0xFFCFBCFF) else Color(0xFF948E9C)
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = CircleShape,
                    color = if (isToday) Color(0xFFCFBCFF) else Color.Transparent,
                    contentColor = if (isToday) Color(0xFF381E72) else Color(0xFFCBC4D2)
                ) {
                    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                        Text(day.day.toString(), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF201F23),
        modifier = modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE5E1E7))
        }
    }
}

@Composable
private fun TaskRowItem(task: Task, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (task.isDone) Color(0xFFCFBCFF) else Color.Transparent,
            contentColor = Color(0xFF381E72),
            border = if (task.isDone) null else BorderStroke(1.5.dp, Color(0xFF4A454E)),
            modifier = Modifier.size(28.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (task.isDone) Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            task.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (task.isDone) Color(0xFF6F6A76) else Color(0xFFE5E1E7),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BoxScope.RaisedAddButton(onAdd: () -> Unit) {
    Box(
        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-22).dp),
        contentAlignment = Alignment.Center
    ) {
        // The "little blur" touch: a soft glow behind the button, not a flat color (blurring a
        // flat color is a no-op — there'd be no edge to soften).
        Box(
            Modifier.size(56.dp)
                .blur(20.dp)
                .background(Color(0xFFCFBCFF).copy(alpha = 0.45f), CircleShape)
        )
        Surface(shape = CircleShape, color = Color(0xFFCFBCFF)) {
            IconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(Res.drawable.ic_add), "New task", tint = Color(0xFF381E72))
            }
        }
    }
}

@Composable
private fun BottomBar(onOpenWater: () -> Unit, onAdd: () -> Unit, onSettings: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Surface(shape = RoundedCornerShape(50), color = Color(0xFF1C1B1F), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The current screen: not a navigation target, so it's not clickable, but it's
                // the real indicator of where you are, not a placeholder.
                Icon(painterResource(Res.drawable.ic_list), "Home", Modifier.size(22.dp), tint = Color(0xFFCFBCFF))
                IconButton(onClick = onOpenWater) {
                    Icon(painterResource(Res.drawable.ic_water_drop), "Water", tint = Color(0xFFCBC4D2))
                }
                Spacer(Modifier.width(48.dp))
                IconButton(onClick = onSettings) {
                    Icon(painterResource(Res.drawable.ic_settings), "Settings", tint = Color(0xFFCBC4D2))
                }
            }
        }
        RaisedAddButton(onAdd)
    }
}
