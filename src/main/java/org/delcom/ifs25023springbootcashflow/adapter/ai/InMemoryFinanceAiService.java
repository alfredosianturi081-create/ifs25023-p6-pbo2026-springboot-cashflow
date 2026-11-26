package org.delcom.ifs25023springbootcashflow.adapter.ai;

import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25023springbootcashflow.domain.repository.IFinanceAiService;

import java.util.ArrayList;
import java.util.List;

/** Stub AI deterministik untuk unit test (tanpa jaringan). */
public class InMemoryFinanceAiService implements IFinanceAiService {
    private final List<AiGeneratedTransaction> fixedResult;
    private String lastPrompt;

    public InMemoryFinanceAiService() {
        this(List.of(
                new AiGeneratedTransaction("Gaji bulanan", 5_000_000, TransactionType.INCOME),
                new AiGeneratedTransaction("Makan siang", 25_000, TransactionType.EXPENSE)));
    }

    public InMemoryFinanceAiService(List<AiGeneratedTransaction> fixedResult) {
        this.fixedResult = new ArrayList<>(fixedResult);
    }

    @Override
    public List<AiGeneratedTransaction> generateTransactions(String prompt) {
        this.lastPrompt = prompt;
        return fixedResult;
    }

    public String getLastPrompt() {
        return lastPrompt;
    }
}
