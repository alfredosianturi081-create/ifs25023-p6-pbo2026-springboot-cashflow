package org.delcom.ifs25023springbootcashflow.usecase;

import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.Transaction;
import org.delcom.ifs25023springbootcashflow.domain.exception.DomainException;
import org.delcom.ifs25023springbootcashflow.domain.exception.ValidationException;
import org.delcom.ifs25023springbootcashflow.domain.repository.IFinanceAiService;
import org.delcom.ifs25023springbootcashflow.domain.repository.ITransactionRepository;

import java.util.ArrayList;
import java.util.List;

/** Proses bisnis AI: generate transaksi dari prompt, lalu simpan hasil yang sudah di-preview. */
public class FinanceAiUseCase {
    static final int MAX_PROMPT_LENGTH = 2000;
    static final int MAX_GENERATED = 20;

    private final IFinanceAiService aiService;
    private final ITransactionRepository transactionRepository;

    public FinanceAiUseCase(IFinanceAiService aiService, ITransactionRepository transactionRepository) {
        this.aiService = aiService;
        this.transactionRepository = transactionRepository;
    }

    /** Meminta AI membuat transaksi. Item tidak valid dibuang; bila tidak ada yang valid, gagal. */
    public List<AiGeneratedTransaction> generateTransactions(String prompt) throws DomainException {
        String clean = prompt == null ? "" : prompt.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("Prompt tidak boleh kosong");
        }
        if (clean.length() > MAX_PROMPT_LENGTH) {
            throw new ValidationException("Prompt maksimal " + MAX_PROMPT_LENGTH + " karakter");
        }
        List<AiGeneratedTransaction> result = new ArrayList<>();
        for (AiGeneratedTransaction item : aiService.generateTransactions(clean)) {
            if (isValid(item) && result.size() < MAX_GENERATED) {
                result.add(item);
            }
        }
        if (result.isEmpty()) {
            throw new ValidationException("AI tidak menghasilkan transaksi yang valid. Coba perjelas prompt kamu");
        }
        return result;
    }

    /** Menyimpan seluruh hasil AI milik pengguna (semua-atau-tidak-sama-sekali). */
    public List<Transaction> saveGeneratedTransactions(int userId, List<AiGeneratedTransaction> items)
            throws ValidationException {
        if (items == null || items.isEmpty()) {
            throw new ValidationException("Tidak ada transaksi AI untuk disimpan");
        }
        for (AiGeneratedTransaction item : items) {
            if (!isValid(item)) {
                throw new ValidationException("Ada transaksi AI yang tidak valid");
            }
        }
        List<Transaction> saved = new ArrayList<>();
        for (AiGeneratedTransaction item : items) {
            saved.add(transactionRepository.save(userId, item.description().trim(), item.amount(), item.type(), null));
        }
        return saved;
    }

    private static boolean isValid(AiGeneratedTransaction item) {
        return item != null
                && item.type() != null
                && item.description() != null
                && !item.description().isBlank()
                && item.description().trim().length() <= FinanceUseCase.MAX_DESCRIPTION_LENGTH
                && item.amount() > 0
                && item.amount() <= FinanceUseCase.MAX_AMOUNT;
    }
}
