package org.delcom.ifs25023springbootcashflow.adapter.ai;

import org.delcom.ifs25023springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25023springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25023springbootcashflow.domain.exception.DomainException;
import org.delcom.ifs25023springbootcashflow.domain.exception.ValidationException;
import org.delcom.ifs25023springbootcashflow.domain.repository.IFinanceAiService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adapter HTTP ke API OpenAI-compatible ({@code POST {endpoint}/chat/completions}).
 * Konfigurasi dari OPENAI_ENDPOINT, OPENAI_KEY, OPENAI_MODEL.
 */
public class OpenAiFinanceService implements IFinanceAiService {
    static final String SYSTEM_PROMPT = "Kamu asisten pencatat keuangan pribadi. Ubah catatan pengguna menjadi "
            + "daftar transaksi. Balas HANYA dengan JSON array tanpa teks lain, tiap elemen berbentuk "
            + "{\"description\": string, \"amount\": bilangan bulat rupiah > 0, \"type\": \"INCOME\" atau \"EXPENSE\"}. "
            + "INCOME untuk pemasukan, EXPENSE untuk pengeluaran. Jangan menambah transaksi yang tidak disebut pengguna.";

    private final String endpoint;
    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;
    private final Duration requestTimeout;

    public OpenAiFinanceService(String endpoint, String apiKey, String model) {
        this(endpoint, apiKey, model,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), Duration.ofSeconds(60));
    }

    OpenAiFinanceService(String endpoint, String apiKey, String model, HttpClient httpClient, Duration requestTimeout) {
        this.endpoint = endpoint == null ? "" : endpoint.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.httpClient = httpClient;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public List<AiGeneratedTransaction> generateTransactions(String prompt) throws DomainException {
        if (endpoint.isEmpty() || apiKey.isEmpty() || model.isEmpty()) {
            throw new ValidationException("Konfigurasi AI belum lengkap (isi OPENAI_ENDPOINT, OPENAI_KEY, OPENAI_MODEL)");
        }
        String content = extractContent(send(buildRequestBody(prompt)));
        return parseTransactions(content);
    }

    String buildRequestBody(String prompt) {
        return "{\"model\":" + Json.quote(model)
                + ",\"temperature\":0.2"
                + ",\"messages\":[{\"role\":\"system\",\"content\":" + Json.quote(SYSTEM_PROMPT) + "}"
                + ",{\"role\":\"user\",\"content\":" + Json.quote(prompt) + "}]}";
    }

    String completionsUrl() {
        String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        return base + "/chat/completions";
    }

    private String send(String body) throws DomainException {
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(completionsUrl()))
                    .timeout(requestTimeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException | IllegalArgumentException ex) {
            throw new DomainException("Layanan AI tidak dapat dihubungi: " + ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DomainException("Permintaan ke layanan AI dibatalkan");
        }
        if (response.statusCode() / 100 != 2) {
            throw new DomainException("Layanan AI menolak permintaan (HTTP " + response.statusCode() + ")");
        }
        return response.body();
    }

    /** Mengambil choices[0].message.content dari respons chat completions. */
    static String extractContent(String responseBody) throws DomainException {
        try {
            Object root = Json.parse(responseBody);
            Object choices = ((Map<?, ?>) root).get("choices");
            Object first = ((List<?>) choices).get(0);
            Object message = ((Map<?, ?>) first).get("message");
            return (String) ((Map<?, ?>) message).get("content");
        } catch (RuntimeException ex) {
            throw new DomainException("Respons layanan AI tidak dikenali");
        }
    }

    /** Mengambil JSON array dari teks (boleh dibungkus code fence / kalimat) lalu memetakan ke transaksi. */
    static List<AiGeneratedTransaction> parseTransactions(String content) throws DomainException {
        int start = content == null ? -1 : content.indexOf('[');
        int end = content == null ? -1 : content.lastIndexOf(']');
        if (start < 0 || end < start) {
            throw new DomainException("AI tidak mengembalikan daftar transaksi");
        }
        List<?> raw;
        try {
            raw = (List<?>) Json.parse(content.substring(start, end + 1));
        } catch (RuntimeException ex) {
            throw new DomainException("Format jawaban AI tidak valid");
        }
        List<AiGeneratedTransaction> result = new ArrayList<>();
        for (Object element : raw) {
            AiGeneratedTransaction item = toTransaction(element);
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    private static AiGeneratedTransaction toTransaction(Object element) {
        if (!(element instanceof Map<?, ?> map)) {
            return null;
        }
        Object description = map.get("description");
        TransactionType type = parseType(map.get("type"));
        Long amount = parseAmount(map.get("amount"));
        if (!(description instanceof String text) || type == null || amount == null) {
            return null;
        }
        return new AiGeneratedTransaction(text.trim(), amount, type);
    }

    private static TransactionType parseType(Object value) {
        String text = value instanceof String s ? s.trim().toUpperCase(Locale.ROOT) : "";
        return switch (text) {
            case "INCOME", "PEMASUKAN" -> TransactionType.INCOME;
            case "EXPENSE", "PENGELUARAN" -> TransactionType.EXPENSE;
            default -> null;
        };
    }

    /** Menerima angka JSON atau teks seperti "Rp 50.000" (hanya digit yang diambil). */
    private static Long parseAmount(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        String digits = value instanceof String s ? s.replaceAll("[^0-9]", "") : "";
        if (digits.isEmpty() || digits.length() > 18) {
            return null;
        }
        return Long.parseLong(digits);
    }
}
