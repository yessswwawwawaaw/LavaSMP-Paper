package com.lavasmp.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TextUtil {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final DecimalFormat MONEY_FMT = new DecimalFormat("#,##0.##");

    public static final String PREFIX = "&6&lLavaSMP &8» &r";

    private TextUtil() {
    }

    public static Component color(String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        return LEGACY.deserialize(text);
    }

    public static Component guiText(String text) {
        return color(text).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> guiLore(String... lines) {
        List<Component> result = new ArrayList<>(lines.length);
        for (String line : lines) {
            result.add(guiText(line));
        }
        return result;
    }

    public static Component prefixed(String text) {
        return color(PREFIX + text);
    }

    public static String plain(Component component) {
        if (component == null) {
            return "";
        }
        return PLAIN.serialize(component);
    }

    public static String stripColor(String text) {
        if (text == null) {
            return "";
        }
        return PLAIN.serialize(LEGACY.deserialize(text));
    }

    public static String formatMoney(double amount) {
        double abs = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";
        if (abs >= 1_000_000_000.0) {
            return sign + "$" + MONEY_FMT.format(abs / 1_000_000_000.0) + "B";
        }
        if (abs >= 1_000_000.0) {
            return sign + "$" + MONEY_FMT.format(abs / 1_000_000.0) + "M";
        }
        if (abs >= 1_000.0 && abs % 1_000.0 == 0.0) {
            return sign + "$" + MONEY_FMT.format(abs / 1_000.0) + "K";
        }
        return sign + "$" + MONEY_FMT.format(abs);
    }

    public static String formatExactMoney(double amount) {
        return "$" + MONEY_FMT.format(amount);
    }

    public static Double parseMoney(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("$", "");
        double multiplier = 1.0;
        if (cleaned.endsWith("k")) {
            multiplier = 1_000.0;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("m")) {
            multiplier = 1_000_000.0;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("b")) {
            multiplier = 1_000_000_000.0;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        try {
            double val = Double.parseDouble(cleaned) * multiplier;
            if (Double.isNaN(val) || Double.isInfinite(val) || val < 0) {
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static String formatDuration(long seconds) {
        if (seconds < 0) {
            seconds = 0;
        }
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (days > 0) {
            return days + "d " + hours + "h " + minutes + "m";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + secs + "s";
        }
        return secs + "s";
    }

    public static String jsonEscape(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
