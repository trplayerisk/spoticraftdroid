package dev.spotifybridge

import android.service.notification.NotificationListenerService

/**
 * Bilerek boş. Bu bileşenin tek görevi, kullanıcı "Bildirim erişimi" verdiğinde
 * MediaSessionManager.getActiveSessions(...) çağrısına izin kazandırmak.
 * Bildirimlerin içeriğini okumuyoruz.
 */
class MediaListenerService : NotificationListenerService()
