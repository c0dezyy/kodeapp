package com.kodeshi.app;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

public class KodeshiMessagingService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        Map<String, String> d = message.getData();
        String title = d.get("title");
        String body = d.get("body");
        if (title == null && body == null && message.getNotification() != null) {
            title = message.getNotification().getTitle();
            body = message.getNotification().getBody();
        }
        if (title == null && body == null) return;

        // Like Messenger: no system notification while the app is open on screen
        // (the site already shows the alert dot inside the app).
        if (MainActivity.inForeground) return;

        Notifier.show(this, title, body);
    }

    @Override
    public void onNewToken(@NonNull String token) {
        // Picked up by MainActivity.onResume(), which re-sends the token to the server.
        getSharedPreferences("kodeshi", Context.MODE_PRIVATE).edit().putBoolean("token_dirty", true).apply();
    }
}
