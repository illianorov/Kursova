package ua.karazin.cb22.calc.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RateParser -- розбір JSON-відповіді НБУ")
class RateParserTest {

    private final RateParser parser = new RateParser();

    private static final String VALID_JSON = """
            [
              {"r030":840,"txt":"Долар США","rate":41.5,"cc":"USD","exchangedate":"20.05.2026"},
              {"r030":978,"txt":"Євро","rate":46.7,"cc":"EUR","exchangedate":"20.05.2026"},
              {"r030":826,"txt":"Фунт стерлінгів","rate":55.1234,"cc":"GBP","exchangedate":"20.05.2026"}
            ]
            """;

    @Nested
    @DisplayName("Позитивні сценарії: коректний JSON")
    class HappyPath {

        @Test
        @DisplayName("Парсинг масиву з трьох валют повертає список з 3 елементів")
        void parsesAllEntries() throws IOException {
            List<ExchangeRate> rates = parser.parse(VALID_JSON);
            assertThat(rates).hasSize(3);
            assertThat(rates).extracting(ExchangeRate::getCurrencyCode)
                    .containsExactly("USD", "EUR", "GBP");
        }

        @Test
        @DisplayName("Поля USD-валюти розбираються коректно")
        void parsesUsdFields() throws IOException {
            ExchangeRate usd = parser.parse(VALID_JSON).get(0);
            assertThat(usd.getCurrencyCode()).isEqualTo("USD");
            assertThat(usd.getCurrencyName()).isEqualTo("Долар США");
            assertThat(usd.getRate()).isEqualByComparingTo("41.5");
            assertThat(usd.getDate()).isEqualTo(LocalDate.of(2026, 5, 20));
        }

        @Test
        @DisplayName("Дробовий курс розбирається з повною точністю")
        void parsesFractionalRate() throws IOException {
            ExchangeRate gbp = parser.parse(VALID_JSON).get(2);
            assertThat(gbp.getRate()).isEqualByComparingTo("55.1234");
        }

        @Test
        @DisplayName("Порожній масив -- порожній список")
        void emptyArray_returnsEmptyList() throws IOException {
            assertThat(parser.parse("[]")).isEmpty();
        }
    }

    @Nested
    @DisplayName("Стійкість до помилок: пропуск битих записів")
    class Resilience {

        @Test
        @DisplayName("Запис без обов'язкових полів пропускається")
        void malformedEntry_skipped() throws IOException {
            String json = """
                    [
                      {"r030":840,"txt":"USD","rate":41.5,"cc":"USD","exchangedate":"20.05.2026"},
                      {"r030":978,"cc":"","rate":""},
                      {"r030":826,"txt":"EUR","rate":46.7,"cc":"EUR","exchangedate":"20.05.2026"}
                    ]
                    """;
            List<ExchangeRate> rates = parser.parse(json);
            assertThat(rates).hasSize(2);
            assertThat(rates).extracting(ExchangeRate::getCurrencyCode)
                    .containsExactly("USD", "EUR");
        }

        @Test
        @DisplayName("Невалідне число курсу -- запис пропускається")
        void invalidRateNumber_skipped() throws IOException {
            String json = """
                    [{"cc":"USD","txt":"USD","rate":"not-a-number","exchangedate":"20.05.2026"}]
                    """;
            assertThat(parser.parse(json)).isEmpty();
        }

        @Test
        @DisplayName("Невалідний формат дати -- запис пропускається")
        void invalidDateFormat_skipped() throws IOException {
            String json = """
                    [{"cc":"USD","txt":"USD","rate":"41.5","exchangedate":"2026-05-20"}]
                    """;
            assertThat(parser.parse(json)).isEmpty();
        }

        @Test
        @DisplayName("Від'ємний курс у JSON -- запис пропускається (фільтр моделі)")
        void negativeRateInJson_skipped() throws IOException {
            String json = """
                    [{"cc":"USD","txt":"USD","rate":"-41.5","exchangedate":"20.05.2026"}]
                    """;
            assertThat(parser.parse(json)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Негативні сценарії: фатальні помилки парсингу")
    class FatalErrors {

        @Test
        @DisplayName("Null -- IllegalArgumentException")
        void nullInput_throws() {
            assertThatThrownBy(() -> parser.parse(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Порожній рядок -- IllegalArgumentException")
        void emptyString_throws() {
            assertThatThrownBy(() -> parser.parse(""))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Рядок з пробілів -- IllegalArgumentException")
        void blankString_throws() {
            assertThatThrownBy(() -> parser.parse("   \n\t"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("JSON-об'єкт замість масиву -- IllegalArgumentException")
        void nonArrayRoot_throws() {
            assertThatThrownBy(() -> parser.parse("{\"foo\": \"bar\"}"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("array");
        }

        @Test
        @DisplayName("Невалідний JSON -- IOException")
        void invalidJson_throws() {
            assertThatThrownBy(() -> parser.parse("not json at all {"))
                    .isInstanceOf(IOException.class);
        }
    }
}
