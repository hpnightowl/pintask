package com.hpnightowl.pintask.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.component.Pill
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_back
import com.hpnightowl.pintask.ui.resources.ic_arrow_back
import com.hpnightowl.pintask.ui.resources.ic_favorite
import com.hpnightowl.pintask.ui.resources.ic_open_in_new
import com.hpnightowl.pintask.ui.resources.ic_water_drop
import com.hpnightowl.pintask.ui.resources.settings_appearance
import com.hpnightowl.pintask.ui.resources.settings_home_layout_v2
import com.hpnightowl.pintask.ui.resources.settings_home_layout_v2_desc
import com.hpnightowl.pintask.ui.resources.settings_material_you
import com.hpnightowl.pintask.ui.resources.settings_material_you_desc
import com.hpnightowl.pintask.ui.resources.settings_sponsor
import com.hpnightowl.pintask.ui.resources.settings_sponsor_desc
import com.hpnightowl.pintask.ui.resources.settings_support
import com.hpnightowl.pintask.ui.resources.settings_theme
import com.hpnightowl.pintask.ui.resources.settings_theme_dark
import com.hpnightowl.pintask.ui.resources.settings_theme_light
import com.hpnightowl.pintask.ui.resources.settings_theme_system
import com.hpnightowl.pintask.ui.resources.settings_title
import com.hpnightowl.pintask.ui.resources.settings_version
import com.hpnightowl.pintask.ui.resources.water_settings_row
import com.hpnightowl.pintask.ui.resources.water_settings_row_desc
import com.hpnightowl.pintask.ui.resources.water_title
import com.hpnightowl.pintask.ui.theme.supportsDynamicColor
import com.hpnightowl.pintask.viewmodel.ThemeViewModel
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val GITHUB_URL = "https://github.com/hpnightowl"

/**
 * Settings shared by every platform. [platformSections] is where a platform adds what only it
 * can do — on Android, encrypted backup and the watch — between Appearance and Support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    versionName: String,
    onNavigateBack: () -> Unit,
    onOpenWater: () -> Unit,
    platformSections: @Composable ColumnScope.() -> Unit = {}
) {
    val services = LocalAppServices.current
    // Held as a local rather than a parameter: a ViewModel is inherently unstable, and as a
    // parameter it would propagate into every caller's signature.
    val themeViewModel: ThemeViewModel = viewModel { ThemeViewModel(services.taskRepository) }
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by themeViewModel.dynamicColor.collectAsStateWithLifecycle()
    val homeLayoutV2 by themeViewModel.homeLayoutV2.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painterResource(Res.drawable.ic_arrow_back),
                            stringResource(Res.string.action_back),
                            Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionLabel(stringResource(Res.string.settings_appearance))
            SettingsCard {
                Text(
                    stringResource(Res.string.settings_theme),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        "system" to Res.string.settings_theme_system,
                        "light" to Res.string.settings_theme_light,
                        "dark" to Res.string.settings_theme_dark
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = themeMode == value,
                            onClick = { themeViewModel.setThemeMode(value) },
                            label = { Text(stringResource(label)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (supportsDynamicColor) {
                    Spacer(Modifier.height(16.dp))
                    ToggleRow(
                        stringResource(Res.string.settings_material_you),
                        stringResource(Res.string.settings_material_you_desc),
                        dynamicColor
                    ) { themeViewModel.setDynamicColor(it) }
                }
                Spacer(Modifier.height(16.dp))
                ToggleRow(
                    stringResource(Res.string.settings_home_layout_v2),
                    stringResource(Res.string.settings_home_layout_v2_desc),
                    homeLayoutV2
                ) { themeViewModel.setHomeLayoutV2(it) }
            }

            SectionLabel(stringResource(Res.string.water_title))
            SettingsCard {
                ActionRow(
                    label = stringResource(Res.string.water_settings_row),
                    icon = Res.drawable.ic_water_drop,
                    subtitle = stringResource(Res.string.water_settings_row_desc),
                    onClick = onOpenWater
                )
            }

            platformSections()

            SectionLabel(stringResource(Res.string.settings_support))
            SettingsCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(GITHUB_URL) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_favorite),
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.settings_sponsor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(Res.string.settings_sponsor_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        painterResource(Res.drawable.ic_open_in_new),
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                stringResource(Res.string.settings_version, versionName),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ActionRow(label: String, icon: DrawableResource, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(icon),
            null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FilledActionRow(label: String, icon: DrawableResource, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(painterResource(icon), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
fun SectionLabel(title: String, badge: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Pill(badge)
        }
    }
}
