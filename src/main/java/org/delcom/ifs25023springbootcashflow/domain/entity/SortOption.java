package org.delcom.ifs25023springbootcashflow.domain.entity;

import java.util.Comparator;

/** Opsi pengurutan transaksi; setiap opsi membawa Comparator. */
public enum SortOption {
    NEWEST_FIRST("Terbaru dulu",
            Comparator.comparing(Transaction::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(Transaction::getId, Comparator.nullsLast(Comparator.reverseOrder()))),
    OLDEST_FIRST("Terlama dulu",
            Comparator.comparing(Transaction::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(Transaction::getId, Comparator.nullsLast(Comparator.naturalOrder()))),
    AMOUNT_DESC("Jumlah terbesar",
            Comparator.comparingLong(Transaction::getAmount).reversed()),
    AMOUNT_ASC("Jumlah terkecil",
            Comparator.comparingLong(Transaction::getAmount)),
    INCOME_FIRST("Pemasukan dulu",
            Comparator.comparing((Transaction t) -> t.getType() != TransactionType.INCOME)
                    .thenComparing(Comparator.comparingLong(Transaction::getAmount).reversed())),
    EXPENSE_FIRST("Pengeluaran dulu",
            Comparator.comparing((Transaction t) -> t.getType() != TransactionType.EXPENSE)
                    .thenComparing(Comparator.comparingLong(Transaction::getAmount).reversed()));

    private final String label;
    private final Comparator<Transaction> comparator;

    SortOption(String label, Comparator<Transaction> comparator) {
        this.label = label;
        this.comparator = comparator;
    }

    public String getLabel() {
        return label;
    }

    public Comparator<Transaction> getComparator() {
        return comparator;
    }
}
