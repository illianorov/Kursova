package ua.karazin.cb22.calc;

import com.formdev.flatlaf.FlatLightLaf;
import ua.karazin.cb22.calc.api.FallbackRatesProvider;
import ua.karazin.cb22.calc.api.NbuApiClient;
import ua.karazin.cb22.calc.api.OfflineRatesProvider;
import ua.karazin.cb22.calc.api.RatesProvider;
import ua.karazin.cb22.calc.service.CurrencyConverter;
import ua.karazin.cb22.calc.service.ExchangeRateService;
import ua.karazin.cb22.calc.ui.CalculatorFrame;

import javax.swing.SwingUtilities;

/**
 * Точка входу в програму.
 * Ініціалізує FlatLaf (світла тема за замовчуванням), збирає граф залежностей,
 * запускає вікно на Event Dispatch Thread.
 */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        FlatLightLaf.setup();

        SwingUtilities.invokeLater(() -> {
            RatesProvider provider = new FallbackRatesProvider(
                    new NbuApiClient(),
                    new OfflineRatesProvider()
            );
            ExchangeRateService rateService  = new ExchangeRateService(provider);
            CurrencyConverter   converter    = new CurrencyConverter();
            new CalculatorFrame(rateService, converter).setVisible(true);
        });
    }
}
