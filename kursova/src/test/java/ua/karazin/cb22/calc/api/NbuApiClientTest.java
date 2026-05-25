package ua.karazin.cb22.calc.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("NbuApiClient -- HTTP-клієнт до API НБУ")
@ExtendWith(MockitoExtension.class)
class NbuApiClientTest {

    @Mock HttpClient httpClient;
    @Mock HttpResponse<String> httpResponse;

    private NbuApiClient client;

    private static final String SAMPLE_JSON = """
            [{"r030":840,"txt":"Долар США","rate":41.5,"cc":"USD","exchangedate":"20.05.2026"}]
            """;

    @BeforeEach
    void setUp() {
        client = new NbuApiClient(httpClient, new RateParser());
    }

    @Nested
    @DisplayName("Конструктор: валідація залежностей")
    class Construction {

        @Test
        @DisplayName("Null HttpClient -- IllegalArgumentException")
        void nullHttpClient_throws() {
            assertThatThrownBy(() -> new NbuApiClient(null, new RateParser()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Null parser -- IllegalArgumentException")
        void nullParser_throws() {
            assertThatThrownBy(() -> new NbuApiClient(httpClient, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("getCurrentRates: запит поточних курсів")
    class CurrentRates {

        @Test
        @DisplayName("Успішна відповідь 200 -- список курсів повертається")
        @SuppressWarnings("unchecked")
        void successResponse_returnsRates() throws Exception {
            when(httpResponse.statusCode()).thenReturn(200);
            when(httpResponse.body()).thenReturn(SAMPLE_JSON);
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(httpResponse);

            List<ExchangeRate> rates = client.getCurrentRates();

            assertThat(rates).hasSize(1);
            assertThat(rates.get(0).getCurrencyCode()).isEqualTo("USD");
        }

        @Test
        @DisplayName("Запит йде на правильний URL")
        @SuppressWarnings("unchecked")
        void requestSentToCorrectUrl() throws Exception {
            when(httpResponse.statusCode()).thenReturn(200);
            when(httpResponse.body()).thenReturn("[]");
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(httpResponse);

            client.getCurrentRates();

            ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
            verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
            assertThat(captor.getValue().uri().toString())
                    .contains("bank.gov.ua")
                    .contains("json");
        }

        @Test
        @DisplayName("Статус != 200 -- IOException з кодом")
        @SuppressWarnings("unchecked")
        void non200Status_throwsIOException() throws Exception {
            when(httpResponse.statusCode()).thenReturn(503);
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(httpResponse);

            assertThatThrownBy(() -> client.getCurrentRates())
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("503");
        }

        @Test
        @DisplayName("Помилка мережі -- IOException")
        @SuppressWarnings("unchecked")
        void networkError_throwsIOException() throws Exception {
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenThrow(new IOException("Network down"));

            assertThatThrownBy(() -> client.getCurrentRates())
                    .isInstanceOf(IOException.class);
        }

        @Test
        @DisplayName("InterruptedException -- обгортається в IOException, прапор зберігається")
        @SuppressWarnings("unchecked")
        void interrupted_wrapsAndPreservesInterruptFlag() throws Exception {
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenThrow(new InterruptedException("interrupted"));

            assertThatThrownBy(() -> client.getCurrentRates())
                    .isInstanceOf(IOException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            Thread.interrupted(); // clear flag for subsequent tests
        }
    }

    @Nested
    @DisplayName("getRatesForDate: запит за конкретну дату")
    class HistoricalRates {

        @Test
        @DisplayName("Null дата -- IllegalArgumentException")
        void nullDate_throws() {
            assertThatThrownBy(() -> client.getRatesForDate(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Валідна дата -- параметр date у форматі yyyyMMdd")
        @SuppressWarnings("unchecked")
        void validDate_passesFormattedParam() throws Exception {
            when(httpResponse.statusCode()).thenReturn(200);
            when(httpResponse.body()).thenReturn("[]");
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(httpResponse);

            client.getRatesForDate(LocalDate.of(2026, 5, 20));

            ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
            verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
            assertThat(captor.getValue().uri().toString()).contains("date=20260520");
        }
    }
}
