package com.lavasmp.discord;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.util.TextUtil;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

public class DiscordWebhookService {

    private final LavaSMPPlugin plugin;
    private final HttpClient httpClient;
    private final AtomicLong lastErrorLogMs = new AtomicLong(0L);

    public DiscordWebhookService(LavaSMPPlugin plugin) {
        this.plugin = plugin;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
    }

    public void sendChatMessage(String username, String message) {
        String url = plugin.getConfigManager().getChatWebhookUrl();
        if (url.isBlank()) {
            return;
        }
        String safeUser = TextUtil.jsonEscape(sanitizeDiscord(username));
        String safeMsg = TextUtil.jsonEscape(sanitizeDiscord(message));
        String json = "{\"username\":\"" + safeUser + "\",\"content\":\"" + safeMsg + "\"}";
        postAsync(url, json);
    }

    public void sendChatEmbed(String title, String description, int color) {
        String url = plugin.getConfigManager().getChatWebhookUrl();
        if (url.isBlank()) {
            return;
        }
        postAsync(url, buildEmbedJson(title, description, color));
    }

    public void sendStaffLog(String title, String description, int color) {
        String url = plugin.getConfigManager().getStaffWebhookUrl();
        if (url.isBlank()) {
            return;
        }
        postAsync(url, buildEmbedJson(title, description, color));
    }

    public void sendReportTicket(int ticketId, String reporter, String target, String reason,
                                 String world, int x, int y, int z) {
        String desc = "**Ticket #" + ticketId + "**\n"
                + "**Reporter:** " + reporter + "\n"
                + "**Target:** " + target + "\n"
                + "**Reason:** " + reason + "\n"
                + "**Coords:** `" + world + "` (" + x + ", " + y + ", " + z + ")";
        sendStaffLog("Player Report", desc, 0xFF4500);
    }

    private String buildEmbedJson(String title, String description, int color) {
        String serverName = TextUtil.jsonEscape(plugin.getConfigManager().getServerName());
        String safeTitle = TextUtil.jsonEscape(sanitizeDiscord(title));
        String safeDesc = TextUtil.jsonEscape(sanitizeDiscord(description));
        String timestamp = Instant.now().toString();
        return "{"
                + "\"username\":\"" + serverName + "\","
                + "\"embeds\":[{"
                + "\"title\":\"" + safeTitle + "\","
                + "\"description\":\"" + safeDesc + "\","
                + "\"color\":" + color + ","
                + "\"timestamp\":\"" + timestamp + "\""
                + "}]"
                + "}";
    }

    private String sanitizeDiscord(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("@everyone", "@\u200beveryone")
                .replace("@here", "@\u200bhere");
    }

    private void postAsync(String url, String jsonBody) {
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(8))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
                int code = response.statusCode();
                if (code < 200 || code >= 300) {
                    logThrottled("Discord webhook returned HTTP " + code);
                }
            } catch (Exception ex) {
                logThrottled("Discord webhook failed: " + ex.getMessage());
            }
        });
    }

    private void logThrottled(String msg) {
        long now = System.currentTimeMillis();
        long prev = lastErrorLogMs.get();
        if (now - prev > 30_000L && lastErrorLogMs.compareAndSet(prev, now)) {
            plugin.getLogger().warning(msg);
        }
    }
}
