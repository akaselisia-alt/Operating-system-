package com.iosl.launcher.data

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

data class NotifItem(
    val key: String, val pkg: String, val appName: String, val title: String, val text: String,
    val time: Long, val intent: PendingIntent?, val clearable: Boolean,
)

data class MediaInfo(val title: String, val artist: String, val playing: Boolean, val controller: MediaController)

/** Process-wide bridge between the NotificationListenerService and the Compose UI. */
object NotificationHub {
    val items = MutableStateFlow<List<NotifItem>>(emptyList())
    val events = MutableSharedFlow<NotifItem>(extraBufferCapacity = 8)
    val media = MutableStateFlow<MediaInfo?>(null)
    val connected = MutableStateFlow(false)
    @Volatile var service: LauncherNotificationService? = null

    fun hasAccess(ctx: Context): Boolean = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun dismiss(key: String) { service?.cancelNotification(key) }
    fun dismissAll() { service?.cancelAllNotifications() }
}

class LauncherNotificationService : NotificationListenerService() {
    private var sessions: MediaSessionManager? = null
    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { updateMedia(it) }

    override fun onListenerConnected() {
        NotificationHub.service = this
        NotificationHub.connected.value = true
        refresh()
        try {
            sessions = getSystemService(MediaSessionManager::class.java)
            val cn = ComponentName(this, LauncherNotificationService::class.java)
            sessions?.addOnActiveSessionsChangedListener(sessionListener, cn)
            updateMedia(sessions?.getActiveSessions(cn))
        } catch (e: SecurityException) { /* media access not granted */ }
    }

    override fun onListenerDisconnected() {
        NotificationHub.connected.value = false
        NotificationHub.service = null
        try { sessions?.removeOnActiveSessionsChangedListener(sessionListener) } catch (_: Exception) {}
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        refresh()
        convert(sbn)?.let { NotificationHub.events.tryEmit(it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) { refresh() }

    private fun refresh() {
        val list = try { activeNotifications?.toList().orEmpty() } catch (e: Exception) { emptyList() }
        NotificationHub.items.value = list.mapNotNull { convert(it) }.sortedByDescending { it.time }
    }

    private fun convert(sbn: StatusBarNotification): NotifItem? {
        val n = sbn.notification
        if (sbn.packageName == packageName) return null
        if (n.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return null
        val ex = n.extras
        val title = ex.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (ex.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(android.app.Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val app = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString() } catch (e: Exception) { sbn.packageName }
        return NotifItem(sbn.key, sbn.packageName, app, title, text, sbn.postTime, n.contentIntent, sbn.isClearable)
    }

    private fun updateMedia(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.metadata != null }
        if (c == null) { NotificationHub.media.value = null; return }
        val md = c.metadata
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        NotificationHub.media.value = MediaInfo(
            md?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            md?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            playing, c,
        )
    }
}
