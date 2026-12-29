package cz.zakazky3d

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Reminders {
    const val CHANNEL = "reminders"
    const val ACTION_FIRE = "cz.zakazky3d.FIRE"
    const val ACTION_SNOOZE = "cz.zakazky3d.SNOOZE"
    const val EXTRA_ORDER = "order"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Připomínky zakázek", NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun broadcast(context: Context, action: String, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action)
                .setData(Uri.fromParts("order", id, null)).putExtra(EXTRA_ORDER, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Nastaví nebo zruší budík tak, aby odpovídal stavu zakázky. Minulý čas spustí připomínku hned. */
    fun sync(context: Context, order: Order) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = broadcast(context, ACTION_FIRE, order.id)
        if (!order.reminderPending) {
            alarms.cancel(pi)
            if (!order.active) NotificationManagerCompat.from(context).cancel(order.id, 0)
            return
        }
        val at = order.remindAt!!
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms())
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun cancel(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(broadcast(context, ACTION_FIRE, id))
        NotificationManagerCompat.from(context).cancel(id, 0)
    }

    fun notificationsAllowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, order: Order) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setData(Uri.fromParts("order", order.id, null))
                .putExtra(EXTRA_ORDER, order.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = listOfNotNull(
            order.customer.ifBlank { null },
            order.deadline?.let { "Termín: ${relativeDeadline(it).lowercase(Cs)}" },
            order.status.label,
        ).joinToString(" · ")
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF00AE42.toInt())
            .setContentTitle(order.title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Připomenout za hodinu", broadcast(context, ACTION_SNOOZE, order.id))
            .build()
        NotificationManagerCompat.from(context).notify(order.id, 0, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val order = intent.getStringExtra(Reminders.EXTRA_ORDER)?.let { context.store.order(it) } ?: return
        when (intent.action) {
            Reminders.ACTION_FIRE -> if (order.reminderPending) {
                Reminders.show(context, order)
                context.store.save(order.copy(reminded = true))
            }
            Reminders.ACTION_SNOOZE -> {
                NotificationManagerCompat.from(context).cancel(order.id, 0)
                context.store.save(order.copy(remindAt = System.currentTimeMillis() + 3_600_000, reminded = false))
            }
        }
    }
}

/** Budíky po restartu telefonu a aktualizaci aplikace mizí, je třeba je nastavit znovu. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        context.store.data.value.orders.filter { it.reminderPending }.forEach { Reminders.sync(context, it) }
    }
}
