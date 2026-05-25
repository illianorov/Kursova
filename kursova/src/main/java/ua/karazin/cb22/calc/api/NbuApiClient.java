package ua.karazin.cb22.calc.api;

import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Клієнт до публічного API Національного банку України.
 * Документація: https://bank.gov.ua/ua/open-data/api-dev
 *
 * Залежності {@link HttpClient} та {@link RateParser} інжектуються через конструктор,
 * щоб у тестах можна було підмінити їх через Mockito.
 */
public class NbuApiClient implements RatesProvider {

    private static final String BASE_URL =
            "https://bank.gov.ua/NBUStatService/v1/statdirectory/exchange?json";
    private static final DateTimeFormatter API_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    private final HttpClient httpClient;
    private final RateParser parser;

    public NbuApiClient() {
        this(HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build(),
                new RateParser());
    }

    public NbuApiClient(HttpClient httpClient, RateParser parser) {
        if (httpClient == null) {
            throw new IllegalArgumentException("httpClient must not be null");
        }
        if (parser == null) {
            throw new IllegalArgumentException("parser must not be null");
        }
        this.httpClient = httpClient;
        this.parser = parser;
    }

    @Override
    public List<ExchangeRate> getCurrentRates() throws IOException {
        return fetch(BASE_URL);
    }

    @Override
    public List<ExchangeRate> getRatesForDate(LocalDate date) throws IOException {
        if (date == null) {
            throw new IllegalArgumentException("date must not be null");
        }
        String url = BASE_URL + "&date=" + date.format(API_DATE_FORMAT);
        return fetch(url);
    }

    private List<ExchangeRate> fetch(String url) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status != 200) {
                throw new IOException("NBU API returned HTTP status " + status);
            }
            return parser.parse(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Request was interrupted", e);
        }
    }
}
