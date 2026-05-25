package ua.karazin.cb22.calc.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Парсер JSON-відповіді НБУ. Не виконує мережевих запитів.
 * Очікуваний формат:
 * <pre>
 * [{"r030":840,"txt":"Долар США","rate":41.5,"cc":"USD","exchangedate":"20.05.2026"}]
 * </pre>
 */
public class RateParser {

    private static final DateTimeFormatter NBU_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ObjectMapper mapper = new ObjectMapper();

    public List<ExchangeRate> parse(String json) throws IOException {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("JSON payload must not be empty");
        }
        JsonNode root;
        try {
            root = mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IOException("Failed to parse JSON: " + e.getMessage(), e);
        }
        if (!root.isArray()) {
            throw new IllegalArgumentException("Expected JSON array at root, got "
                    + root.getNodeType());
        }
        List<ExchangeRate> result = new ArrayList<>();
        for (JsonNode node : root) {
            ExchangeRate rate = parseEntry(node);
            if (rate != null) {
                result.add(rate);
            }
        }
        return result;
    }

    private ExchangeRate parseEntry(JsonNode node) {
        String code = node.path("cc").asText("");
        String name = node.path("txt").asText("");
        String rateStr = node.path("rate").asText("");
        String dateStr = node.path("exchangedate").asText("");
        if (code.isBlank() || rateStr.isBlank() || dateStr.isBlank()) {
            return null;
        }
        try {
            BigDecimal rate = new BigDecimal(rateStr);
            LocalDate date = LocalDate.parse(dateStr, NBU_DATE_FORMAT);
            return new ExchangeRate(code, name, rate, date);
        } catch (DateTimeParseException | IllegalArgumentException e) {
            // IllegalArgumentException ловить також NumberFormatException
            // (новий BigDecimal з невалідного рядка) та помилки конструктора ExchangeRate
            return null;
        }
    }
}
