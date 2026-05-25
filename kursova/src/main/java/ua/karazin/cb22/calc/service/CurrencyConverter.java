package ua.karazin.cb22.calc.service;

import ua.karazin.cb22.calc.model.ExchangeRate;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Виконує конвертацію між валютами через гривню як базову валюту.
 *
 * Алгоритм:
 *   amountInUah = amount * fromRate
 *   result      = amountInUah / toRate
 *
 * Округлення -- {@link RoundingMode#HALF_UP} до {@link #SCALE} знаків.
 */
public class CurrencyConverter {

    public static final int SCALE = 4;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public BigDecimal convert(BigDecimal amount, ExchangeRate from, ExchangeRate to) {
        validate(amount, from, to);
        BigDecimal amountInUah = amount.multiply(from.getRate());
        return amountInUah.divide(to.getRate(), SCALE, ROUNDING);
    }

    private void validate(BigDecimal amount, ExchangeRate from, ExchangeRate to) {
        if (amount == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must be non-negative, got " + amount);
        }
        if (from == null) {
            throw new IllegalArgumentException("source currency rate must not be null");
        }
        if (to == null) {
            throw new IllegalArgumentException("target currency rate must not be null");
        }
    }
}
