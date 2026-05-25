package ua.karazin.cb22.calc.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import ua.karazin.cb22.calc.model.ExchangeRate;
import ua.karazin.cb22.calc.service.CurrencyConverter;
import ua.karazin.cb22.calc.service.ExchangeRateService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Головне вікно калькулятора валют.
 *
 * Дизайн: адаптивний макет -- форма центрується горизонтально і вертикально
 * як у вікні, так і в повноекранному режимі. Форма обмежена максимальною
 * шириною {@link #FORM_MAX_WIDTH} для комфортного читання на широких екранах.
 */
public class CalculatorFrame extends JFrame {

    private static final int FORM_MAX_WIDTH = 620;

    private static final Map<String, String> FLAGS = Map.ofEntries(
            Map.entry("UAH", "🇺🇦"),
            Map.entry("USD", "🇺🇸"),
            Map.entry("EUR", "🇪🇺"),
            Map.entry("GBP", "🇬🇧"),
            Map.entry("CHF", "🇨🇭"),
            Map.entry("PLN", "🇵🇱"),
            Map.entry("CZK", "🇨🇿"),
            Map.entry("CNY", "🇨🇳"),
            Map.entry("JPY", "🇯🇵"),
            Map.entry("CAD", "🇨🇦"),
            Map.entry("AUD", "🇦🇺")
    );

    private final ExchangeRateService rateService;
    private final CurrencyConverter   converter;
    private boolean darkTheme = false;

    // --- UI fields ---
    private JTextField                  amountField;
    private SearchableComboBox<ExchangeRate> fromCombo;
    private SearchableComboBox<ExchangeRate> toCombo;
    private JButton    convertButton;
    private JButton    swapButton;
    private JButton    refreshButton;
    private JToggleButton themeToggle;
    private JLabel     resultLabel;
    private JLabel     ratePreviewLabel;
    private JLabel     statusLabel;
    private JLabel     usdLabel;
    private JLabel     eurLabel;

    public CalculatorFrame(ExchangeRateService rateService, CurrencyConverter converter) {
        super("Калькулятор валют — НБУ");
        this.rateService = rateService;
        this.converter   = converter;
        initUi();
        loadRatesAsync();
    }

    // ======================================================
    //  INIT
    // ======================================================

    private void initUi() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(480, 420));

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.add(buildTopBar(),    BorderLayout.NORTH);
        root.add(buildCenter(),    BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);
        setContentPane(root);

        pack();
        setSize(600, 560);
        setLocationRelativeTo(null);
    }

    // ======================================================
    //  TOP BAR
    // ======================================================

    private JPanel buildTopBar() {
        JLabel title = new JLabel("Калькулятор валют");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 17f));

        themeToggle = new JToggleButton("🌙");   // moon emoji
        themeToggle.setToolTipText("Темна тема");
        themeToggle.putClientProperty("JButton.buttonType", "borderless");
        themeToggle.setFont(new Font(Font.DIALOG, Font.PLAIN, 17));
        themeToggle.setFocusPainted(false);
        themeToggle.addActionListener(e -> toggleTheme());

        refreshButton = new JButton("↻");              // refresh symbol
        refreshButton.setToolTipText("Оновити курси з НБУ");
        refreshButton.putClientProperty("JButton.buttonType", "borderless");
        refreshButton.setFont(refreshButton.getFont().deriveFont(Font.BOLD, 16f));
        refreshButton.setFocusPainted(false);
        refreshButton.addActionListener(e -> loadRatesAsync());

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.add(refreshButton);
        right.add(themeToggle);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIColor.separator()),
                BorderFactory.createEmptyBorder(12, 22, 10, 12)));
        bar.add(title, BorderLayout.WEST);
        bar.add(right,  BorderLayout.EAST);
        return bar;
    }

    // ======================================================
    //  CENTER: form centered horizontally + vertically
    // ======================================================

    private JPanel buildCenter() {
        JPanel form = buildForm();

        // Wrapper centres the form with adaptive side margins.
        // GridBagLayout with weighty=1 and anchor=CENTER gives vertical centering.
        JPanel wrapper = new JPanel(new GridBagLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width, Math.max(d.height, 300));
            }
        };

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx   = 0;
        gbc.gridy   = 0;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.anchor  = GridBagConstraints.CENTER;
        gbc.fill    = GridBagConstraints.HORIZONTAL;
        gbc.insets  = new Insets(20, 32, 20, 32);

        wrapper.add(form, gbc);

        // Clamp form width via component listener on the wrapper
        wrapper.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int available = wrapper.getWidth() - 64; // 32px each side
                int desired   = Math.min(available, FORM_MAX_WIDTH);
                if (form.getPreferredSize().width != desired) {
                    form.setPreferredSize(new Dimension(desired, form.getHeight()));
                    wrapper.revalidate();
                }
            }
        });

        return wrapper;
    }

    // ======================================================
    //  FORM CARD
    // ======================================================

    private JPanel buildForm() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIColor.separator(), 1, true),
                BorderFactory.createEmptyBorder(22, 26, 18, 26)));

        // ---- Row 0: amount ----
        card.add(lbl("Сума:"), labelGbc(0));
        amountField = new JTextField("100");
        amountField.setFont(amountField.getFont().deriveFont(15f));
        amountField.setToolTipText("Введіть суму або натисніть Enter");
        amountField.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                SwingUtilities.invokeLater(amountField::selectAll);
            }
        });
        amountField.addActionListener(e -> doConvert());   // Enter -> convert
        card.add(amountField, fieldGbc(0));

        // ---- Row 1: from currency ----
        card.add(lbl("З валюти:"), labelGbc(1));
        fromCombo = new SearchableComboBox<>(CalculatorFrame::labelOf);
        fromCombo.setPreferredSize(new Dimension(0, 34));
        fromCombo.addItemListener(e -> updateRatePreview());
        card.add(fromCombo, fieldGbc(1));

        // ---- Row 2: swap button (label column) + to currency ----
        swapButton = new JButton("⇅  Обмін");  // ⇅ Обмін
        swapButton.setFont(swapButton.getFont().deriveFont(12f));
        swapButton.setToolTipText("Поміняти валюти місцями");
        swapButton.setFocusPainted(false);
        swapButton.addActionListener(e -> swapCurrencies());
        GridBagConstraints swapGbc = labelGbc(2);
        swapGbc.fill   = GridBagConstraints.HORIZONTAL;
        swapGbc.insets = new Insets(0, 0, 7, 10);
        card.add(swapButton, swapGbc);

        toCombo = new SearchableComboBox<>(CalculatorFrame::labelOf);
        toCombo.setPreferredSize(new Dimension(0, 34));
        toCombo.addItemListener(e -> updateRatePreview());
        card.add(toCombo, fieldGbc(2));

        // ---- Row 3: rate preview ----
        ratePreviewLabel = new JLabel(" ");
        ratePreviewLabel.setFont(ratePreviewLabel.getFont().deriveFont(11.5f));
        ratePreviewLabel.setForeground(UIColor.hint());
        ratePreviewLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        GridBagConstraints rpc = spanGbc(3);
        rpc.insets = new Insets(0, 0, 10, 0);
        card.add(ratePreviewLabel, rpc);

        // ---- Row 4: convert button ----
        convertButton = new JButton("Конвертувати");
        convertButton.putClientProperty("JButton.buttonType", "primary");
        convertButton.setFont(convertButton.getFont().deriveFont(Font.BOLD, 14f));
        convertButton.setPreferredSize(new Dimension(0, 38));
        convertButton.addActionListener(e -> doConvert());
        GridBagConstraints cbc = spanGbc(4);
        cbc.insets = new Insets(0, 0, 0, 0);
        card.add(convertButton, cbc);

        // ---- Row 5: separator ----
        JPanel sep = new JPanel();
        sep.setPreferredSize(new Dimension(0, 1));
        sep.setBackground(UIColor.separator());
        GridBagConstraints sbc = spanGbc(5);
        sbc.fill   = GridBagConstraints.HORIZONTAL;
        sbc.insets = new Insets(16, 0, 12, 0);
        card.add(sep, sbc);

        // ---- Row 6: result ----
        resultLabel = new JLabel(" ");
        resultLabel.setFont(resultLabel.getFont().deriveFont(Font.BOLD, 26f));
        resultLabel.setHorizontalAlignment(SwingConstants.CENTER);
        GridBagConstraints rlc = spanGbc(6);
        rlc.insets = new Insets(0, 0, 4, 0);
        card.add(resultLabel, rlc);

        return card;
    }

    // ======================================================
    //  STATUS BAR
    // ======================================================

    private JPanel buildStatusBar() {
        usdLabel = new JLabel("USD:  --");
        usdLabel.setFont(usdLabel.getFont().deriveFont(Font.BOLD, 13f));

        eurLabel = new JLabel("EUR:  --");
        eurLabel.setFont(eurLabel.getFont().deriveFont(Font.BOLD, 13f));

        statusLabel = new JLabel(" ");
        statusLabel.setFont(statusLabel.getFont().deriveFont(11f));
        statusLabel.setForeground(UIColor.hint());

        JPanel rates = new JPanel();
        rates.setOpaque(false);
        rates.setLayout(new BoxLayout(rates, BoxLayout.X_AXIS));
        rates.add(usdLabel);
        rates.add(Box.createHorizontalStrut(24));
        rates.add(eurLabel);

        JPanel bar = new JPanel(new BorderLayout(0, 4));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIColor.separator()),
                BorderFactory.createEmptyBorder(10, 22, 10, 22)));
        bar.add(rates,       BorderLayout.NORTH);
        bar.add(statusLabel, BorderLayout.SOUTH);
        return bar;
    }

    // ======================================================
    //  LAYOUT HELPERS
    // ======================================================

    /** Constraints for the left label column. */
    private GridBagConstraints labelGbc(int row) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx   = 0;
        g.gridy   = row;
        g.weightx = 0;
        g.anchor  = GridBagConstraints.WEST;
        g.fill    = GridBagConstraints.NONE;
        g.insets  = new Insets(0, 0, 10, 14);
        return g;
    }

    /** Constraints for the right field column. */
    private GridBagConstraints fieldGbc(int row) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx   = 1;
        g.gridy   = row;
        g.weightx = 1.0;
        g.fill    = GridBagConstraints.HORIZONTAL;
        g.insets  = new Insets(0, 0, 10, 0);
        return g;
    }

    /** Constraints spanning both columns (for convert button, result, etc.). */
    private GridBagConstraints spanGbc(int row) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx     = 0;
        g.gridy     = row;
        g.gridwidth = 2;
        g.weightx   = 1.0;
        g.fill      = GridBagConstraints.HORIZONTAL;
        g.insets    = new Insets(0, 0, 0, 0);
        return g;
    }

    private JLabel lbl(String text) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(13.5f));
        return l;
    }

    // ======================================================
    //  BUSINESS LOGIC
    // ======================================================

    private void loadRatesAsync() {
        statusLabel.setText("Завантаження курсів…");
        setControls(false);
        new SwingWorker<List<ExchangeRate>, Void>() {
            @Override protected List<ExchangeRate> doInBackground() throws Exception {
                rateService.refresh();
                return rateService.getRatesSortedByPopularity();
            }
            @Override protected void done() {
                try {
                    List<ExchangeRate> rates = get();
                    fromCombo.setItems(rates);
                    toCombo.setItems(rates);
                    selectByCode(fromCombo, "UAH");
                    selectByCode(toCombo,   "USD");
                    updateQuickRates(rates);
                    statusLabel.setText("Завантажено " + rates.size()
                            + " валют. Дата: " + rates.get(0).getDate());
                } catch (Exception ex) {
                    statusLabel.setText("Помилка: " + ex.getMessage());
                } finally {
                    setControls(true);
                }
            }
        }.execute();
    }

    private void selectByCode(SearchableComboBox<ExchangeRate> combo, String code) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            ExchangeRate r = combo.getItemAt(i);
            if (r != null && code.equals(r.getCurrencyCode())) {
                combo.setSelectedItem(r);
                return;
            }
        }
    }

    private void updateQuickRates(List<ExchangeRate> rates) {
        findByCode(rates, "USD").ifPresent(
                r -> usdLabel.setText("USD:  " + fmt(r.getRate()) + " UAH"));
        findByCode(rates, "EUR").ifPresent(
                r -> eurLabel.setText("EUR:  " + fmt(r.getRate()) + " UAH"));
    }

    private void updateRatePreview() {
        ExchangeRate from = fromCombo.getSelectedTyped();
        ExchangeRate to   = toCombo.getSelectedTyped();
        if (from == null || to == null) {
            ratePreviewLabel.setText(" ");
            return;
        }
        if (from.getCurrencyCode().equals(to.getCurrencyCode())) {
            ratePreviewLabel.setText("1 " + from.getCurrencyCode()
                    + " = 1 " + to.getCurrencyCode());
            return;
        }
        try {
            BigDecimal rate = converter.convert(BigDecimal.ONE, from, to)
                    .setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
            ratePreviewLabel.setText("1 " + from.getCurrencyCode()
                    + " = " + rate.toPlainString() + " " + to.getCurrencyCode());
        } catch (Exception ex) {
            ratePreviewLabel.setText(" ");
        }
    }

    private void doConvert() {
        String raw = amountField.getText().trim().replace(",", ".").replace(" ", "").replace(" ", "");
        if (raw.isEmpty()) {
            setResult("Введіть суму", UIColor.error());
            return;
        }
        try {
            BigDecimal amount = new BigDecimal(raw);
            ExchangeRate from = fromCombo.getSelectedTyped();
            ExchangeRate to   = toCombo.getSelectedTyped();
            if (from == null || to == null) {
                setResult("Виберіть валюти зі списку", UIColor.error());
                return;
            }
            BigDecimal result = converter.convert(amount, from, to);
            String fromFlag = FLAGS.getOrDefault(from.getCurrencyCode(), "");
            String toFlag   = FLAGS.getOrDefault(to.getCurrencyCode(), "");
            setResult(
                    fromFlag + " " + amount.stripTrailingZeros().toPlainString()
                    + " " + from.getCurrencyCode()
                    + "  =  "
                    + toFlag + " " + result.stripTrailingZeros().toPlainString()
                    + " " + to.getCurrencyCode(),
                    UIColor.success());
        } catch (NumberFormatException ex) {
            setResult("Невірне число: " + raw, UIColor.error());
        } catch (IllegalArgumentException ex) {
            setResult("Помилка: " + ex.getMessage(), UIColor.error());
        }
    }

    private void setResult(String text, Color color) {
        resultLabel.setText(text);
        resultLabel.setForeground(color);
    }

    private void swapCurrencies() {
        ExchangeRate from = fromCombo.getSelectedTyped();
        ExchangeRate to   = toCombo.getSelectedTyped();
        if (from == null || to == null) return;
        fromCombo.setSelectedItem(to);
        toCombo.setSelectedItem(from);
        updateRatePreview();
    }

    private void toggleTheme() {
        darkTheme = !darkTheme;
        try {
            if (darkTheme) {
                FlatDarkLaf.setup();
                themeToggle.setText("☀");         // sun
                themeToggle.setToolTipText("Світла тема");
            } else {
                FlatLightLaf.setup();
                themeToggle.setText("🌙");   // moon
                themeToggle.setToolTipText("Темна тема");
            }
            SwingUtilities.updateComponentTreeUI(this);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void setControls(boolean enabled) {
        convertButton.setEnabled(enabled);
        swapButton.setEnabled(enabled);
        refreshButton.setEnabled(enabled);
        fromCombo.setEnabled(enabled);
        toCombo.setEnabled(enabled);
    }

    // ======================================================
    //  HELPERS
    // ======================================================

    static String labelOf(ExchangeRate r) {
        if (r == null) return "";
        String flag = FLAGS.getOrDefault(r.getCurrencyCode(), "");
        String code = r.getCurrencyCode();
        String name = r.getCurrencyName();
        return flag.isEmpty() ? code + "  " + name : flag + "  " + code + "  " + name;
    }

    private Optional<ExchangeRate> findByCode(List<ExchangeRate> list, String code) {
        return list.stream().filter(r -> code.equals(r.getCurrencyCode())).findFirst();
    }

    private String fmt(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    // ======================================================
    //  THEME-AWARE COLOURS
    // ======================================================

    static final class UIColor {
        static Color separator() {
            Color c = javax.swing.UIManager.getColor("Separator.foreground");
            return c != null ? c : new Color(200, 200, 200);
        }
        static Color hint() {
            Color c = javax.swing.UIManager.getColor("Label.disabledForeground");
            return c != null ? c : new Color(140, 140, 140);
        }
        static Color error() {
            // FlatLaf exposes error color; fallback to red
            Color c = javax.swing.UIManager.getColor("Actions.Red");
            return c != null ? c : new Color(200, 40, 40);
        }
        static Color success() {
            Color c = javax.swing.UIManager.getColor("Actions.Green");
            return c != null ? c : new Color(30, 140, 60);
        }
    }
}
