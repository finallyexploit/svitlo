package dev.svitlo

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDateTime
import java.util.concurrent.Executors

data class PowerModel(
    val label: String,
    val status: String,
    val countdown: String,
    val countdownLabel: String,
    val windows: String,
    val address: String,
    val background: Int,
    val accent: Int,
    val windowList: List<PowerWindow>,
    val nowMinute: Int
)

object PowerModelBuilder {

    fun build(context: Context, now: LocalDateTime = LocalDateTime.now()): PowerModel {
        val ctx = Lang.ui(context)
        val queue = Prefs.queue(ctx)
        val address = Prefs.address(ctx).ifBlank { ctx.getString(R.string.power_address_empty) }
        val label = ctx.getString(R.string.power_widget_label) +
            if (queue.isNotBlank()) " \u00B7 " + queue else ""
        val minute = now.hour * 60 + now.minute

        fun unknown(windows: List<PowerWindow> = emptyList()) = PowerModel(
            label = label,
            status = ctx.getString(R.string.power_status_unknown),
            countdown = "",
            countdownLabel = ctx.getString(R.string.power_open_settings),
            windows = "",
            address = address,
            background = R.drawable.power_unknown,
            accent = 0xFF9DB4D8.toInt(),
            windowList = windows,
            nowMinute = minute
        )

        if (queue.isBlank()) return unknown()

        val status = PowerRepo.status(ctx, queue, now)
        if (!status.hasData) return unknown(status.windows)

        val windowsText = if (status.windows.isNotEmpty()) {
            status.windows.joinToString(" \u00B7 ") { Fmt.hhmm(it.startMin) + "\u2013" + Fmt.hhmm(it.endMin) }
        } else {
            ctx.getString(R.string.power_no_outages)
        }

        return when (status.on) {
            true -> {
                val remaining = if (status.changedAtMinute >= 1440) -1 else status.changedAtMinute - minute
                PowerModel(
                    label = label,
                    status = ctx.getString(R.string.power_status_on),
                    countdown = if (remaining > 0) Fmt.countdown(remaining) else "",
                    countdownLabel = if (remaining > 0) {
                        ctx.getString(R.string.power_to_off)
                    } else {
                        ctx.getString(R.string.power_no_outages)
                    },
                    windows = windowsText,
                    address = address,
                    background = R.drawable.power_on,
                    accent = 0xFFFFC069.toInt(),
                    windowList = status.windows,
                    nowMinute = minute
                )
            }
            false -> PowerModel(
                label = label,
                status = ctx.getString(R.string.power_status_off),
                countdown = Fmt.countdown((status.changedAtMinute - minute).coerceAtLeast(0)),
                countdownLabel = ctx.getString(R.string.power_to_on),
                windows = windowsText,
                address = address,
                background = R.drawable.power_off,
                accent = 0xFFFF9A9A.toInt(),
                windowList = status.windows,
                nowMinute = minute
            )
            else -> unknown(status.windows)
        }
    }
}

object PowerWidgetUi {

    fun render(context: Context, model: PowerModel): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_power)
        views.setImageViewResource(R.id.power_bg, model.background)
        views.setTextViewText(R.id.power_label, model.label)
        views.setTextViewText(R.id.power_status, model.status)
        views.setTextColor(R.id.power_status, model.accent)
        views.setTextViewText(R.id.power_countdown, model.countdown)
        views.setTextViewText(R.id.power_countdown_label, model.countdownLabel)
        views.setTextViewText(R.id.power_windows, model.windows)
        views.setTextViewText(R.id.power_address, model.address)
        views.setImageViewBitmap(
            R.id.power_timeline,
            Timeline.day(model.windowList, model.nowMinute, 0xFFFF6B6B.toInt())
        )
        views.setViewVisibility(
            R.id.power_countdown,
            if (model.countdown.isBlank()) View.GONE else View.VISIBLE
        )

        val pending = PendingIntent.getActivity(
            context,
            1,
            Intent(context, PowerConfigActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.power_root, pending)
        return views
    }

    fun refreshAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, PowerWidget::class.java))
        if (ids.isEmpty()) return
        val views = render(app, PowerModelBuilder.build(app))
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun hasWidgets(context: Context): Boolean =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, PowerWidget::class.java))
            .isNotEmpty()
}

/** Фоновое обновление графика и минутный тик для отсчёта. */
object PowerRefresh {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "svitlo-net").apply { isDaemon = true }
    }

    fun refreshIfStale(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        if (!force && !PowerRepo.isStale(app)) return
        executor.execute {
            try {
                PowerRepo.schedule(app, force = true)
                PowerWidgetUi.refreshAll(app)
            } catch (_: Throwable) {
            }
        }
    }
}

object PowerTicker {
    private const val REQ = 7101
    private const val ACTION = "dev.svitlo.TICK"

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQ,
        Intent(context, PowerTickReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun ensure(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = pending(context)
        manager.cancel(intent)
        manager.setInexactRepeating(
            AlarmManager.RTC,
            System.currentTimeMillis() + 2_000L,
            60_000L,
            intent
        )
    }

    fun stop(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context))
    }
}

class PowerTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PowerWidgetUi.refreshAll(context)
        PowerRefresh.refreshIfStale(context)
    }
}

class PowerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PowerTicker.ensure(context)
        PowerWidgetUi.refreshAll(context)
        PowerRefresh.refreshIfStale(context, force = true)
    }
}

class PowerWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        PowerWidgetUi.refreshAll(context)
        PowerTicker.ensure(context)
        PowerRefresh.refreshIfStale(context, force = true)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        PowerWidgetUi.refreshAll(context)
        PowerTicker.ensure(context)
        PowerRefresh.refreshIfStale(context, force = true)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!PowerWidgetUi.hasWidgets(context)) PowerTicker.stop(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        PowerWidgetUi.refreshAll(context)
    }
}
