package com.lau.igaccounts.compare;

import com.lau.igaccounts.domain.Account;

import java.util.List;

/** Resultado de comparar dos snapshots: cuentas nuevas, eliminadas y permanentes. */
public record DiffResult(List<Account> added, List<Account> removed, List<Account> unchanged) {

    public int addedCount() {
        return added.size();
    }

    public int removedCount() {
        return removed.size();
    }

    public int unchangedCount() {
        return unchanged.size();
    }

    public String render() {
        StringBuilder sb = new StringBuilder();
        sb.append("Altas: ").append(addedCount())
                .append(" | Bajas: ").append(removedCount())
                .append(" | Sin cambios: ").append(unchangedCount())
                .append('\n');

        sb.append("\nNUEVAS (").append(addedCount()).append("):\n");
        appendAccounts(sb, added, "+");

        sb.append("\nELIMINADAS (").append(removedCount()).append("):\n");
        appendAccounts(sb, removed, "-");

        return sb.toString();
    }

    private static void appendAccounts(StringBuilder sb, List<Account> accounts, String sign) {
        if (accounts.isEmpty()) {
            sb.append("  (ninguna)\n");
        } else {
            accounts.forEach(a -> sb.append("  ").append(sign).append(' ').append(a).append('\n'));
        }
    }
}
