package com.lau.igaccounts.compare;

import com.lau.igaccounts.domain.Account;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountComparatorTest {

    private final AccountComparator comparator = new AccountComparator();

    @Test
    void separaAltasBajasYSinCambios() {
        Set<Account> previous = Set.of(new Account("lau"), new Account("ana"), new Account("viejo"));
        Set<Account> current = Set.of(new Account("@LAU"), new Account("nuevo"), new Account("ana"));

        DiffResult diff = comparator.compare(previous, current);

        assertEquals(List.of(new Account("nuevo")), diff.added());
        assertEquals(List.of(new Account("viejo")), diff.removed());
        assertEquals(List.of(new Account("ana"), new Account("lau")), diff.unchanged());
        assertEquals(1, diff.addedCount());
        assertEquals(1, diff.removedCount());
        assertEquals(2, diff.unchangedCount());
    }

    @Test
    void conjuntosVacios() {
        DiffResult diff = comparator.compare(Set.of(), Set.of());

        assertEquals(0, diff.addedCount() + diff.removedCount() + diff.unchangedCount());
    }
}
