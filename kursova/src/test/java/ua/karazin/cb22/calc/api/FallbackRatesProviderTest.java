package ua.karazin.cb22.calc.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("FallbackRatesProvider -- composite з fallback-логікою")
@ExtendWith(MockitoExtension.class)
class FallbackRatesProviderTest {

    @Mock RatesProvider primary;
    @Mock RatesProvider secondary;

    private FallbackRatesProvider provider;

    private final ExchangeRate primaryRate =
            new ExchangeRate("USD", "primary", new BigDecimal("42.00"), LocalDate.now());
    private final ExchangeRate secondaryRate =
            new ExchangeRate("USD", "secondary", new BigDecimal("41.50"), LocalDate.now());

    @BeforeEach
    void setUp() {
        provider = new FallbackRatesProvider(primary, secondary);
    }

    @Nested
    @DisplayName("Конструктор")
    class Construction {

        @Test
        @DisplayName("Null primary -- IllegalArgumentException")
        void nullPrimary_throws() {
            assertThatThrownBy(() -> new FallbackRatesProvider(null, secondary))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null secondary -- IllegalArgumentException")
        void nullSecondary_throws() {
            assertThatThrownBy(() -> new FallbackRatesProvider(primary, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("getCurrentRates: вибір провайдера")
    class CurrentRates {

        @Test
        @DisplayName("Primary працює -- secondary не викликається")
        void primarySucceeds_secondaryNotCalled() throws IOException {
            when(primary.getCurrentRates()).thenReturn(List.of(primaryRate));

            List<ExchangeRate> result = provider.getCurrentRates();

            assertThat(result).containsExactly(primaryRate);
            verify(primary, times(1)).getCurrentRates();
            verify(secondary, never()).getCurrentRates();
        }

        @Test
        @DisplayName("Primary падає -- використовується secondary")
        void primaryFails_fallsBackToSecondary() throws IOException {
            when(primary.getCurrentRates()).thenThrow(new IOException("Network down"));
            when(secondary.getCurrentRates()).thenReturn(List.of(secondaryRate));

            List<ExchangeRate> result = provider.getCurrentRates();

            assertThat(result).containsExactly(secondaryRate);
            verify(secondary, times(1)).getCurrentRates();
        }

        @Test
        @DisplayName("Обидва падають -- IOException від secondary")
        void bothFail_propagatesSecondaryError() throws IOException {
            when(primary.getCurrentRates()).thenThrow(new IOException("Primary down"));
            when(secondary.getCurrentRates()).thenThrow(new IOException("Secondary down"));

            assertThatThrownBy(() -> provider.getCurrentRates())
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("Secondary down");
        }
    }

    @Nested
    @DisplayName("getRatesForDate: вибір провайдера за датою")
    class HistoricalRates {

        @Test
        @DisplayName("Primary працює -- secondary не викликається")
        void primarySucceeds_secondaryNotCalled() throws IOException {
            LocalDate date = LocalDate.of(2025, 1, 15);
            when(primary.getRatesForDate(date)).thenReturn(List.of(primaryRate));

            provider.getRatesForDate(date);

            verify(primary).getRatesForDate(date);
            verify(secondary, never()).getRatesForDate(date);
        }

        @Test
        @DisplayName("Primary падає -- secondary викликається з тією ж датою")
        void primaryFails_fallsBackWithSameDate() throws IOException {
            LocalDate date = LocalDate.of(2025, 1, 15);
            when(primary.getRatesForDate(date)).thenThrow(new IOException("Down"));
            when(secondary.getRatesForDate(date)).thenReturn(List.of(secondaryRate));

            List<ExchangeRate> result = provider.getRatesForDate(date);

            assertThat(result).containsExactly(secondaryRate);
            verify(secondary).getRatesForDate(date);
        }
    }
}
