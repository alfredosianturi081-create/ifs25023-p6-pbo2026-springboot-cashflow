package org.delcom.ifs25023springbootcashflow.domain.repository;

import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.exception.DomainException;

import java.util.List;

/** Port layanan AI: mengubah catatan keuangan bebas (teks) menjadi daftar transaksi. */
public interface IFinanceAiService {

    List<AiGeneratedTransaction> generateTransactions(String prompt) throws DomainException;
}
