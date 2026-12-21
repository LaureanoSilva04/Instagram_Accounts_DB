package com.lau.igaccounts.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Convierte el texto devuelto por el OCR en nombres de usuario válidos.
 *
 * <p>Los usuarios de Instagram tienen entre 1 y 30 caracteres y solo usan letras,
 * números, punto y guion bajo. Por defecto se exigen al menos 3 caracteres y una
 * letra para descartar ruido de la interfaz (contadores, botones, etc.).</p>
 */
public final class UsernameParser {

    private static final Set<String> STOPWORDS = Set.of(
            "follow", "following", "followers", "seguir", "siguiendo", "seguidores",
            "suggested", "sugeridos", "sugeridas", "for", "you", "para", "ti",
            "threads", "instagram", "see", "all", "ver", "todo", "todos",
            "home", "search", "explore", "reels", "notifications", "profile",
            "more", "close", "cancel", "share", "compartir", "message", "mensaje"
    );

    private static final String LEADING_NOISE = "@\"'([{";
    private static final String TRAILING_NOISE = ".,;:!?)]}\"'";

    private final Pattern validPattern;

    public UsernameParser(int minLength, int maxLength) {
        this.validPattern = Pattern.compile("[a-z0-9._]{%d,%d}".formatted(minLength, maxLength));
    }

    /**
     * Extrae usuarios de un bloque de texto. Devuelve como máximo un usuario por
     * línea, que suele ser el primero de la fila en una lista de seguidores.
     */
    public List<Account> parse(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        LinkedHashSet<Account> found = new LinkedHashSet<>();
        for (String line : text.split("\\R")) {
            Account account = parseLine(line);
            if (account != null) {
                found.add(account);
            }
        }
        return new ArrayList<>(found);
    }

    /** Extrae el primer usuario válido de una línea (por ejemplo, una fila del OCR). */
    public Account parseLine(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        for (String token : line.strip().split("\\s+")) {
            Account account = parseToken(token);
            if (account != null) {
                return account;
            }
        }
        return null;
    }

    private Account parseToken(String raw) {
        String token = raw.strip();
        while (!token.isEmpty() && LEADING_NOISE.indexOf(token.charAt(0)) >= 0) {
            token = token.substring(1);
        }
        while (!token.isEmpty() && TRAILING_NOISE.indexOf(token.charAt(token.length() - 1)) >= 0) {
            token = token.substring(0, token.length() - 1);
        }
        if (token.isEmpty()) {
            return null;
        }

        String lower = token.toLowerCase(Locale.ROOT);
        if (STOPWORDS.contains(lower) || !validPattern.matcher(lower).matches()) {
            return null;
        }
        boolean hasLetter = lower.chars().anyMatch(Character::isLetter);
        return hasLetter ? new Account(lower) : null;
    }
}
