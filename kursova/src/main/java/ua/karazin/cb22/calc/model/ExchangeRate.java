package ua.karazin.cb22.calc.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Незмінна модель курсу валюти відносно гривні.
 * Семантика поля {@code rate}: скільки гривень коштує 1 одиниця даної валюти
 * (для UAH курс дорівнює 1).
 */
public final class ExchangeRate {

    private final String currencyCode;
    private final String currencyName;
    private final BigDecimal rate;
    private final LocalDate date;

    public ExchangeRate(String currencyCode, String currencyName, BigDecimal rate, LocalDate date) {
        if (currencyCode == null || currencyCode.isBlank()) {
            throw new IllegalArgumentException("currencyCode must not be blank");
        }
        if (rate == null) {
            throw new IllegalArgumentException("rate must not be null");
        }
        if (rate.signum() <= 0) {
            throw new IllegalArgumentException("rate must be positive, got " + rate);
        }
        if (date == null) {
            throw new IllegalArgumentException("date must not be null");
        }
        this.currencyCode = currencyCode.trim().toUpperCase();
        this.currencyName = (currencyName == null || currencyName.isBlank())
                ? this.currencyCode
                : currencyName.trim();
        this.rate = rate;
        this.date = date;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public String getCurrencyName() {
        return currencyName;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public LocalDate getDate() {
        return date;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExchangeRate that)) return false;
        return currencyCode.equals(that.currencyCode)
                && rate.compareTo(that.rate) == 0
                && date.equals(that.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(currencyCode, rate.stripTrailingZeros(), date);
    }

    @Override
    public String toString() {
        return currencyCode + " (" + currencyName + ") = " + rate + " UAH [" + date + "]";
    }
}
