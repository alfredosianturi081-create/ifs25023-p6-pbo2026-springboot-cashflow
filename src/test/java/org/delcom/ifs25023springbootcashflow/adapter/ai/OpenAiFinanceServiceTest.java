package org.delcom.ifs25023springbootcashflow.adapter.ai;

import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25023springbootcashflow.domain.exception.DomainException;
import org.delcom.ifs25023springbootcashflow.domain.exception.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mock HTTP lokal (HttpServer JDK): tidak pernah memanggil server AI sungguhan. */
class OpenAiFinanceServiceTest {

    private HttpServer server;
    private String baseUrl;
    private volatile int status;
    private volatile String responseBody;
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private final AtomicReference<String> requestAuth = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        status = 200;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            requestAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private static String chat(String content) {
        return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":" + Json.quote(content) + "}}]}";
    }

    @Test
    void generatesTransactionsFromChatCompletion() throws Exception {
        responseBody = chat("Tentu! Ini hasilnya:\n```json\n[\n"
                + "{\"description\":\" Gaji \",\"amount\":5000000,\"type\":\"INCOME\"},\n"
                + "{\"description\":\"Makan\",\"amount\":\"Rp 25.000\",\"type\":\"expense\"},\n"
                + "{\"description\":\"Bonus\",\"amount\":100.9,\"type\":\"Pemasukan\"},\n"
                + "{\"description\":\"Listrik\",\"amount\":350000,\"type\":\"pengeluaran\"},\n"
                + "\"bukan objek\",\n"
                + "{\"amount\":1,\"type\":\"INCOME\"},\n"
                + "{\"description\":7,\"amount\":1,\"type\":\"INCOME\"},\n"
                + "{\"description\":\"tipe salah\",\"amount\":1,\"type\":\"LAIN\"},\n"
                + "{\"description\":\"tipe angka\",\"amount\":1,\"type\":3},\n"
                + "{\"description\":\"tanpa jumlah\",\"type\":\"INCOME\"},\n"
                + "{\"description\":\"jumlah huruf\",\"amount\":\"abc\",\"type\":\"INCOME\"},\n"
                + "{\"description\":\"jumlah raksasa\",\"amount\":\"99999999999999999999\",\"type\":\"INCOME\"}\n"
                + "]\n```");
        OpenAiFinanceService service = new OpenAiFinanceService(baseUrl + "/", " rahasia ", " model-x ");

        List<AiGeneratedTransaction> result = service.generateTransactions("gaji 5 juta, makan 25 ribu \"ok\"");

        assertEquals(List.of(
                new AiGeneratedTransaction("Gaji", 5_000_000, TransactionType.INCOME),
                new AiGeneratedTransaction("Makan", 25_000, TransactionType.EXPENSE),
                new AiGeneratedTransaction("Bonus", 100, TransactionType.INCOME),
                new AiGeneratedTransaction("Listrik", 350_000, TransactionType.EXPENSE)), result);
        assertEquals("/v1/chat/completions", requestPath.get());
        assertEquals("Bearer rahasia", requestAuth.get());
        assertTrue(requestBody.get().contains("\"model\":\"model-x\""));
        assertTrue(requestBody.get().contains("gaji 5 juta, makan 25 ribu \\\"ok\\\""));
    }

    @Test
    void failsWhenConfigurationIsIncomplete() {
        assertThrows(ValidationException.class, () -> new OpenAiFinanceService(null, null, null).generateTransactions("x"));
        assertThrows(ValidationException.class, () -> new OpenAiFinanceService(" ", "k", "m").generateTransactions("x"));
        assertThrows(ValidationException.class, () -> new OpenAiFinanceService(baseUrl, "", "m").generateTransactions("x"));
        assertThrows(ValidationException.class, () -> new OpenAiFinanceService(baseUrl, "k", " ").generateTransactions("x"));
    }

    @Test
    void failsOnHttpErrorStatus() {
        status = 500;
        responseBody = "{}";
        DomainException ex = assertThrows(DomainException.class,
                () -> new OpenAiFinanceService(baseUrl, "k", "m").generateTransactions("x"));
        assertTrue(ex.getMessage().contains("500"));
    }

    @Test
    void failsWhenServerUnreachableOrUrlInvalid() {
        DomainException unreachable = assertThrows(DomainException.class,
                () -> new OpenAiFinanceService("http://127.0.0.1:1/v1", "k", "m").generateTransactions("x"));
        assertTrue(unreachable.getMessage().contains("tidak dapat dihubungi"));
        assertThrows(DomainException.class,
                () -> new OpenAiFinanceService("ht!tp://bad host", "k", "m").generateTransactions("x"));
    }

    @Test
    void failsWhenThreadIsInterrupted() {
        responseBody = chat("[]");
        Thread.currentThread().interrupt();
        try {
            DomainException ex = assertThrows(DomainException.class,
                    () -> new OpenAiFinanceService(baseUrl, "k", "m").generateTransactions("x"));
            assertTrue(ex.getMessage().contains("dibatalkan"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void failsOnUnrecognizedResponses() {
        OpenAiFinanceService service = new OpenAiFinanceService(baseUrl, "k", "m");
        for (String body : new String[]{"bukan json", "{}", "[]", "{\"choices\":[]}", "{\"choices\":[{}]}",
                "{\"choices\":[{\"message\":{\"content\":5}}]}"}) {
            responseBody = body;
            assertThrows(DomainException.class, () -> service.generateTransactions("x"), body);
        }
    }

    @Test
    void failsWhenAnswerHasNoValidArray() {
        OpenAiFinanceService service = new OpenAiFinanceService(baseUrl, "k", "m");
        for (String content : new String[]{"tidak ada larik", "] terbalik [", "[oops]", "[1] dan [2]"}) {
            responseBody = chat(content);
            assertThrows(DomainException.class, () -> service.generateTransactions("x"), content);
        }
        responseBody = "{\"choices\":[{\"message\":{\"content\":null}}]}";
        assertThrows(DomainException.class, () -> service.generateTransactions("x"));
    }

    @Test
    void buildsUrlAndRequestBody() {
        assertEquals("https://delcom.org/api/v1/chat/completions",
                new OpenAiFinanceService("https://delcom.org/api/v1", "k", "m").completionsUrl());
        assertEquals("https://delcom.org/api/v1/chat/completions",
                new OpenAiFinanceService("https://delcom.org/api/v1/", "k", "m").completionsUrl());
        String body = new OpenAiFinanceService("e", "k", "gpt").buildRequestBody("halo");
        assertTrue(body.startsWith("{\"model\":\"gpt\""));
        assertTrue(body.contains("\"role\":\"user\",\"content\":\"halo\""));
    }
}
