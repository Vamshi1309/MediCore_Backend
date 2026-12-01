package com.vamshi.HospitalManagementSystem.config;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;

/**
 * Firebase Admin SDK setup for push notifications (FCM).
 *
 * Credentials come from FIREBASE_CREDENTIALS_BASE64 (service-account JSON,
 * base64-encoded) or, as a fallback, FIREBASE_CREDENTIALS_PATH. When neither is
 * set, push is disabled: no FirebaseMessaging bean is created and the app still
 * starts.
 */
@Configuration
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Value("${firebase.credentials-base64:}")
    private String credentialsBase64;

    @Value("${firebase.credentials-path:}")
    private String credentialsPath;

    @Bean
    public FirebaseMessaging firebaseMessaging() throws IOException {
        FirebaseApp app = FirebaseApp.getApps().isEmpty()
                ? initApp()
                : FirebaseApp.getInstance();

        if (app == null) {
            return null; // Spring treats a null @Bean as "no bean"; ObjectProvider sees it as absent.
        }
        return FirebaseMessaging.getInstance(app);
    }

    private FirebaseApp initApp() throws IOException {
        try (InputStream credentials = openCredentials()) {
            if (credentials == null) {
                log.warn("Firebase credentials not configured "
                        + "(FIREBASE_CREDENTIALS_BASE64 / FIREBASE_CREDENTIALS_PATH); push notifications are disabled");
                return null;
            }
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(credentials))
                    .build();
            FirebaseApp app = FirebaseApp.initializeApp(options);
            log.info("Firebase initialized; push notifications are enabled");
            return app;
        }
    }

    private InputStream openCredentials() throws IOException {
        if (credentialsBase64 != null && !credentialsBase64.isBlank()) {
            byte[] json = Base64.getDecoder().decode(credentialsBase64.strip());
            return new ByteArrayInputStream(json);
        }
        if (credentialsPath != null && !credentialsPath.isBlank()) {
            return new FileInputStream(credentialsPath.strip());
        }
        return null;
    }
}
