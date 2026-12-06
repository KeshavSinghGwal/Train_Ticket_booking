package com.bookbyown.backend.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.InputStream;

/** FCM is initialised only when explicitly enabled with a real service account. */
@Configuration
public class FirebaseConfig {
    @Bean
    @ConditionalOnProperty(name = "app.firebase-enabled", havingValue = "true")
    public FirebaseMessaging firebaseMessaging(AppProperties properties) throws Exception {
        try (InputStream in = new FileInputStream(properties.getFirebaseCredentialsFile())) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(in))
                    .build();
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                    ? FirebaseApp.initializeApp(options) : FirebaseApp.getInstance();
            return FirebaseMessaging.getInstance(app);
        }
    }
}
