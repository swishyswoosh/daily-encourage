package app.dailyencouragement

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var widgetRequest by mutableStateOf<WidgetRequest?>(null)
    private var today by mutableStateOf(LocalDate.now())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) receiveIntent(intent)
        val preferences = EncouragementPreferences(this)
        val excerpts = ExcerptStore.open(this).excerpts()
        setContent {
            var themeSelection by remember { mutableStateOf(preferences.themeSelection) }
            var source by remember { mutableStateOf(preferences.source) }
            var passageTextSize by remember { mutableStateOf(preferences.passageTextSize) }
            val theme = themeSelection.palette(isSystemInDarkTheme())
            val dark = theme.isDark
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
                window.decorView.setBackgroundColor(themeColors(theme).surface.toArgb())
            }
            DailyEncouragementTheme(theme) {
                DailyEncouragementApp(
                    excerpts, today, theme, themeSelection, source, passageTextSize, widgetRequest,
                    consumeWidgetRequest = { widgetRequest = null },
                    setTheme = {
                        val updated = themeSelection.withTheme(it)
                        preferences.themeSelection = updated
                        themeSelection = updated
                        lifecycleScope.launch { ExcerptWidget().refreshAll(this@MainActivity) }
                    },
                    setPassageTextSize = {
                        preferences.passageTextSize = it
                        passageTextSize = it
                    },
                    setSource = {
                        preferences.source = it
                        source = it
                        lifecycleScope.launch { ExcerptWidget().refreshAll(this@MainActivity) }
                    },
                )
            }
        }
        lifecycleScope.launch {
            while (isActive) {
                today = LocalDate.now()
                delay(5_000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        today = LocalDate.now()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveIntent(intent)
    }

    private fun receiveIntent(intent: Intent) {
        if (intent.action == ExcerptWidget.OpenAction) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val source = Source.fromId(intent.getStringExtra(ExcerptWidget.SourceExtra)) ?: return
            val date = try {
                LocalDate.parse(intent.getStringExtra(ExcerptWidget.DateExtra) ?: return)
            } catch (_: DateTimeParseException) {
                return
            }
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID && date.year in 1..9999) {
                widgetRequest = WidgetRequest(source, date)
            }
        }
    }
}

private data class WidgetRequest(val source: Source, val date: LocalDate)

private enum class Section(val label: String) {
    Today("Today"), Calendar("Calendar"), Search("Search"), Settings("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyEncouragementApp(
    excerpts: Excerpts,
    today: LocalDate,
    theme: EncouragementTheme,
    themeSelection: ThemeSelection,
    defaultSource: Source,
    passageTextSize: PassageTextSize?,
    widgetRequest: WidgetRequest?,
    consumeWidgetRequest: () -> Unit,
    setTheme: (EncouragementTheme) -> Unit,
    setPassageTextSize: (PassageTextSize?) -> Unit,
    setSource: (Source) -> Unit,
) {
    var section by rememberSaveable { mutableStateOf(Section.Today) }
    var priorSection by rememberSaveable { mutableStateOf(Section.Today) }
    var excerptReturn by rememberSaveable { mutableStateOf<Section?>(null) }
    var sourceOverride by rememberSaveable { mutableStateOf<Source?>(null) }
    var dateOverride by rememberSaveable { mutableStateOf<Long?>(null) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var searchScope by rememberSaveable { mutableStateOf<Source?>(defaultSource) }
    var calendarMonth by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSources by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val dark = theme.isDark
    val source = sourceOverride ?: defaultSource
    val date = dateOverride?.let(LocalDate::ofEpochDay) ?: today
    val setDate: (LocalDate) -> Unit = { dateOverride = if (it == today) null else it.toEpochDay() }

    LaunchedEffect(widgetRequest) {
        widgetRequest?.let {
            sourceOverride = it.source
            setDate(it.date)
            excerptReturn = null
            section = Section.Today
            showSources = false
            consumeWidgetRequest()
        }
    }
    BackHandler(section != Section.Today || excerptReturn != null) {
        if (section == Section.Settings) {
            section = priorSection
        } else {
            section = excerptReturn ?: Section.Today
            excerptReturn = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (section == Section.Today) stringResource(R.string.app_name) else section.label,
                        fontSize = 24.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (section == Section.Settings || section == Section.Today && excerptReturn != null) {
                        IconButton(onClick = {
                            if (section == Section.Settings) section = priorSection
                            else {
                                section = excerptReturn ?: Section.Today
                                excerptReturn = null
                            }
                        }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    }
                },
                actions = {
                    if (section != Section.Settings) {
                        IconButton(onClick = { setTheme(if (dark) themeSelection.light else themeSelection.dark) }) {
                            Icon(
                                painter = painterResource(if (dark) R.drawable.ic_light_mode else R.drawable.ic_dark_mode),
                                contentDescription = if (dark) "Use light mode" else "Use dark mode",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, "More options") }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(text = { Text("Settings") }, onClick = {
                                showMenu = false
                                priorSection = section
                                section = Section.Settings
                            })
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (section != Section.Settings) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    listOf(Section.Today to Icons.Filled.Home, Section.Calendar to Icons.Filled.DateRange,
                        Section.Search to Icons.Filled.Search).forEach { (item, icon) ->
                        NavigationBarItem(
                            selected = section == item,
                            onClick = {
                                if (item == Section.Today) dateOverride = null
                                if (item == Section.Calendar && section != Section.Calendar) {
                                    calendarMonth = date.withDayOfMonth(1).toEpochDay()
                                }
                                excerptReturn = null
                                section = item
                            },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (section) {
                Section.Today -> ReaderScreen(
                    excerpts, source, date, theme, passageTextSize, setPassageTextSize,
                    { showSources = true }, setDate,
                )
                Section.Calendar -> CalendarScreen(
                    date, today, source, calendarMonth?.let(LocalDate::ofEpochDay) ?: date.withDayOfMonth(1),
                    chooseSource = { showSources = true },
                    changeMonth = { calendarMonth = it.toEpochDay() },
                    openDate = {
                        setDate(it)
                        excerptReturn = Section.Calendar
                        section = Section.Today
                    },
                )
                Section.Search -> SearchScreen(excerpts, searchText, searchScope, { searchText = it }, { searchScope = it }) {
                    sourceOverride = Source.fromId(it.source)
                    setDate(dateForExcerpt(it.month, it.day, today.year))
                    excerptReturn = Section.Search
                    section = Section.Today
                }
                Section.Settings -> SettingsScreen(themeSelection, defaultSource, passageTextSize, setTheme, setPassageTextSize) {
                    if (searchScope == defaultSource) searchScope = it
                    setSource(it)
                    sourceOverride = null
                }
            }
        }
    }
    if (showSources) SourceSheet(source, allowAll = false, dismiss = { showSources = false }) {
        sourceOverride = it
        showSources = false
    }
}
