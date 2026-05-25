package ua.karazin.cb22.calc.service;

import ua.karazin.cb22.calc.api.RatesProvider;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Сервіс роботи з курсами валют. Кешує результат на {@link #CACHE_TTL} хвилин
 * та додає до списку курсів синтетичну UAH з курсом 1.0 (НБУ не повертає UAH).
 */
public class ExchangeRateService {

    private static final String UAH_CODE = "UAH";
    private static final String UAH_NAME = "Гривня";
    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    /**
     * Список валют, які закріплені вгорі списку у визначеному порядку.
     * Решта валют сортується за алфавітом і йде після них.
     */
    public static final List<String> PINNED_CURRENCIES = List.of(
            "UAH", "USD", "EUR", "GBP", "CHF", "JPY", "CNY", "PLN"
    );

    private final RatesProvider provider;
    private List<ExchangeRate> cachedRates;
    private LocalDateTime cacheTimestamp;

    public ExchangeRateService(RatesProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("provider must not be null");
        }
        this.provider = provider;
    }

    /**
     * Повертає поточні курси (з кешу або після свіжого запиту).
     */
    public List<ExchangeRate> getRates() throws IOException {
        if (cachedRates == null || isCacheStale()) {
            refresh();
        }
        return cachedRates;
    }

    /**
     * Повертає курси, відсортовані за популярністю:
     * спочатку валюти зі списку {@link #PINNED_CURRENCIES} у заданому порядку,
     * далі -- решта валют за алфавітом коду.
     */
    public List<ExchangeRate> getRatesSortedByPopularity() throws IOException {
        return getRates().stream()
                .sorted(Comparator.comparingInt(this::priorityOf)
                        .thenComparing(ExchangeRate::getCurrencyCode))
                .toList();
    }

    private int priorityOf(ExchangeRate rate) {
        int idx = PINNED_CURRENCIES.indexOf(rate.getCurrencyCode());
        return idx == -1 ? Integer.MAX_VALUE : idx;
    }

    /**
     * Примусово оновлює кеш.
     */
    public void refresh() throws IOException {
        List<ExchangeRate> fetched = provider.getCurrentRates();
        List<ExchangeRate> withUah = new ArrayList<>(fetched.size() + 1);
        LocalDate date = fetched.isEmpty() ? LocalDate.now() : fetched.get(0).getDate();
        withUah.add(new ExchangeRate(UAH_CODE, UAH_NAME, BigDecimal.ONE, date));
        withUah.addAll(fetched);
        this.cachedRates = List.copyOf(withUah);
        this.cacheTimestamp = LocalDateTime.now();
    }

    /**
     * Шукає курс за кодом валюти (без урахування регістру).
     */
    public Optional<ExchangeRate> findRate(String currencyCode) throws IOException {
        if (currencyCode == null || currencyCode.isBlank()) {
            return Optional.empty();
        }
        return getRates().stream()
                .filter(r -> r.getCurrencyCode().equalsIgnoreCase(currencyCode.trim()))
                .findFirst();
    }

    public boolean isCached() {
        return cachedRates != null && !isCacheStale();
    }

    private boolean isCacheStale() {
        if (cacheTimestamp == null) {
            return true;
        }
        return Duration.between(cacheTimestamp, LocalDateTime.now()).compareTo(CACHE_TTL) > 0;
    }
}
