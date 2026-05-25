package ua.karazin.cb22.calc.api;

import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Композитний провайдер курсів за патерном "Chain of responsibility" (Fallback).
 * Спочатку пробує отримати курси з {@code primary}. Якщо той кидає {@link IOException}
 * (мережа недоступна, API повернув не 200, тощо) -- автоматично перемикається
 * на {@code secondary}.
 *
 * Якщо обидва впадуть -- {@link IOException} проброшується з {@code secondary}.
 */
public class FallbackRatesProvider implements RatesProvider {

    private final RatesProvider primary;
    private final RatesProvider secondary;

    public FallbackRatesProvider(RatesProvider primary, RatesProvider secondary) {
        if (primary == null) {
            throw new IllegalArgumentException("primary provider must not be null");
        }
        if (secondary == null) {
            throw new IllegalArgumentException("secondary provider must not be null");
        }
        this.primary = primary;
        this.secondary = secondary;
    }

    @Override
    public List<ExchangeRate> getCurrentRates() throws IOException {
        try {
            return primary.getCurrentRates();
        } catch (IOException primaryError) {
            return secondary.getCurrentRates();
        }
    }

    @Override
    public List<ExchangeRate> getRatesForDate(LocalDate date) throws IOException {
        try {
            return primary.getRatesForDate(date);
        } catch (IOException primaryError) {
            return secondary.getRatesForDate(date);
        }
    }
}
