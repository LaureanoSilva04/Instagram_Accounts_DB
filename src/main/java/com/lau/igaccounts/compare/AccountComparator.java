package com.lau.igaccounts.compare;

import com.lau.igaccounts.domain.Account;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Compara dos conjuntos de cuentas ignorando orden, mayúsculas y duplicados. */
public final class AccountComparator {

    public DiffResult compare(Set<Account> previous, Set<Account> current) {
        TreeSet<Account> prev = new TreeSet<>(previous);
        TreeSet<Account> curr = new TreeSet<>(current);

        List<Account> added = curr.stream().filter(a -> !prev.contains(a)).toList();
        List<Account> removed = prev.stream().filter(a -> !curr.contains(a)).toList();
        List<Account> unchanged = curr.stream().filter(prev::contains).toList();

        return new DiffResult(added, removed, unchanged);
    }
}
