package com.lau.igaccounts.domain;

import java.util.Locale;
import java.util.Objects;

/** Nombre de usuario canónico: sin @, en minúsculas y sin espacios. */
public record Account(String username) implements Comparable<Account> {

    public Account {
        Objects.requireNonNull(username, "username");
        String cleaned = username.strip().replaceFirst("^@+", "");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Nombre de usuario vacío");
        }
        username = cleaned.toLowerCase(Locale.ROOT);
    }

    @Override
    public int compareTo(Account other) {
        return username.compareTo(other.username);
    }

    @Override
    public String toString() {
        return username;
    }
}
