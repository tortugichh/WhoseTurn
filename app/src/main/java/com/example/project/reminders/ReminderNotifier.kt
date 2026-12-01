package com.example.project.reminders

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.project.MainActivity
import com.example.project.R
import com.example.project.data.DueChoreReminder

class ReminderNotifier(private val context: Context) : ReminderNotifications {
    private val manager = NotificationManagerCompat.from(context)

    override fun canNotify(): Boolean {
        if (!hasPermission() || !manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannelCompat(CHANNEL_ID)
        return channel == null || channel.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    override fun show(reminders: List<DueChoreReminder>) {
        if (reminders.isEmpty()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        createChannel()
        manager.notify(NOTIFICATION_ID, build(reminders))
    }

    override fun cancel() {
        manager.cancel(NOTIFICATION_ID)
    }

    fun build(reminders: List<DueChoreReminder>): Notification {
        val resources = context.resources
        val lines = reminders.map { resources.getString(R.string.reminder_line, it.title, it.assigneeName) }
        val title = resources.getQuantityString(R.plurals.reminder_title, reminders.size, reminders.size)
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
        lines.take(MAX_LINES).forEach(style::addLine)
        if (lines.size > MAX_LINES) {
            style.setSummaryText(resources.getString(R.string.reminder_more, lines.size - MAX_LINES))
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_check)
            .setContentTitle(title)
            .setContentText(lines.joinToString(separator = ", "))
            .setStyle(style)
            .setNumber(reminders.size)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setContentIntent(openChoresIntent())
            .setAutoCancel(true)
            .build()
    }

    fun showChoresIntent(): Intent = Intent(context, MainActivity::class.java)
        .setAction(ACTION_SHOW_CHORES)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private fun openChoresIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_SHOW_CHORES,
        showChoresIntent(),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.reminder_channel_name))
                .setDescription(context.getString(R.string.reminder_channel_description))
                .build(),
        )
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val ACTION_SHOW_CHORES = "com.example.project.action.SHOW_CHORES"
        const val CHANNEL_ID = "chore_reminders"
        private const val REQUEST_SHOW_CHORES = 0
        const val NOTIFICATION_ID = 1001
        private const val MAX_LINES = 5
    }
}
