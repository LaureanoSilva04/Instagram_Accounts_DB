package com.lau.igaccounts.storage;

import com.lau.igaccounts.domain.Account;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class AccountRepositoryTest {

    @TempDir
    Path dir;

    private final AccountRepository repository = new AccountRepository();

    @Test
    void escribeOrdenadoConLfYNormalizaAlLeer() throws IOException {
        Path file = dir.resolve("sub/cuentas.txt");
        repository.write(file, List.of(new Account("@Zeta"), new Account("alpha"), new Account("Beta")));

        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertEquals("alpha\nbeta\nzeta\n", content);

        Set<Account> read = repository.read(file);
        assertEquals(List.of(new Account("alpha"), new Account("Beta"), new Account("zeta")),
                List.copyOf(read));
    }

    @Test
    void ignoraComentariosYLineasVaciasAlLeer() throws IOException {
        Path file = dir.resolve("cuentas.txt");
        Files.writeString(file, "# fecha 2026-12-20\nlau\n\n  @Ana  \n", StandardCharsets.UTF_8);

        assertEquals(Set.of(new Account("lau"), new Account("ana")), repository.read(file));
    }

    @Test
    void noSobrescribeUnSnapshotExistente() throws IOException {
        Path first = repository.saveSnapshot(dir, Set.of(new Account("lau")), "2026-12-20_10-00-00");
        Path second = repository.saveSnapshot(dir, Set.of(new Account("ana")), "2026-12-20_10-00-00");

        assertNotEquals(first, second);
        assertEquals(2, repository.listSnapshots(dir).size());
    }
}
