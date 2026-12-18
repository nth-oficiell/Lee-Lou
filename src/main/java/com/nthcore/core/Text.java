package com.nthcore.core;

import org.bukkit.ChatColor;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Utilitaires de texte, d'argent et de duree. Tous les affichages sont en francais. */
public final class Text {

    private static final ThreadLocal<DecimalFormat> MONEY = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRANCE)));

    private Text() {
    }

    private static final java.util.regex.Pattern GRADIENT = java.util.regex.Pattern.compile(
            "<gradient:(#[0-9a-fA-F]{6}):(#[0-9a-fA-F]{6})>(.*?)</gradient>", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern HEX = java.util.regex.Pattern.compile("&#([0-9a-fA-F]{6})");

    public static String color(String input) {
        if (input == null) {
            return "";
        }
        String out = applyGradients(input);
        out = ChatColor.translateAlternateColorCodes('&', out);
        return applyHex(out);
    }

    /** Remplace <gradient:#RRGGBB:#RRGGBB>texte</gradient> par un degrade hexadecimale. */
    private static String applyGradients(String input) {
        if (!input.contains("<gradient:")) {
            return input;
        }
        java.util.regex.Matcher matcher = GRADIENT.matcher(input);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String colored = gradient(matcher.group(1), matcher.group(2), matcher.group(3));
            matcher.appendReplacement(buffer, java.util.regex.Matcher.quoteReplacement(colored));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static String gradient(String from, String to, String text) {
        int r1 = Integer.parseInt(from.substring(1, 3), 16);
        int g1 = Integer.parseInt(from.substring(3, 5), 16);
        int b1 = Integer.parseInt(from.substring(5, 7), 16);
        int r2 = Integer.parseInt(to.substring(1, 3), 16);
        int g2 = Integer.parseInt(to.substring(3, 5), 16);
        int b2 = Integer.parseInt(to.substring(5, 7), 16);
        // Seuls les caracteres visibles comptent : &l, &r, etc. restent des codes.
        int visible = 0;
        for (int i = 0; i < text.length(); ) {
            char current = text.charAt(i);
            if (current == '&' && i + 1 < text.length() && isLegacyCode(text.charAt(i + 1))) {
                i += 2;
                continue;
            }
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            visible++;
        }
        StringBuilder sb = new StringBuilder();
        int index = 0;
        for (int i = 0; i < text.length(); ) {
            char current = text.charAt(i);
            if (current == '&' && i + 1 < text.length() && isLegacyCode(text.charAt(i + 1))) {
                sb.append(current).append(text.charAt(i + 1));
                i += 2;
                continue;
            }
            int codePoint = text.codePointAt(i);
            int length = Character.charCount(codePoint);
            double ratio = visible <= 1 ? 0D : (double) index / (double) (visible - 1);
            int r = (int) Math.round(r1 + (r2 - r1) * ratio);
            int g = (int) Math.round(g1 + (g2 - g1) * ratio);
            int b = (int) Math.round(b1 + (b2 - b1) * ratio);
            sb.append(hexCode(r, g, b)).appendCodePoint(codePoint);
            index++;
            i += length;
        }
        return sb.toString();
    }

    private static boolean isLegacyCode(char value) {
        return "0123456789abcdefklmnor".indexOf(Character.toLowerCase(value)) >= 0;
    }

    private static String applyHex(String input) {
        if (!input.contains("&#")) {
            return input;
        }
        java.util.regex.Matcher matcher = HEX.matcher(input);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String hex = matcher.group(1);
            int r = Integer.parseInt(hex.substring(0, 2), 16);
            int g = Integer.parseInt(hex.substring(2, 4), 16);
            int b = Integer.parseInt(hex.substring(4, 6), 16);
            matcher.appendReplacement(buffer, java.util.regex.Matcher.quoteReplacement(hexCode(r, g, b)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static String hexCode(int r, int g, int b) {
        String hex = String.format("%02X%02X%02X", r, g, b);
        StringBuilder sb = new StringBuilder("\u00a7x");
        for (int i = 0; i < hex.length(); i++) {
            sb.append('\u00a7').append(hex.charAt(i));
        }
        return sb.toString();
    }

    public static List<String> color(List<String> input) {
        List<String> out = new ArrayList<>(input.size());
        for (String line : input) {
            out.add(color(line));
        }
        return out;
    }

    public static String plain(String input) {
        return ChatColor.stripColor(color(input));
    }

    /** Formate un montant en centimes : 123456 -> "1 234,56 $". */
    public static String money(long cents) {
        return moneyD(cents);
    }

    /** Formate un montant en centimes en gardant les decimales uniquement si necessaires. */
    public static String moneyD(long cents) {
        String raw = MONEY.get().format(cents / 100.0D);
        if (raw.endsWith(",00")) {
            raw = raw.substring(0, raw.length() - 3);
        }
        raw = raw.replace('\u202f', ' ').replace('\u00a0', ' ');
        return raw + " $";
    }

    /** Parse un montant saisi par un joueur et retourne des centimes. */
    public static long parseMoney(String input) {
        if (input == null) {
            throw new NumberFormatException("montant vide");
        }
        String cleaned = input.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace("\u202f", "")
                .replace("\u00a0", "").replace("$", "").replace("euros", "").replace("euro", "").replace("€", "");
        if (cleaned.isEmpty()) {
            throw new NumberFormatException("montant vide");
        }
        double multiplier = 1D;
        if (cleaned.endsWith("k")) {
            multiplier = 1_000D;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("m")) {
            multiplier = 1_000_000D;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("b")) {
            multiplier = 1_000_000_000D;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        cleaned = cleaned.replace(',', '.');
        if (cleaned.isEmpty() || cleaned.equals(".")) {
            throw new NumberFormatException("montant invalide");
        }
        double value = Double.parseDouble(cleaned) * multiplier;
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new NumberFormatException("montant invalide");
        }
        return Math.round(value * 100D);
    }

    public static String number(long value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.FRANCE))
                .format(value).replace('\u202f', ' ').replace('\u00a0', ' ');
    }

    /** Duree lisible : 93784000 -> "1j 2h 3m 4s". */
    public static String duration(long millis) {
        if (millis <= 0) {
            return "0s";
        }
        long seconds = millis / 1000L;
        long days = seconds / 86400L;
        seconds %= 86400L;
        long hours = seconds / 3600L;
        seconds %= 3600L;
        long minutes = seconds / 60L;
        seconds %= 60L;
        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append("j ");
        }
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0) {
            sb.append(minutes).append("m ");
        }
        if (seconds > 0 || sb.isEmpty()) {
            sb.append(seconds).append("s");
        }
        return sb.toString().trim();
    }

    /** Parse "1j2h30m", "45m", "2h", "1d" en millisecondes. */
    public static long parseDuration(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("duree vide");
        }
        String s = input.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        long total = 0L;
        StringBuilder number = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                number.append(c);
                continue;
            }
            if (number.isEmpty()) {
                throw new IllegalArgumentException("duree invalide: " + input);
            }
            double value = Double.parseDouble(number.toString());
            number.setLength(0);
            switch (c) {
                case 'j', 'd' -> total += (long) (value * 86_400_000L);
                case 'h' -> total += (long) (value * 3_600_000L);
                case 'm' -> total += (long) (value * 60_000L);
                case 's' -> total += (long) (value * 1_000L);
                default -> throw new IllegalArgumentException("unite inconnue: " + c);
            }
        }
        if (!number.isEmpty()) {
            total += (long) (Double.parseDouble(number.toString()) * 60_000L);
        }
        if (total <= 0L) {
            throw new IllegalArgumentException("duree invalide: " + input);
        }
        return total;
    }

    public static String timeUntil(long epochMillis) {
        long left = epochMillis - System.currentTimeMillis();
        return left <= 0 ? "expire" : duration(left);
    }

    /** Barre de progression : █████░░░░░ */
    public static String bar(double ratio, int length, String filledColor, String emptyColor) {
        double clamped = Math.max(0D, Math.min(1D, ratio));
        int filled = (int) Math.round(clamped * length);
        return color(filledColor) + "|".repeat(filled) + color(emptyColor) + "|".repeat(Math.max(0, length - filled));
    }

    public static String date(long epochMillis) {
        return java.time.Instant.ofEpochMilli(epochMillis)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1).toLowerCase(Locale.ROOT);
    }

    public static String niceMaterial(String material) {
        String[] parts = material.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(capitalize(part)).append(' ');
        }
        return sb.toString().trim();
    }
}
