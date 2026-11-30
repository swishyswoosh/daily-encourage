package app.dailyencouragement

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider
        if (provider != ComponentName(this, ExcerptWidgetReceiver::class.java)) {
            finish()
            return
        }
        val preferences = EncouragementPreferences(this)
        setContent {
            var selection by rememberSaveable { mutableStateOf(preferences.pinnedSource(id)) }
            val theme = preferences.themeSelection.palette(isSystemInDarkTheme())
            DailyEncouragementTheme(theme) {
                Scaffold { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(22.dp)) {
                        Text("Widget source", style = MaterialTheme.typography.headlineSmall)
                        Column(Modifier.padding(top = 18.dp).selectableGroup()) {
                            Source.entries.forEach { source ->
                                ChoiceRow(source.label, selection == source) { selection = source }
                            }
                            ChoiceRow("Follow app default", selection == null) { selection = null }
                            HorizontalDivider()
                        }
                        Button(onClick = {
                            preferences.setWidgetSource(id, selection)
                            WidgetRefresh.schedule(this@WidgetSettingsActivity)
                            lifecycleScope.launch {
                                val glanceId = GlanceAppWidgetManager(this@WidgetSettingsActivity).getGlanceIdBy(id)
                                ExcerptWidget().refresh(this@WidgetSettingsActivity, glanceId)
                                setResult(Activity.RESULT_OK, result)
                                finish()
                            }
                        }, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) { Text("Save widget") }
                    }
                }
            }
        }
    }
}
