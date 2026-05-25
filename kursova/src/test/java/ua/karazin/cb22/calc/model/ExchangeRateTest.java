package ua.karazin.cb22.calc.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ExchangeRate -- модель курсу валюти")
class ExchangeRateTest {

    private static final LocalDate DATE = LocalDate.of(2026, 5, 20);

    @Nested
    @DisplayName("Конструктор: валідація вхідних даних")
    class Construction {

        @Test
        @DisplayName("Валідні дані -- успішне створення")
        void validInput_succeeds() {
            ExchangeRate rate = new ExchangeRate("USD", "Долар США", new BigDecimal("41.5"), DATE);
            assertThat(rate.getCurrencyCode()).isEqualTo("USD");
            assertThat(rate.getCurrencyName()).isEqualTo("Долар США");
            assertThat(rate.getRate()).isEqualByComparingTo("41.5");
            assertThat(rate.getDate()).isEqualTo(DATE);
        }

        @Test
        @DisplayName("Код валюти переводиться у верхній регістр")
        void code_normalizedToUpperCase() {
            ExchangeRate rate = new ExchangeRate("usd", "x", BigDecimal.ONE, DATE);
            assertThat(rate.getCurrencyCode()).isEqualTo("USD");
        }

        @Test
        @DisplayName("Пустий currencyName замінюється на код")
        void blankName_replacedWithCode() {
            ExchangeRate rate = new ExchangeRate("USD", "", BigDecimal.ONE, DATE);
            assertThat(rate.getCurrencyName()).isEqualTo("USD");
        }

        @Test
        @DisplayName("Null name також замінюється на код")
        void nullName_replacedWithCode() {
            ExchangeRate rate = new ExchangeRate("USD", null, BigDecimal.ONE, DATE);
            assertThat(rate.getCurrencyName()).isEqualTo("USD");
        }

        @Test
        @DisplayName("Null code -- IllegalArgumentException")
        void nullCode_throws() {
            assertThatThrownBy(() -> new ExchangeRate(null, "x", BigDecimal.ONE, DATE))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Пустий code -- IllegalArgumentException")
        void blankCode_throws() {
            assertThatThrownBy(() -> new ExchangeRate("   ", "x", BigDecimal.ONE, DATE))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Нульовий курс -- IllegalArgumentException")
        void zeroRate_throws() {
            assertThatThrownBy(() -> new ExchangeRate("USD", "x", BigDecimal.ZERO, DATE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("positive");
        }

        @Test
        @DisplayName("Від'ємний курс -- IllegalArgumentException")
        void negativeRate_throws() {
            assertThatThrownBy(() -> new ExchangeRate("USD", "x", new BigDecimal("-1"), DATE))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null rate -- IllegalArgumentException")
        void nullRate_throws() {
            assertThatThrownBy(() -> new ExchangeRate("USD", "x", null, DATE))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null date -- IllegalArgumentException")
        void nullDate_throws() {
            assertThatThrownBy(() -> new ExchangeRate("USD", "x", BigDecimal.ONE, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("equals / hashCode -- контракт")
    class Equality {

        @Test
        @DisplayName("Однакові значення -- equals = true")
        void sameValues_areEqual() {
            ExchangeRate a = new ExchangeRate("USD", "x", new BigDecimal("41.5"), DATE);
            ExchangeRate b = new ExchangeRate("USD", "y", new BigDecimal("41.50"), DATE);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("Різні коди -- не equals")
        void differentCode_notEqual() {
            ExchangeRate a = new ExchangeRate("USD", "x", BigDecimal.ONE, DATE);
            ExchangeRate b = new ExchangeRate("EUR", "x", BigDecimal.ONE, DATE);
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("Різні дати -- не equals")
        void differentDate_notEqual() {
            ExchangeRate a = new ExchangeRate("USD", "x", BigDecimal.ONE, DATE);
            ExchangeRate b = new ExchangeRate("USD", "x", BigDecimal.ONE, DATE.plusDays(1));
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("equals з null -- false")
        void notEqualToNull() {
            ExchangeRate a = new ExchangeRate("USD", "x", BigDecimal.ONE, DATE);
            assertThat(a).isNotEqualTo(null);
        }

        @Test
        @DisplayName("equals з іншим типом -- false")
        void notEqualToDifferentType() {
            ExchangeRate a = new ExchangeRate("USD", "x", BigDecimal.ONE, DATE);
            assertThat(a).isNotEqualTo("USD");
        }
    }

    @Test
    @DisplayName("toString містить ключові поля")
    void toString_containsKeyData() {
        ExchangeRate rate = new ExchangeRate("USD", "Долар США", new BigDecimal("41.5"), DATE);
        assertThat(rate.toString())
                .contains("USD")
                .contains("41.5")
                .contains("2026-05-20");
    }
}
