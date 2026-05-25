package ua.karazin.cb22.calc.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CurrencyConverter -- логіка конвертації")
class CurrencyConverterTest {

    private final CurrencyConverter converter = new CurrencyConverter();
    private final LocalDate today = LocalDate.of(2026, 5, 20);

    private final ExchangeRate uah = rate("UAH", "1.0");
    private final ExchangeRate usd = rate("USD", "41.5");
    private final ExchangeRate eur = rate("EUR", "46.7");
    private final ExchangeRate gbp = rate("GBP", "55.1234");

    private ExchangeRate rate(String code, String value) {
        return new ExchangeRate(code, code, new BigDecimal(value), today);
    }

    @Nested
    @DisplayName("Позитивні сценарії: коректні розрахунки")
    class PositiveCases {

        @Test
        @DisplayName("UAH -> USD: ділення на курс")
        void uahToUsd() {
            BigDecimal result = converter.convert(new BigDecimal("415"), uah, usd);
            assertThat(result).isEqualByComparingTo("10.0000");
        }

        @Test
        @DisplayName("USD -> UAH: множення на курс")
        void usdToUah() {
            BigDecimal result = converter.convert(new BigDecimal("10"), usd, uah);
            assertThat(result).isEqualByComparingTo("415.0000");
        }

        @Test
        @DisplayName("USD -> EUR: через UAH як базу")
        void usdToEur_viaUah() {
            // 100 USD * 41.5 = 4150 UAH; 4150 / 46.7 = 88.8651
            BigDecimal result = converter.convert(new BigDecimal("100"), usd, eur);
            assertThat(result).isEqualByComparingTo("88.8651");
        }

        @Test
        @DisplayName("Конвертація валюти в саму себе зберігає суму")
        void sameCurrency_returnsSameAmount() {
            BigDecimal result = converter.convert(new BigDecimal("123.4567"), usd, usd);
            assertThat(result).isEqualByComparingTo("123.4567");
        }

        @Test
        @DisplayName("Нульова сума -- нульовий результат")
        void zeroAmount_returnsZero() {
            BigDecimal result = converter.convert(BigDecimal.ZERO, uah, usd);
            assertThat(result).isEqualByComparingTo("0.0000");
        }

        @Test
        @DisplayName("Конвертація між двома закордонними валютами симетрична")
        void roundTrip_returnsApproximatelyOriginal() {
            BigDecimal original = new BigDecimal("100.0000");
            BigDecimal eurAmount = converter.convert(original, usd, eur);
            BigDecimal backToUsd = converter.convert(eurAmount, eur, usd);
            assertThat(backToUsd).isCloseTo(original,
                    org.assertj.core.api.Assertions.within(new BigDecimal("0.0001")));
        }
    }

    @Nested
    @DisplayName("Boundary value analysis -- граничні значення")
    class BoundaryValues {

        @ParameterizedTest(name = "amount={0} UAH -> {2} USD")
        @CsvSource({
                "0.0001, 41.5, 0.0000",
                "0.04, 41.5, 0.0010",
                "1, 41.5, 0.0241",
                "1000, 41.5, 24.0964",
                "1000000, 41.5, 24096.3855",
                "999999999.99, 41.5, 24096385.5419"
        })
        @DisplayName("Конвертація на межах діапазону")
        void boundaryUahToUsd(String amount, String usdRate, String expected) {
            ExchangeRate usdAtRate = rate("USD", usdRate);
            BigDecimal result = converter.convert(new BigDecimal(amount), uah, usdAtRate);
            assertThat(result).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Мінімальне додатне число конвертується без помилок")
        void smallestPositive_doesNotThrow() {
            BigDecimal tiny = new BigDecimal("0.00000001");
            BigDecimal result = converter.convert(tiny, uah, usd);
            assertThat(result).isNotNull();
        }

        @Test
        @DisplayName("Дуже велике число конвертується коректно")
        void veryLarge_doesNotOverflow() {
            BigDecimal huge = new BigDecimal("999999999999999.99");
            BigDecimal result = converter.convert(huge, uah, usd);
            assertThat(result.signum()).isPositive();
        }
    }

    @Nested
    @DisplayName("Equivalence partitioning -- невалідні класи")
    class InvalidInput {

        @Test
        @DisplayName("Від'ємна сума -- IllegalArgumentException")
        void negativeAmount_throws() {
            assertThatThrownBy(() -> converter.convert(new BigDecimal("-1"), uah, usd))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("non-negative");
        }

        @ParameterizedTest(name = "amount = {0}")
        @ValueSource(strings = {"-0.01", "-1", "-1000000"})
        @DisplayName("Будь-яке від'ємне значення відхиляється")
        void variousNegativeValues_throw(String value) {
            assertThatThrownBy(() -> converter.convert(new BigDecimal(value), uah, usd))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null сума -- IllegalArgumentException")
        void nullAmount_throws() {
            assertThatThrownBy(() -> converter.convert(null, uah, usd))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null валюта-джерело -- IllegalArgumentException")
        void nullFromRate_throws() {
            assertThatThrownBy(() -> converter.convert(BigDecimal.TEN, null, usd))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null валюта-приймач -- IllegalArgumentException")
        void nullToRate_throws() {
            assertThatThrownBy(() -> converter.convert(BigDecimal.TEN, usd, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Decision table -- округлення")
    class Rounding {

        @Test
        @DisplayName("HALF_UP: 0.33335 округлюється до 0.3334")
        void halfUp_roundsUp() {
            ExchangeRate three = rate("X", "3");
            BigDecimal result = converter.convert(BigDecimal.ONE, uah, three);
            assertThat(result).isEqualByComparingTo("0.3333");
        }

        @Test
        @DisplayName("Точне ділення без залишку -- немає округлення")
        void exactDivision_noRounding() {
            ExchangeRate exact = rate("X", "2");
            BigDecimal result = converter.convert(new BigDecimal("10"), uah, exact);
            assertThat(result).isEqualByComparingTo("5.0000");
        }

        @Test
        @DisplayName("Результат завжди з точністю SCALE=4")
        void scaleIsAlwaysFour() {
            BigDecimal result = converter.convert(BigDecimal.ONE, uah, usd);
            assertThat(result.scale()).isEqualTo(CurrencyConverter.SCALE);
        }
    }
}
