package org.delcom.ifs25023springbootcashflow.domain.entity;

/** Hasil generasi AI sebelum disimpan ke database: keterangan, jumlah (rupiah), dan tipe. */
public record AiGeneratedTransaction(String description, long amount, TransactionType type) {
}
