package com.amaannaleem.wanderleaf.data;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Receives messages sent from the Firebase console while the app is open. */
public class PushService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(@NonNull RemoteMessage m) {
        RemoteMessage.Notification n = m.getNotification();
        if (n == null) return;
        Notify.show(this, "p_" + m.getMessageId(), n.getTitle() == null ? "Wanderleaf" : n.getTitle(),
                n.getBody() == null ? "" : n.getBody(), "news", "");
    }

    @Override
    public void onNewToken(@NonNull String token) {
        // Console campaigns reach every install, so the token does not need to be stored.
    }
}
