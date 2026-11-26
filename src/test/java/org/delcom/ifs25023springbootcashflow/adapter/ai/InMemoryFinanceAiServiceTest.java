package org.delcom.ifs25023springbootcashflow.adapter.ai;

import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.TransactionType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InMemoryFinanceAiServiceTest {

    @Test
    void defaultStubIsDeterministicAndRemembersPrompt() {
        InMemoryFinanceAiService service = new InMemoryFinanceAiService();
        assertNull(service.getLastPrompt());
        List<AiGeneratedTransaction> result = service.generateTransactions("apa saja");
        assertEquals("apa saja", service.getLastPrompt());
        assertEquals(2, result.size());
        assertEquals(new AiGeneratedTransaction("Gaji bulanan", 5_000_000, TransactionType.INCOME), result.get(0));
        assertEquals(TransactionType.EXPENSE, result.get(1).type());
        assertEquals("Makan siang", result.get(1).description());
        assertEquals(25_000, result.get(1).amount());
        assertEquals(result, service.generateTransactions("lain"));
    }

    @Test
    void customResultIsReturnedAsGiven() {
        InMemoryFinanceAiService service = new InMemoryFinanceAiService(Arrays.asList(null, null));
        assertEquals(2, service.generateTransactions("x").size());
    }
}
