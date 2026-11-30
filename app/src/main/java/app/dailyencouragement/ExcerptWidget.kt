package app.dailyencouragement

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.currentState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ExcerptWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            // update() can reuse this composition. A revision invalidates its date and content.
            val revision = currentState<Preferences>()[WidgetRevision]
            key(revision) {
                val preferences = EncouragementPreferences(context)
                val selection = preferences.themeSelection
                val light = themeColors(selection.palette(systemDark = false))
                val dark = themeColors(selection.palette(systemDark = true))
                val colors = WidgetColors(
                    ColorProvider(day = light.surface, night = dark.surface),
                    ColorProvider(day = light.onSurface, night = dark.onSurface),
                    ColorProvider(day = light.onSurfaceVariant, night = dark.onSurfaceVariant),
                )
                val card by produceState<WidgetExcerpt?>(initialValue = null) {
                    val source = widgetSource(preferences.pinnedSource(widgetId), preferences.source)
                    val date = LocalDate.now()
                    val body = try {
                        ExcerptStore.open(context).excerpts().forDate(source.id, date.monthValue, date.dayOfMonth)?.excerpt?.body
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Log.e("DailyEncouragement", "Could not load widget excerpt", failure)
                        null
                    }
                    val launch = Intent(context, MainActivity::class.java).apply {
                        action = OpenAction
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        putExtra(SourceExtra, source.id)
                        putExtra(DateExtra, date.toString())
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    val configure = Intent(context, WidgetSettingsActivity::class.java).apply {
                        data = Uri.fromParts("dailyencouragement-widget", widgetId.toString(), null)
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val speech = body?.takeIf { it.isNotBlank() }?.let { excerpt ->
                        Intent(context, WidgetSpeechActivity::class.java).apply {
                            data = Uri.Builder().scheme("dailyencouragement-widget").authority("speech")
                                .appendPath(widgetId.toString()).appendPath(source.id).appendPath(date.toString()).build()
                            putExtra(WidgetSpeechActivity.ExcerptText, excerpt)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    val label = date.formatDate("MMMMd", context.resources.configuration.locales[0])
                    value = WidgetExcerpt(label, source, body, launch, configure, speech)
                }
                val entry = card
                if (entry != null) ExcerptCard(entry, colors, context.getString(R.string.widget_read_aloud))
                else Text("Loading today’s encouragement…", style = TextStyle(color = colors.text))
            }
        }
    }

    suspend fun refresh(context: Context, id: GlanceId) {
        updateAppWidgetState(context, id) { state ->
            state[WidgetRevision] = (state[WidgetRevision] ?: 0L) + 1L
        }
        update(context, id)
    }

    suspend fun refreshAll(context: Context) {
        GlanceAppWidgetManager(context).getGlanceIds(ExcerptWidget::class.java).forEach { id ->
            refresh(context, id)
        }
    }

    companion object {
        const val OpenAction = "app.dailyencouragement.OPEN_WIDGET"
        const val SourceExtra = "excerpt_source"
        const val DateExtra = "excerpt_date"
        private val WidgetRevision = longPreferencesKey("excerpt_revision")
    }
}

private data class WidgetExcerpt(
    val dateLabel: String,
    val source: Source,
    val body: String?,
    val launch: Intent,
    val configure: Intent,
    val speech: Intent?,
)

private data class WidgetColors(
    val surface: ColorProvider,
    val text: ColorProvider,
    val secondaryText: ColorProvider,
)

@Composable
private fun ExcerptCard(entry: WidgetExcerpt, colors: WidgetColors, readAloudLabel: String) {
    val openExcerpt = actionStartActivity(entry.launch)
    Column(
        GlanceModifier.fillMaxSize()
            .background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(colors.surface))
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.dateLabel, GlanceModifier.defaultWeight().clickable(openExcerpt),
                style = TextStyle(color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif),
                maxLines = 1,
            )
            entry.speech?.let { speech ->
                Text(
                    readAloudLabel,
                    GlanceModifier.clickable(actionStartActivity(speech)).padding(start = 10.dp, top = 7.dp, bottom = 7.dp),
                    style = TextStyle(color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
        Row(
            GlanceModifier.fillMaxWidth().clickable(actionStartActivity(entry.configure)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.source.label, GlanceModifier.defaultWeight(),
                style = TextStyle(color = colors.secondaryText, fontSize = 12.sp),
                maxLines = 2,
            )
            Image(
                ImageProvider(R.drawable.ic_dropdown), "Widget source settings", GlanceModifier.size(16.dp),
                colorFilter = ColorFilter.tint(colors.secondaryText),
            )
        }
        LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
            item {
                Text(
                    entry.body?.trim() ?: "Open to load today’s excerpt.",
                    GlanceModifier.fillMaxWidth().clickable(openExcerpt),
                    style = TextStyle(color = colors.text, fontSize = 15.sp, fontFamily = FontFamily.Serif),
                )
            }
        }
    }
}

class ExcerptWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExcerptWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetRefresh.schedule(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        WidgetRefresh.cancel(context)
        super.onDisabled(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val preferences = EncouragementPreferences(context)
        appWidgetIds.forEach(preferences::removeWidget)
        super.onDeleted(context, appWidgetIds)
    }
}

class WidgetRefresh : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED, RefreshAction -> Unit
            else -> return
        }
        if (widgetIds(context).isEmpty()) return
        schedule(context)
        val task = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ExcerptWidget().refreshAll(context)
            } finally {
                task.finish()
            }
        }
    }

    companion object {
        private const val RefreshAction = "app.dailyencouragement.REFRESH"

        private fun widgetIds(context: Context): IntArray = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ExcerptWidgetReceiver::class.java))

        private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetRefresh::class.java).setAction(RefreshAction),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun schedule(context: Context) {
            if (widgetIds(context).isEmpty()) return
            val zone = ZoneId.systemDefault()
            val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight, pending(context))
        }

        fun cancel(context: Context) {
            context.getSystemService(AlarmManager::class.java).cancel(pending(context))
        }
    }
}
