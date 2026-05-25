package ua.karazin.cb22.calc.model;

/**
 * Перерахування найбільш уживаних валют для калькулятора.
 * Використовується як зручний довідник кодів та назв українською.
 */
public enum Currency {
    UAH("UAH", "Гривня"),
    USD("USD", "Долар США"),
    EUR("EUR", "Євро"),
    GBP("GBP", "Фунт стерлінгів"),
    PLN("PLN", "Польський злотий"),
    CHF("CHF", "Швейцарський франк"),
    CAD("CAD", "Канадський долар"),
    JPY("JPY", "Японська єна"),
    CZK("CZK", "Чеська крона"),
    CNY("CNY", "Юань Женьміньбі"),
    TRY("TRY", "Турецька ліра");

    private final String code;
    private final String displayName;

    Currency(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Currency fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Currency code must not be null");
        }
        for (Currency c : values()) {
            if (c.code.equalsIgnoreCase(code)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Unknown currency code: " + code);
    }

    @Override
    public String toString() {
        return code + " -- " + displayName;
    }
}
