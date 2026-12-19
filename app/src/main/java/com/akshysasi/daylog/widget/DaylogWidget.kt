package com.akshysasi.daylog.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.akshysasi.daylog.MainActivity
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.RoutineCompletion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RoutineIdKey = ActionParameters.Key<Long>("daylog_routine_id")

class ToggleRoutineAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val routineId = parameters[RoutineIdKey] ?: return
        val appContext = context.applicationContext
        val database = DaylogDatabase.get(appContext)
        val today = LocalDate.now().toString()
        val currentlyCompleted = database.routineDao().getAllCompletions()
            .firstOrNull { it.routineId == routineId && it.date == today }?.completed == true
        database.routineDao().setCompletion(
            RoutineCompletion(routineId = routineId, date = today, completed = !currentlyCompleted)
        )
        DaylogWidget().update(appContext, glanceId)
    }
}

class DaylogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DaylogWidget()
}

class DaylogWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val database = DaylogDatabase.get(appContext)
        val today = LocalDate.now()
        val state = DaylogWidgetStateBuilder.build(
            routines = database.routineDao().getAllRoutines(),
            completions = database.routineDao().getAllCompletions(),
            today = today,
            gratitudeDoneToday = database.gratitudeDao().getAll().any { it.date == today.toString() },
            wisdomSnippet = com.akshysasi.daylog.data.wisdom.WisdomCatalog.forDate(today).text
        )
        provideContent { DaylogWidgetContent(state) }
    }
}

private object WidgetColors {
    val Background = Color(0xFF171719)
    val Border = Color(0xFF2B2B30)
    val Accent = Color(0xFFC7C7CC)
    val Muted = Color(0xFF8E8E94)
    val OnAccent = Color(0xFF0B0B0C)
}

@Composable
private fun DaylogWidgetContent(state: DaylogWidgetState) {
    val widgetWidth = LocalSize.current.width
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ColorProvider(WidgetColors.Background))
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp)
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "DAYLOG",
                style = TextStyle(color = ColorProvider(WidgetColors.Accent), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                state.date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                style = TextStyle(color = ColorProvider(WidgetColors.Muted), fontSize = 10.sp)
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        Text(
            "${state.completedCount}/${state.totalCount} routines",
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(GlanceModifier.height(6.dp))
        Box(
            modifier = GlanceModifier.fillMaxWidth().height(6.dp).background(ColorProvider(WidgetColors.Border))
        ) {
            if (state.percent > 0) {
                Box(
                    modifier = GlanceModifier.width(widgetWidth * (state.percent / 100f)).height(6.dp)
                        .background(ColorProvider(WidgetColors.Accent))
                ) {}
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(
            if (state.gratitudeDoneToday) "Gratitude ✓ done today" else "Gratitude — not yet today",
            style = TextStyle(color = ColorProvider(if (state.gratitudeDoneToday) WidgetColors.Accent else WidgetColors.Muted), fontSize = 11.sp)
        )
        if (state.wisdomSnippet.isNotBlank()) {
            Spacer(GlanceModifier.height(6.dp))
            Text(
                "“${state.wisdomSnippet}”",
                style = TextStyle(color = ColorProvider(WidgetColors.Muted), fontSize = 11.sp, fontStyle = androidx.glance.text.FontStyle.Italic),
                maxLines = 2
            )
        }
        Spacer(GlanceModifier.height(8.dp))

        if (state.routines.isEmpty()) {
            Text("No routines yet", style = TextStyle(color = ColorProvider(WidgetColors.Muted), fontSize = 12.sp))
        } else {
            state.routines.take(3).forEach { routine ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth()
                        .clickable(actionRunCallback<ToggleRoutineAction>(actionParametersOf(RoutineIdKey to routine.id)))
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier.size(16.dp)
                            .background(ColorProvider(if (routine.completed) WidgetColors.Accent else WidgetColors.Background)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (routine.completed) {
                            Text(
                                "✓",
                                style = TextStyle(color = ColorProvider(WidgetColors.OnAccent), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    Text(
                        routine.title,
                        style = TextStyle(
                            color = ColorProvider(if (routine.completed) WidgetColors.Muted else Color.White),
                            fontSize = 13.sp,
                            textDecoration = if (routine.completed) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        modifier = GlanceModifier.padding(start = 10.dp).defaultWeight(),
                        maxLines = 1
                    )
                }
            }
            if (state.routines.size > 3) {
                Text(
                    "+${state.routines.size - 3} more",
                    style = TextStyle(color = ColorProvider(WidgetColors.Muted), fontSize = 11.sp),
                    modifier = GlanceModifier.padding(top = 2.dp)
                )
            }
        }

        Spacer(GlanceModifier.defaultWeight())
        Button(
            text = "Write in journal",
            onClick = actionStartActivity<MainActivity>(),
            modifier = GlanceModifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = ColorProvider(WidgetColors.Accent),
                contentColor = ColorProvider(WidgetColors.OnAccent)
            )
        )
    }
}
