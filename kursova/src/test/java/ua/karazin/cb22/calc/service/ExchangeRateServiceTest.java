package ua.karazin.cb22.calc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.karazin.cb22.calc.api.RatesProvider;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ExchangeRateService -- сервіс роботи з курсами")
@ExtendWith(MockitoExtension.class)
class ExchangeRateServiceTest {

    @Mock RatesProvider provider;

    private ExchangeRateService service;
    private final LocalDate today = LocalDate.of(2026, 5, 20);
    private final ExchangeRate usd =
            new ExchangeRate("USD", "Долар США", new BigDecimal("41.5"), today);
    private final ExchangeRate eur =
            new ExchangeRate("EUR", "Євро", new BigDecimal("46.7"), today);

    @BeforeEach
    void setUp() {
        service = new ExchangeRateService(provider);
    }

    @Nested
    @DisplayName("Конструктор")
    class Construction {

        @Test
        @DisplayName("Null provider -- IllegalArgumentException")
        void nullProvider_throws() {
            assertThatThrownBy(() -> new ExchangeRateService(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("getRates: отримання курсів")
    class GetRates {

        @Test
        @DisplayName("Перший виклик -- запит до provider та кешування")
        void firstCall_fetchesAndCaches() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd, eur));

            List<ExchangeRate> rates = service.getRates();

            assertThat(rates).hasSize(3); // UAH додається сервісом
            assertThat(rates).extracting(ExchangeRate::getCurrencyCode)
                    .containsExactly("UAH", "USD", "EUR");
            verify(provider, times(1)).getCurrentRates();
        }

        @Test
        @DisplayName("UAH додана з курсом 1.0")
        void uahHasRateOne() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));

            ExchangeRate uah = service.getRates().get(0);

            assertThat(uah.getCurrencyCode()).isEqualTo("UAH");
            assertThat(uah.getRate()).isEqualByComparingTo("1");
        }

        @Test
        @DisplayName("Повторні виклики використовують кеш")
        void subsequentCalls_useCache() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));

            service.getRates();
            service.getRates();
            service.getRates();

            verify(provider, times(1)).getCurrentRates();
        }

        @Test
        @DisplayName("Помилка provider -- проброс IOException")
        void providerError_propagates() throws IOException {
            when(provider.getCurrentRates()).thenThrow(new IOException("API down"));

            assertThatThrownBy(() -> service.getRates())
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("API down");
        }

        @Test
        @DisplayName("Порожня відповідь -- лише UAH у списку")
        void emptyProviderResponse_returnsOnlyUah() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of());

            List<ExchangeRate> rates = service.getRates();

            assertThat(rates).hasSize(1);
            assertThat(rates.get(0).getCurrencyCode()).isEqualTo("UAH");
        }

        @Test
        @DisplayName("Список курсів іммутабельний")
        void returnedListIsImmutable() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));

            List<ExchangeRate> rates = service.getRates();

            assertThatThrownBy(() -> rates.add(eur))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("findRate: пошук за кодом валюти")
    class FindRate {

        @Test
        @DisplayName("Існуючий код -- знайдено")
        void existingCode_returnsRate() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd, eur));

            Optional<ExchangeRate> found = service.findRate("EUR");

            assertThat(found).isPresent();
            assertThat(found.get().getCurrencyCode()).isEqualTo("EUR");
        }

        @Test
        @DisplayName("UAH завжди доступна, навіть якщо API її не повертає")
        void uah_alwaysAvailable() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));

            Optional<ExchangeRate> uah = service.findRate("UAH");

            assertThat(uah).isPresent();
            assertThat(uah.get().getRate()).isEqualByComparingTo("1");
        }

        @Test
        @DisplayName("Невідомий код -- Optional.empty()")
        void unknownCode_returnsEmpty() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));
            assertThat(service.findRate("XYZ")).isEmpty();
        }

        @Test
        @DisplayName("Null код -- Optional.empty() (без запиту до provider)")
        void nullCode_returnsEmpty() throws IOException {
            assertThat(service.findRate(null)).isEmpty();
        }

        @Test
        @DisplayName("Пустий код -- Optional.empty()")
        void blankCode_returnsEmpty() throws IOException {
            assertThat(service.findRate("   ")).isEmpty();
        }

        @Test
        @DisplayName("Пошук нечутливий до регістру")
        void caseInsensitive() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));
            assertThat(service.findRate("usd")).isPresent();
            assertThat(service.findRate("Usd")).isPresent();
        }
    }

    @Nested
    @DisplayName("refresh та кешування")
    class Caching {

        @Test
        @DisplayName("refresh завжди викликає provider")
        void refresh_alwaysCallsProvider() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));

            service.refresh();
            service.refresh();
            service.refresh();

            verify(provider, times(3)).getCurrentRates();
        }

        @Test
        @DisplayName("isCached() = false до першого запиту")
        void notCachedInitially() {
            assertThat(service.isCached()).isFalse();
        }

        @Test
        @DisplayName("isCached() = true після refresh")
        void cachedAfterRefresh() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd));
            service.refresh();
            assertThat(service.isCached()).isTrue();
        }
    }

    @Nested
    @DisplayName("Сортування за популярністю")
    class Sorting {

        private final ExchangeRate gbp =
                new ExchangeRate("GBP", "Фунт", new BigDecimal("55.1"), today);
        private final ExchangeRate aud =
                new ExchangeRate("AUD", "Австралійський долар", new BigDecimal("27.0"), today);
        private final ExchangeRate jpy =
                new ExchangeRate("JPY", "Єна", new BigDecimal("0.27"), today);
        private final ExchangeRate xyz =
                new ExchangeRate("XYZ", "Невідомо", new BigDecimal("1.5"), today);

        @Test
        @DisplayName("Закріплені валюти йдуть першими у заданому порядку")
        void pinnedCurrenciesAppearFirstInOrder() throws IOException {
            // Симулюємо невпорядкований набір
            when(provider.getCurrentRates())
                    .thenReturn(List.of(aud, jpy, gbp, eur, usd, xyz));

            List<String> codes = service.getRatesSortedByPopularity().stream()
                    .map(ExchangeRate::getCurrencyCode)
                    .toList();

            // UAH автоматично додається першою; далі pinned у порядку
            // PINNED_CURRENCIES: UAH, USD, EUR, GBP, CHF, JPY, CNY, PLN
            assertThat(codes).startsWith("UAH", "USD", "EUR", "GBP", "JPY");
        }

        @Test
        @DisplayName("Не-закріплені валюти йдуть після, відсортовані за алфавітом")
        void unpinnedCurrenciesAlphabetical() throws IOException {
            ExchangeRate sek = new ExchangeRate("SEK", "Крона", new BigDecimal("3.9"), today);
            ExchangeRate nzd = new ExchangeRate("NZD", "Долар", new BigDecimal("25.0"), today);
            when(provider.getCurrentRates()).thenReturn(List.of(usd, sek, aud, nzd));

            List<String> codes = service.getRatesSortedByPopularity().stream()
                    .map(ExchangeRate::getCurrencyCode)
                    .toList();

            // Після pinned (UAH, USD) -- алфавітно: AUD, NZD, SEK
            assertThat(codes).containsExactly("UAH", "USD", "AUD", "NZD", "SEK");
        }

        @Test
        @DisplayName("Усі валюти присутні після сортування")
        void noElementsLost() throws IOException {
            when(provider.getCurrentRates()).thenReturn(List.of(usd, eur, gbp, aud));

            List<ExchangeRate> sorted = service.getRatesSortedByPopularity();

            assertThat(sorted).hasSize(5); // 4 + UAH
        }

        @Test
        @DisplayName("PINNED_CURRENCIES не порожній і починається з UAH")
        void pinnedListIsValid() {
            assertThat(ExchangeRateService.PINNED_CURRENCIES).isNotEmpty();
            assertThat(ExchangeRateService.PINNED_CURRENCIES.get(0)).isEqualTo("UAH");
            assertThat(ExchangeRateService.PINNED_CURRENCIES).contains("USD", "EUR");
        }
    }
}
