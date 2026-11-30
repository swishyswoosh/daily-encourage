package app.dailyencouragement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

fun LocalDate.formatDate(skeleton: String, locale: Locale): String =
    format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale))

@Composable
private fun LocalDate.shortDate(): String = formatDate("MMMMd", LocalLocale.current.platformLocale)

@Composable
fun ReaderScreen(
    excerpts: Excerpts,
    source: Source,
    date: LocalDate,
    theme: EncouragementTheme,
    passageTextSize: PassageTextSize?,
    setPassageTextSize: (PassageTextSize?) -> Unit,
    chooseSource: () -> Unit,
    changeDate: (LocalDate) -> Unit,
) {
    val result by key(source, date) {
        produceState<Result<ExcerptWithCitation?>?>(null) {
            value = load { excerpts.forDate(source.id, date.monthValue, date.dayOfMonth) }
        }
    }
    val palette = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val onDateChange by rememberUpdatedState(changeDate)
    Column(
        Modifier.fillMaxSize()
            .pointerInput(date, layoutDirection) {
                var distance = 0f
                val minimumSwipe = 56.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = {
                        if (abs(distance) >= minimumSwipe) {
                            val forward = if (layoutDirection == LayoutDirection.Ltr) distance < 0 else distance > 0
                            onDateChange(if (forward) date.plusDays(1) else date.minusDays(1))
                        }
                    },
                    onHorizontalDrag = { _, amount -> distance += amount },
                )
            }
            .padding(horizontal = 22.dp),
    ) {
        SourceButton(source.label, chooseSource)
        val dateButtonSize = Modifier.size(width = 52.dp, height = 28.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { changeDate(date.minusDays(1)) }, modifier = dateButtonSize) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day", Modifier.size(18.dp))
            }
            Text(date.shortDate(), Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            IconButton(onClick = { changeDate(date.plusDays(1)) }, modifier = dateButtonSize) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day", Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = palette.primary)
        val entry = result?.getOrNull()
        if (entry != null) {
            key(entry.excerpt.id) {
                ReaderPassage(entry, theme, passageTextSize, setPassageTextSize, Modifier.weight(1f))
            }
        } else {
            if (result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text(if (result?.isFailure == true) "Couldn’t load the excerpt." else "No excerpt for this date.",
                Modifier.padding(vertical = 20.dp))
        }
    }
}

@Composable
private fun ReaderPassage(
    entry: ExcerptWithCitation,
    theme: EncouragementTheme,
    selectedSize: PassageTextSize?,
    setSize: (PassageTextSize?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val excerpt = entry.excerpt
    val sage = theme == EncouragementTheme.Sage
    val cardPadding = if (sage) 16.dp else 0.dp
    val verticalPadding = 12.dp
    val controlsHeight = 48.dp
    val palette = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val width = with(density) { (maxWidth - cardPadding * 2).coerceAtLeast(1.dp).roundToPx() }
        val height = with(density) {
            (maxHeight - controlsHeight - (verticalPadding + cardPadding) * 2)
                .coerceAtLeast(0.dp).roundToPx()
        }
        val template = passageTextStyle(theme, PassageTextSize.of(23))
        val measurer = rememberTextMeasurer()
        val size = selectedSize ?: remember(excerpt.body, template, width, height, measurer) {
            fitPassageTextSize { candidate ->
                val layout = measurer.measure(
                    text = excerpt.body,
                    style = template.withPassageTextSize(candidate),
                    constraints = Constraints(maxWidth = width),
                )
                layout.size.height <= height && !layout.didOverflowWidth
            }
        }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(vertical = verticalPadding)) {
                Surface(
                    color = if (sage) Color(0xFFF7F8EE) else palette.surface,
                    shape = RoundedCornerShape(if (sage) 20.dp else 0.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(cardPadding)) {
                        SelectionContainer {
                            Text(excerpt.body, style = template.withPassageTextSize(size))
                        }
                        excerpt.page?.let { page -> ExcerptCitation(page, entry.citation) }
                        excerpt.events?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(Modifier.padding(top = 24.dp, bottom = 12.dp))
                            Text("Events", style = MaterialTheme.typography.titleMedium)
                            Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            PassageSizeControls(
                selectedSize, size, setSize,
                Modifier.align(Alignment.CenterHorizontally).height(controlsHeight),
                compact = true,
            )
        }
    }
}

@Composable
private fun ExcerptCitation(page: Int, writing: WisdomWriting?) {
    val palette = MaterialTheme.colorScheme
    val label = "WND p. $page"
    val citation = buildAnnotatedString {
        if (writing == null) {
            append(label)
        } else {
            val url = "https://www.nichirenlibrary.org/en/wnd-1/Content/${writing.id}#p$page"
            val style = SpanStyle(color = palette.primary, textDecoration = TextDecoration.Underline)
            withLink(LinkAnnotation.Url(url, TextLinkStyles(style = style))) { append(label) }
        }
    }
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        writing?.let {
            Text(it.title, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Text(citation, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        writing?.context?.let {
            Text(it, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun CalendarScreen(
    selected: LocalDate,
    today: LocalDate,
    source: Source,
    month: LocalDate,
    chooseSource: () -> Unit,
    changeMonth: (LocalDate) -> Unit,
    openDate: (LocalDate) -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val offset = (month.dayOfWeek.value - firstDay.value + 7) % 7
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    val palette = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        SourceButton(source.label, chooseSource)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { changeMonth(month.minusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
            }
            Text(month.formatDate("yMMMM", locale), style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = { changeMonth(month.plusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
            }
        }
        HorizontalDivider(color = palette.primary)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            repeat(7) { column ->
                val weekday = DayOfWeek.of((firstDay.value + column - 1) % 7 + 1)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(weekday.getDisplayName(DateTextStyle.NARROW, locale),
                        Modifier.semantics { contentDescription = weekday.getDisplayName(DateTextStyle.FULL, locale) },
                        color = palette.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider()
        repeat(weeks) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = row * 7 + column + 1 - offset
                    val cellDate = if (day in 1..month.lengthOfMonth()) month.withDayOfMonth(day) else null
                    val description = cellDate?.formatDate("yMMMMEEEEd", locale)
                    val cellModifier = if (cellDate == null) Modifier else Modifier
                        .clickable(role = Role.Button) { openDate(cellDate) }
                        .semantics { contentDescription = description.orEmpty() }
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).then(cellModifier), contentAlignment = Alignment.Center) {
                        if (cellDate != null) {
                            val active = selected == cellDate
                            val circle = when {
                                active -> Modifier.background(palette.primary, CircleShape)
                                today == cellDate -> Modifier.border(1.dp, palette.primary, CircleShape)
                                else -> Modifier
                            }
                            Box(circle.defaultMinSize(minWidth = 36.dp, minHeight = 36.dp).padding(4.dp),
                                contentAlignment = Alignment.Center) {
                                Text(day.toString(), color = if (active) palette.onPrimary else palette.onSurface)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        TextButton(onClick = { changeMonth(today.withDayOfMonth(1)); openDate(today) },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp)) {
            Text("Jump to today")
        }
    }
}

@Composable
fun SearchScreen(
    excerpts: Excerpts,
    text: String,
    source: Source?,
    changeText: (String) -> Unit,
    changeScope: (Source?) -> Unit,
    selectHit: (SearchHit) -> Unit,
) {
    var showScope by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val terms = remember(text) { keywordQuery(text) }
    val result by key(terms, source) {
        produceState<Result<List<SearchHit>>?>(null) {
            if (terms.isNotEmpty()) {
                delay(150)
                value = load { excerpts.search(terms, source?.id) }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { changeText(it.take(512)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search excerpts") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (text.isNotEmpty()) IconButton(onClick = { changeText("") }) {
                    Icon(Icons.Filled.Clear, "Clear search")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        )
        Spacer(Modifier.height(10.dp))
        SourceButton(source?.label ?: "All sources") { showScope = true }
        Spacer(Modifier.height(10.dp))
        val entries = result?.getOrNull()
        when {
            terms.isEmpty() -> Text("Enter a keyword.", Modifier.padding(top = 12.dp))
            result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            entries == null -> Text("Couldn’t search the excerpts.", Modifier.padding(top = 12.dp))
            entries.isEmpty() -> Text("No excerpts found.", Modifier.padding(top = 12.dp))
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(entries, key = { it.id }) { hit ->
                    val label = Source.fromId(hit.source)?.label.orEmpty()
                    val date = LocalDate.of(2024, hit.month, hit.day)
                    HorizontalDivider()
                    Column(Modifier.fillMaxWidth().clickable {
                        focus.clearFocus()
                        selectHit(hit)
                    }.padding(vertical = 14.dp)) {
                        Text(date.shortDate() + " · " + label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(highlight(hit.excerpt, MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer),
                            Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    if (showScope) SourceSheet(source, allowAll = true, dismiss = { showScope = false }) {
        changeScope(it)
        showScope = false
    }
}

private fun highlight(text: String, color: Color, foreground: Color): AnnotatedString = buildAnnotatedString {
    var highlighted = false
    var start = 0
    text.forEachIndexed { index, character ->
        if (character == '\u0001' || character == '\u0002') {
            if (highlighted) withStyle(SpanStyle(color = foreground, background = color)) {
                append(text.substring(start, index))
            } else append(text.substring(start, index))
            highlighted = character == '\u0001'
            start = index + 1
        }
    }
    append(text.substring(start))
}

@Composable
private fun SourceButton(label: String, choose: () -> Unit) {
    OutlinedButton(
        onClick = choose, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Choose source")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceSheet(selected: Source?, allowAll: Boolean, dismiss: () -> Unit, choose: (Source?) -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
            .padding(bottom = 24.dp).selectableGroup()) {
            Text("Choose a source", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
            Source.entries.forEach { source -> ChoiceRow(source.label, source == selected) { choose(source) } }
            if (allowAll) ChoiceRow("All sources", selected == null) { choose(null) }
        }
    }
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 58.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 10.dp), style = MaterialTheme.typography.titleMedium)
        RadioButton(selected = selected, onClick = null)
    }
}

private suspend fun <T> load(read: suspend () -> T): Result<T> = try {
    Result.success(read())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    android.util.Log.e("DailyEncouragement", "Could not read local database", failure)
    Result.failure(failure)
}
