package com.lau.igaccounts.storage;

import com.lau.igaccounts.domain.Account;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Lectura y escritura del formato canónico: un usuario por línea, ordenado y UTF-8. */
public final class AccountRepository {

    public static final String CURRENT_FILE = "cuentas_actual.txt";
    private static final String SNAPSHOT_PREFIX = "cuentas_";

    public Set<Account> read(Path file) throws IOException {
        if (!Files.exists(file)) {
            return new TreeSet<>();
        }
        Set<Account> accounts = new TreeSet<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String value = line.strip();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            accounts.add(new Account(value));
        }
        return accounts;
    }

    /** Escribe el archivo con saltos LF explícitos y devuelve la ruta escrita. */
    public Path write(Path file, Collection<Account> accounts) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String content = new TreeSet<>(accounts).stream()
                .map(Account::username)
                .reduce((a, b) -> a + "\n" + b)
                .map(s -> s + "\n")
                .orElse("");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    /** Guarda el snapshot con fecha. Nunca sobrescribe uno existente. */
    public Path saveSnapshot(Path dir, Collection<Account> accounts, String stamp) throws IOException {
        Files.createDirectories(dir);
        Path file = dir.resolve(SNAPSHOT_PREFIX + stamp + ".txt");
        int suffix = 2;
        while (Files.exists(file)) {
            file = dir.resolve(SNAPSHOT_PREFIX + stamp + "-" + suffix + ".txt");
            suffix++;
        }
        return write(file, accounts);
    }

    /** Snapshots ordenados de antiguo a reciente. */
    public List<Path> listSnapshots(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().startsWith(SNAPSHOT_PREFIX))
                    .filter(p -> p.getFileName().toString().endsWith(".txt"))
                    .filter(p -> !p.getFileName().toString().equals(CURRENT_FILE))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }
    }
}
