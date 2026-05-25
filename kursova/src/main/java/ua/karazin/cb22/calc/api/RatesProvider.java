package ua.karazin.cb22.calc.api;

import ua.karazin.cb22.calc.model.ExchangeRate;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Абстракція над джерелом курсів валют.
 * Дозволяє замінити реальний API НБУ на mock в одиничних тестах.
 */
public interface RatesProvider {

    /**
     * Повертає курси на актуальну дату.
     */
    List<ExchangeRate> getCurrentRates() throws IOException;

    /**
     * Повертає курси на задану дату (історичні дані).
     */
    List<ExchangeRate> getRatesForDate(LocalDate date) throws IOException;
}
