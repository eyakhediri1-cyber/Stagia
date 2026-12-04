package tn.gestionstages.backend.config;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthRateLimitInterceptor implements HandlerInterceptor {

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    private final int maxTokens;
    private final long refillIntervalMillis;

    public AuthRateLimitInterceptor(
            @Value("${app.rate-limit.auth.requests-per-minute:20}") int maxTokens,
            @Value("${app.rate-limit.auth.window-seconds:60}") int windowSeconds) {
        this.maxTokens = maxTokens;
        this.refillIntervalMillis = TimeUnit.SECONDS.toMillis(windowSeconds);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String key = getClientKey(request);
        TokenBucket bucket = buckets.computeIfAbsent(key, k -> new TokenBucket(maxTokens, refillIntervalMillis));

        if (!bucket.tryConsume()) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(bucket.getRetryAfterSeconds()));
            response.setContentType("application/json");
            try {
                response.getWriter().write("""
                    {"error":"Trop de requêtes","message":"Veuillez patienter avant de réessayer"}
                    """);
            } catch (Exception ignored) {
            }
            return false;
        }
        return true;
    }

    private String getClientKey(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }
        String path = request.getServletPath();
        return ip + ":" + path;
    }

    private static class TokenBucket {
        private final int capacity;
        private final long refillIntervalMillis;
        private int tokens;
        private long lastRefill;

        TokenBucket(int capacity, long refillIntervalMillis) {
            this.capacity = capacity;
            this.refillIntervalMillis = refillIntervalMillis;
            this.tokens = capacity;
            this.lastRefill = System.currentTimeMillis();
        }

        synchronized boolean tryConsume() {
            refill();
            if (tokens > 0) {
                tokens--;
                return true;
            }
            return false;
        }

        synchronized int getRetryAfterSeconds() {
            refill();
            if (tokens > 0) return 0;
            long elapsed = System.currentTimeMillis() - lastRefill;
            long wait = refillIntervalMillis - elapsed;
            return Math.max(1, (int) TimeUnit.MILLISECONDS.toSeconds(wait));
        }

        private void refill() {
            long now = System.currentTimeMillis();
            if (now - lastRefill >= refillIntervalMillis) {
                tokens = capacity;
                lastRefill = now;
            }
        }
    }
}