package org.delcom.ifs25023springbootcashflow.domain.entity;

/** Filter tipe transaksi pada daftar: semua, hanya pemasukan, atau hanya pengeluaran. */
public enum TransactionTypeFilter {
    ALL("Semua tipe"),
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran");

    private final String label;

    TransactionTypeFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** true bila transaksi lolos filter ini. */
    public boolean matches(Transaction transaction) {
        return this == ALL || transaction.getType().name().equals(name());
    }
}
