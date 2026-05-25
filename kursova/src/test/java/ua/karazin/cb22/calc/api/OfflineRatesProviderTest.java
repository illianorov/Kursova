package ua.karazin.cb22.calc.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OfflineRatesProvider -- резервне джерело курсів")
class OfflineRatesProviderTest {

    private final OfflineRatesProvider provider = new OfflineRatesProvider();

    @Test
    @DisplayName("getCurrentRates повертає 8 валют (UAH додається сервісом окремо)")
    void getCurrentRates_returnsExpectedCount() {
        List<ExchangeRate> rates = provider.getCurrentRates();
        assertThat(rates).hasSize(8);
    }

    @Test
    @DisplayName("Список містить усі ключові валюти")
    void getCurrentRates_containsAllRequiredCurrencies() {
        List<String> codes = provider.getCurrentRates().stream()
                .map(ExchangeRate::getCurrencyCode)
                .toList();
        assertThat(codes).containsExactlyInAnyOrder(
                "USD", "EUR", "GBP", "CHF", "PLN", "CZK", "CNY", "JPY");
    }

    @Test
    @DisplayName("Усі курси додатні")
    void allRatesArePositive() {
        assertThat(provider.getCurrentRates())
                .allMatch(r -> r.getRate().signum() > 0);
    }

    @Test
    @DisplayName("Дата поточних курсів -- сьогодні")
    void getCurrentRates_dateIsToday() {
        LocalDate today = LocalDate.now();
        assertThat(provider.getCurrentRates())
                .allMatch(r -> r.getDate().equals(today));
    }

    @Test
    @DisplayName("getRatesForDate підставляє задану дату")
    void getRatesForDate_usesProvidedDate() {
        LocalDate date = LocalDate.of(2025, 1, 15);
        assertThat(provider.getRatesForDate(date))
                .allMatch(r -> r.getDate().equals(date));
    }

    @Test
    @DisplayName("getRatesForDate з null -- IllegalArgumentException")
    void getRatesForDate_null_throws() {
        assertThatThrownBy(() -> provider.getRatesForDate(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("USD має реалістичний курс (30-60 UAH)")
    void usdRateIsRealistic() {
        ExchangeRate usd = provider.getCurrentRates().stream()
                .filter(r -> "USD".equals(r.getCurrencyCode()))
                .findFirst().orElseThrow();
        assertThat(usd.getRate()).isBetween(
                new java.math.BigDecimal("30"),
                new java.math.BigDecimal("60"));
    }

    @Test
    @DisplayName("Назви валют локалізовані українською")
    void currencyNamesAreUkrainian() {
        ExchangeRate eur = provider.getCurrentRates().stream()
                .filter(r -> "EUR".equals(r.getCurrencyCode()))
                .findFirst().orElseThrow();
        assertThat(eur.getCurrencyName()).isEqualTo("Євро");
    }
}
