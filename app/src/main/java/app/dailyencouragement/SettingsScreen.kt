package app.dailyencouragement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    themeSelection: ThemeSelection,
    source: Source,
    passageTextSize: PassageTextSize?,
    setTheme: (EncouragementTheme) -> Unit,
    setPassageTextSize: (PassageTextSize?) -> Unit,
    setSource: (Source) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        HorizontalDivider()
        SettingsChoice("Default source", source, Source.entries, Source::label, setSource)
        HorizontalDivider()
        Column(Modifier.padding(vertical = 6.dp)) {
            Text("Text Size", style = MaterialTheme.typography.bodyLarge)
            PassageSizeControls(passageTextSize, passageTextSize ?: PassageTextSize.of(23), setPassageTextSize)
        }
        HorizontalDivider()
        Text("Theme", Modifier.padding(top = 10.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
        Column(
            Modifier.selectableGroup().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeRow("Light", listOf(EncouragementTheme.Paper, EncouragementTheme.Sage), themeSelection.active, setTheme)
            ThemeRow("Dark", listOf(EncouragementTheme.Ink, EncouragementTheme.Cobalt), themeSelection.active, setTheme)
            ThemeTile(
                label = EncouragementTheme.System.label,
                palettes = listOf(themeSelection.light, themeSelection.dark),
                selected = themeSelection.active == EncouragementTheme.System,
                modifier = Modifier.fillMaxWidth(),
            ) { setTheme(EncouragementTheme.System) }
        }
        HorizontalDivider()
        AboutSection()
    }
}

@Composable
private fun AboutSection() {
    val uriHandler = LocalUriHandler.current
    val version = BuildConfig.VERSION_NAME
    val update by produceState(AppUpdate.Checking, version) {
        value = checkForAppUpdate(version)
    }
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button) { uriHandler.openUri(RepositoryUrl) }
            .heightIn(min = 48.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("About", style = MaterialTheme.typography.bodyLarge)
        Text("Source code", color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium)
    }
    val label = when (update) {
        AppUpdate.Checking -> "Checking…"
        AppUpdate.Available -> "Update available"
        AppUpdate.UpToDate -> "Up to date"
        AppUpdate.Unavailable -> "Couldn’t check"
    }
    val available = update == AppUpdate.Available
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Version $version", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        val action = if (available) Modifier.clickable(role = Role.Button) {
            uriHandler.openUri("$RepositoryUrl/releases/latest")
        }.heightIn(min = 48.dp) else Modifier
        Box(action.semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = if (available) colors.primaryContainer else colors.surfaceVariant,
                contentColor = if (available) colors.onPrimaryContainer else colors.onSurfaceVariant,
            ) {
                Text(label, Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.print_sources),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
        )
        stringArrayResource(R.array.print_source_references).forEach { reference ->
            Text(reference, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun <T> SettingsChoice(
    title: String,
    current: T,
    options: List<T>,
    label: (T) -> String,
    select: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = true }
                .heightIn(min = 56.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                label(current), Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(label(choice)) },
                    onClick = {
                        expanded = false
                        select(choice)
                    },
                    trailingIcon = {
                        if (current == choice) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    },
                )
            }
        }
    }
}

@Composable
fun PassageSizeControls(
    selected: PassageTextSize?,
    effective: PassageTextSize,
    setSize: (PassageTextSize?) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PassageSizeButton("−", "Decrease text size", effective.fontSize > PassageTextSize.MIN, compact) {
            setSize(effective.adjustBy(-1))
        }
        Box(Modifier.widthIn(min = if (compact) 30.dp else 44.dp), contentAlignment = Alignment.Center) {
            val size = effective.fontSize
            Text(
                size.toString(),
                Modifier.clearAndSetSemantics {
                    contentDescription = "Text size $size"
                    liveRegion = LiveRegionMode.Polite
                },
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
            )
        }
        PassageSizeButton("+", "Increase text size", effective.fontSize < PassageTextSize.MAX, compact) {
            setSize(effective.adjustBy(1))
        }
        FilterChip(
            selected = selected == null,
            onClick = { setSize(null) },
            label = {
                if (compact) Text("Auto", style = MaterialTheme.typography.labelSmall)
                else Text("Auto")
            },
            modifier = Modifier.padding(start = if (compact) 4.dp else 8.dp),
        )
    }
}

@Composable
private fun PassageSizeButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    compact: Boolean,
    step: () -> Unit,
) {
    val currentStep by rememberUpdatedState(step)
    val outline = IconButtonDefaults.outlinedIconButtonBorder(enabled)
    OutlinedIconButton(
        onClick = step,
        enabled = enabled,
        border = outline.takeUnless { compact },
        modifier = Modifier.semantics { contentDescription = description }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            waitForUpOrCancellation(PointerEventPass.Initial)
                            true
                        } ?: false
                        if (!released) {
                            val repeat = launch {
                                while (isActive) {
                                    currentStep()
                                    delay(100)
                                }
                            }
                            try {
                                // The hold has already performed the action. Leave taps to the button.
                                waitForUpOrCancellation(PointerEventPass.Initial)?.consume()
                            } finally {
                                repeat.cancel()
                            }
                        }
                    }
                }
            },
    ) {
        if (compact) {
            Box(Modifier.size(30.dp).border(outline, CircleShape), contentAlignment = Alignment.Center) {
                Text(symbol, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Text(symbol, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun ThemeRow(
    label: String,
    options: List<EncouragementTheme>,
    selected: EncouragementTheme,
    select: (EncouragementTheme) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                ThemeTile(option.label, listOf(option), option == selected, Modifier.weight(1f)) { select(option) }
            }
        }
    }
}

@Composable
private fun ThemeTile(
    label: String,
    palettes: List<EncouragementTheme>,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(shape).border(if (selected) 2.dp else 1.dp,
        if (selected) colors.primary else colors.outline, shape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(14.dp))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(.83f).height(36.dp).clip(RoundedCornerShape(7.dp))) {
                palettes.forEach { palette ->
                    PreviewPage(themeColors(palette), Modifier.weight(1f))
                }
            }
            Text(label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PreviewPage(colors: ColorScheme, modifier: Modifier) {
    Column(modifier.fillMaxHeight().background(colors.surfaceContainer).padding(7.dp),
        verticalArrangement = Arrangement.SpaceEvenly) {
        Box(Modifier.fillMaxWidth(.88f).height(4.dp).background(colors.primary, RoundedCornerShape(3.dp)))
        Box(Modifier.fillMaxWidth().height(2.dp).background(colors.outline, RoundedCornerShape(3.dp)))
        Box(Modifier.fillMaxWidth(.64f).height(2.dp).background(colors.outline, RoundedCornerShape(3.dp)))
    }
}
