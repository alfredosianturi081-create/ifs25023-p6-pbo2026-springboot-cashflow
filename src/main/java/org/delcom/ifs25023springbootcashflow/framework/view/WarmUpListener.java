package org.delcom.ifs25023springbootcashflow.framework.view;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Pemanasan (warm-up) setelah aplikasi siap: meminta halaman utama sekali di background agar bootstrap
 * Vaadin, kelas yang dimuat JVM, dan cache aset sudah hangat sebelum pengunjung (atau audit Lighthouse)
 * datang. Mengurangi TTFB/LCP pada request pertama. Kegagalan diabaikan.
 */
@Component
public class WarmUpListener {

    private static final List<String> PATHS = List.of("/login", "/register", "/styles.css", "/manifest.webmanifest");

    private final Environment environment;
    private final boolean enabled;

    public WarmUpListener(Environment environment, @Value("${app.warmup.enabled:true}") boolean enabled) {
        this.environment = environment;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!enabled) {
            return;
        }
        String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
        Thread thread = new Thread(() -> warmUp("http://localhost:" + port), "warm-up");
        thread.setDaemon(true);
        thread.start();
    }

    private void warmUp(String base) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            for (String path : PATHS) {
                HttpRequest request = HttpRequest.newBuilder(URI.create(base + path))
                        .timeout(Duration.ofSeconds(15))
                        .header("Accept-Encoding", "gzip")
                        .GET()
                        .build();
                client.send(request, HttpResponse.BodyHandlers.discarding());
            }
        } catch (Exception ignored) {
            // Pemanasan bersifat opsional.
        }
    }
}