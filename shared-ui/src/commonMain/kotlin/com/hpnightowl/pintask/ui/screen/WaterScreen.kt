package com.hpnightowl.pintask.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.data.model.WaterEntry
import com.hpnightowl.pintask.data.model.WaterSettings
import com.hpnightowl.pintask.data.model.formatShortTime
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_back
import com.hpnightowl.pintask.ui.resources.ic_add
import com.hpnightowl.pintask.ui.resources.ic_arrow_back
import com.hpnightowl.pintask.ui.resources.ic_close
import com.hpnightowl.pintask.ui.resources.ic_remove
import com.hpnightowl.pintask.ui.resources.ic_water_drop
import com.hpnightowl.pintask.ui.resources.water_add
import com.hpnightowl.pintask.ui.resources.water_amount
import com.hpnightowl.pintask.ui.resources.water_card_label
import com.hpnightowl.pintask.ui.resources.water_decrease
import com.hpnightowl.pintask.ui.resources.water_empty
import com.hpnightowl.pintask.ui.resources.water_entry
import com.hpnightowl.pintask.ui.resources.water_glass
import com.hpnightowl.pintask.ui.resources.water_goal
import com.hpnightowl.pintask.ui.resources.water_goal_done
import com.hpnightowl.pintask.ui.resources.water_increase
import com.hpnightowl.pintask.ui.resources.water_of_goal
import com.hpnightowl.pintask.ui.resources.water_percent
import com.hpnightowl.pintask.ui.resources.water_progress
import com.hpnightowl.pintask.ui.resources.water_remove
import com.hpnightowl.pintask.ui.resources.water_settings
import com.hpnightowl.pintask.ui.resources.water_show_home
import com.hpnightowl.pintask.ui.resources.water_show_home_desc
import com.hpnightowl.pintask.ui.resources.water_title
import com.hpnightowl.pintask.ui.resources.water_today
import com.hpnightowl.pintask.ui.theme.HankenGrotesk
import com.hpnightowl.pintask.viewmodel.WaterToday
import com.hpnightowl.pintask.viewmodel.WaterViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Lets a platform add its own water settings (Android: reminders, notifications). */
typealias WaterPlatformSections =
    @Composable ColumnScope.(settings: WaterSettings, update: ((WaterSettings) -> WaterSettings) -> Unit) -> Unit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterScreen(onNavigateBack: () -> Unit, platformSections: WaterPlatformSections = { _, _ -> }) {
    val services = LocalAppServices.current
    val viewModel: WaterViewModel = viewModel { WaterViewModel(services.waterRepository) }
    val water by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.water_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painterResource(Res.drawable.ic_arrow_back),
                            stringResource(Res.string.action_back),
                            Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val today = water ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            WaterProgressCard(today, onAdd = viewModel::addDrink)

            SectionLabel(stringResource(Res.string.water_today))
            SettingsCard { TodayLog(today.entries, onRemove = viewModel::removeEntry) }

            SectionLabel(stringResource(Res.string.water_settings))
            SettingsCard {
                val settings = today.settings
                StepperRow(
                    title = stringResource(Res.string.water_goal),
                    value = stringResource(Res.string.water_amount, settings.goalMl),
                    canDecrease = settings.goalMl > WaterSettings.MIN_GOAL_ML,
                    canIncrease = settings.goalMl < WaterSettings.MAX_GOAL_ML,
                    onDecrease = {
                        viewModel.updateSettings { it.copy(goalMl = it.goalMl - WaterSettings.GOAL_STEP_ML) }
                    },
                    onIncrease = {
                        viewModel.updateSettings { it.copy(goalMl = it.goalMl + WaterSettings.GOAL_STEP_ML) }
                    }
                )
                Spacer(Modifier.height(12.dp))
                RowDivider()
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(Res.string.water_glass),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WaterSettings.GLASS_SIZES_ML.forEach { size ->
                        FilterChip(
                            selected = settings.glassMl == size,
                            onClick = { viewModel.updateSettings { it.copy(glassMl = size) } },
                            label = { Text(stringResource(Res.string.water_amount, size)) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                RowDivider()
                Spacer(Modifier.height(12.dp))
                ToggleRow(
                    stringResource(Res.string.water_show_home),
                    stringResource(Res.string.water_show_home_desc),
                    settings.showOnHome
                ) { on -> viewModel.updateSettings { it.copy(showOnHome = on) } }
            }

            platformSections(today.settings, viewModel::updateSettings)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WaterProgressCard(today: WaterToday, onAdd: (Int?) -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    stringResource(Res.string.water_amount, today.totalMl),
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Black,
                    fontSize = 44.sp,
                    letterSpacing = (-1).sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.water_of_goal, today.settings.goalMl),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            val percent = stringResource(Res.string.water_percent, today.percent)
            LinearProgressIndicator(
                progress = { today.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .semantics { contentDescription = percent },
                trackColor = MaterialTheme.colorScheme.surface
            )
            if (today.totalMl >= today.settings.goalMl) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.water_goal_done),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onAdd(null) }, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(Res.drawable.ic_water_drop), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.water_add, today.settings.glassMl))
            }
            Spacer(Modifier.height(8.dp))
            // Other sizes for a one-off drink (a bottle, a small cup) without changing the glass.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WaterSettings.GLASS_SIZES_ML.filter { it != today.settings.glassMl }.forEach { size ->
                    AssistChip(
                        onClick = { onAdd(size) },
                        label = { Text(stringResource(Res.string.water_add, size)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayLog(entries: ImmutableList<WaterEntry>, onRemove: (String) -> Unit) {
    if (entries.isEmpty()) {
        Text(
            stringResource(Res.string.water_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val zone = TimeZoneContext.System.currentTimeZone()
    entries.forEachIndexed { index, entry ->
        if (index > 0) RowDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(Res.drawable.ic_water_drop),
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            val time = Instant.fromEpochMilliseconds(entry.atMillis).toLocalDateTime(zone).time
            Text(
                stringResource(Res.string.water_entry, formatShortTime(time), entry.ml),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onRemove(entry.id) }) {
                Icon(
                    painterResource(Res.drawable.ic_close),
                    stringResource(Res.string.water_remove),
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** A setting with a value and −/+ buttons. */
@Composable
fun StepperRow(
    title: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDecrease, enabled = canDecrease) {
            Icon(
                painterResource(Res.drawable.ic_remove),
                stringResource(Res.string.water_decrease),
                Modifier.size(20.dp)
            )
        }
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(onClick = onIncrease, enabled = canIncrease) {
            Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.water_increase), Modifier.size(20.dp))
        }
    }
}

/** Today's water on Home: progress plus a one-tap glass. Tapping the card opens the Water screen. */
@Composable
internal fun WaterCard(today: WaterToday, onAdd: () -> Unit, onOpen: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.water_card_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(Res.string.water_progress, today.totalMl, today.settings.goalMl),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                val percent = stringResource(Res.string.water_percent, today.percent)
                LinearProgressIndicator(
                    progress = { today.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .semantics { contentDescription = percent }
                )
            }
            Spacer(Modifier.width(16.dp))
            FilledTonalButton(onClick = onAdd) {
                Icon(painterResource(Res.drawable.ic_water_drop), null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.water_add, today.settings.glassMl))
            }
        }
    }
}
