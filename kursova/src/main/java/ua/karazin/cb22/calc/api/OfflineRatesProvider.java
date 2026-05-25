package ua.karazin.cb22.calc.api;

import ua.karazin.cb22.calc.model.ExchangeRate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Резервний (offline) джерело курсів із захардкодженими значеннями.
 * Використовується як fallback, якщо API НБУ недоступний
 * (немає мережі, заблоковано firewall'ом, тощо).
 *
 * Курси -- приблизні, на травень 2026.
 * UAH у списку немає, її додає {@link ua.karazin.cb22.calc.service.ExchangeRateService}.
 */
public class OfflineRatesProvider implements RatesProvider {

    /**
     * Зафіксований набір курсів. Кожен курс -- скільки гривень за 1 одиницю валюти.
     */
    private static final List<RateData> HARDCODED = List.of(
            new RateData("USD", "Долар США",          "42.00"),
            new RateData("EUR", "Євро",               "46.50"),
            new RateData("GBP", "Фунт стерлінгів",    "54.00"),
            new RateData("CHF", "Швейцарський франк", "48.00"),
            new RateData("PLN", "Польський злотий",   "10.50"),
            new RateData("CZK", "Чеська крона",       "1.8500"),
            new RateData("CNY", "Юань Женьміньбі",    "5.7500"),
            new RateData("JPY", "Японська єна",       "0.2750")
    );

    @Override
    public List<ExchangeRate> getCurrentRates() {
        return buildRates(LocalDate.now());
    }

    @Override
    public List<ExchangeRate> getRatesForDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("date must not be null");
        }
        // Offline-провайдер не має історичних даних,
        // повертає поточні курси з підставленою датою.
        return buildRates(date);
    }

    private List<ExchangeRate> buildRates(LocalDate date) {
        return HARDCODED.stream()
                .map(d -> new ExchangeRate(d.code, d.name, new BigDecimal(d.rate), date))
                .toList();
    }

    private record RateData(String code, String name, String rate) {}
}
