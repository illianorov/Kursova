package ua.karazin.cb22.calc.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест з реальним API НБУ.
 * За замовчуванням виключений (див. surefire excludedGroups=integration).
 * Запуск: mvn test -Dgroups=integration
 */
@Tag("integration")
@DisplayName("NbuApiClient -- інтеграційний тест з реальним API")
class NbuApiClientIT {

    @Test
    @DisplayName("Реальний запит до НБУ повертає непорожній список з USD та EUR")
    void fetchRealRates_returnsValidData() throws Exception {
        NbuApiClient client = new NbuApiClient();

        List<ExchangeRate> rates = client.getCurrentRates();

        assertThat(rates).isNotEmpty();
        assertThat(rates).extracting(ExchangeRate::getCurrencyCode)
                .contains("USD", "EUR");
        assertThat(rates).allMatch(r -> r.getRate().signum() > 0);
    }

    @Test
    @DisplayName("Запит за вчорашню дату також повертає курси")
    void fetchYesterday_returnsRates() throws Exception {
        NbuApiClient client = new NbuApiClient();

        List<ExchangeRate> rates = client.getRatesForDate(LocalDate.now().minusDays(1));

        assertThat(rates).isNotEmpty();
    }
}
