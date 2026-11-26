package org.delcom.ifs25023springbootcashflow.usecase;

import org.delcom.ifs25023springbootcashflow.adapter.ai.InMemoryFinanceAiService;
import org.delcom.ifs25023springbootcashflow.adapter.repository.TransactionRepository;
import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.Transaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25023springbootcashflow.domain.exception.DomainException;
import org.delcom.ifs25023springbootcashflow.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FinanceAiUseCaseTest {

    private static AiGeneratedTransaction item(String description, long amount, TransactionType type) {
        return new AiGeneratedTransaction(description, amount, type);
    }

    private static FinanceAiUseCase useCase(InMemoryFinanceAiService ai, TransactionRepository repo) {
        return new FinanceAiUseCase(ai, repo);
    }

    @Test
    void generateRejectsBadPrompts() {
        FinanceAiUseCase useCase = useCase(new InMemoryFinanceAiService(), new TransactionRepository());
        assertThrows(ValidationException.class, () -> useCase.generateTransactions(null));
        assertThrows(ValidationException.class, () -> useCase.generateTransactions("   "));
        assertThrows(ValidationException.class,
                () -> useCase.generateTransactions("x".repeat(FinanceAiUseCase.MAX_PROMPT_LENGTH + 1)));
    }

    @Test
    void generateTrimsPromptAndReturnsAiResult() throws Exception {
        InMemoryFinanceAiService ai = new InMemoryFinanceAiService();
        List<AiGeneratedTransaction> result = useCase(ai, new TransactionRepository())
                .generateTransactions("  gaji dan makan  ");
        assertEquals("gaji dan makan", ai.getLastPrompt());
        assertEquals(2, result.size());
        assertEquals(
                2, useCase(ai, new TransactionRepository())
                        .generateTransactions("x".repeat(FinanceAiUseCase.MAX_PROMPT_LENGTH)).size());
    }

    @Test
    void generateDropsInvalidItemsAndCapsTheCount() throws Exception {
        InMemoryFinanceAiService ai = new InMemoryFinanceAiService(Arrays.asList(
                null,
                item("tanpa tipe", 10, null),
                item(null, 10, TransactionType.INCOME),
                item("  ", 10, TransactionType.INCOME),
                item("x".repeat(FinanceUseCase.MAX_DESCRIPTION_LENGTH + 1), 10, TransactionType.INCOME),
                item("nol", 0, TransactionType.INCOME),
                item("negatif", -5, TransactionType.EXPENSE),
                item("raksasa", FinanceUseCase.MAX_AMOUNT + 1, TransactionType.EXPENSE),
                item("sah", 10, TransactionType.INCOME)));
        List<AiGeneratedTransaction> result = useCase(ai, new TransactionRepository()).generateTransactions("x");
        assertEquals(List.of(item("sah", 10, TransactionType.INCOME)), result);

        List<AiGeneratedTransaction> many = new ArrayList<>();
        for (int i = 1; i <= FinanceAiUseCase.MAX_GENERATED + 5; i++) {
            many.add(item("t" + i, i, TransactionType.EXPENSE));
        }
        assertEquals(FinanceAiUseCase.MAX_GENERATED,
                useCase(new InMemoryFinanceAiService(many), new TransactionRepository())
                        .generateTransactions("x").size());
    }

    @Test
    void generateFailsWhenNothingIsValid() {
        FinanceAiUseCase empty = useCase(new InMemoryFinanceAiService(List.of()), new TransactionRepository());
        assertThrows(ValidationException.class, () -> empty.generateTransactions("x"));
        FinanceAiUseCase allBad = useCase(
                new InMemoryFinanceAiService(List.of(item("nol", 0, TransactionType.INCOME))), new TransactionRepository());
        assertThrows(ValidationException.class, () -> allBad.generateTransactions("x"));
    }

    @Test
    void generatePropagatesPortFailure() {
        FinanceAiUseCase failing = new FinanceAiUseCase(prompt -> {
            throw new DomainException("AI mati");
        }, new TransactionRepository());
        assertEquals("AI mati", assertThrows(DomainException.class, () -> failing.generateTransactions("x")).getMessage());
    }

    @Test
    void saveStoresAllItemsForTheUser() throws Exception {
        TransactionRepository repo = new TransactionRepository();
        FinanceAiUseCase useCase = useCase(new InMemoryFinanceAiService(), repo);
        List<Transaction> saved = useCase.saveGeneratedTransactions(7, List.of(
                item("  Gaji ", 5_000_000, TransactionType.INCOME),
                item("Makan", 25_000, TransactionType.EXPENSE)));
        assertEquals(2, saved.size());
        assertEquals("Gaji", saved.get(0).getDescription());
        assertEquals(7, saved.get(0).getUserId());
        assertNull(saved.get(0).getProofPath());
        assertEquals(2, repo.findByUserId(7).size());
        assertEquals(4_975_000, new FinanceUseCase(repo).getBalance(7));
    }

    @Test
    void saveIsAllOrNothing() {
        TransactionRepository repo = new TransactionRepository();
        FinanceAiUseCase useCase = useCase(new InMemoryFinanceAiService(), repo);
        assertThrows(ValidationException.class, () -> useCase.saveGeneratedTransactions(1, null));
        assertThrows(ValidationException.class, () -> useCase.saveGeneratedTransactions(1, List.of()));
        assertThrows(ValidationException.class, () -> useCase.saveGeneratedTransactions(1,
                List.of(item("ok", 10, TransactionType.INCOME), item("nol", 0, TransactionType.INCOME))));
        assertEquals(0, repo.findByUserId(1).size());
    }
}
