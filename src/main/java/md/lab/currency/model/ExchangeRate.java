package md.lab.currency.model;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable representation of an official exchange rate relative to MDL.
 */
public record ExchangeRate(
        String code,
        String name,
        int nominal,
        BigDecimal value
) {
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z]{3}$");

    public ExchangeRate {
        Objects.requireNonNull(code, "Currency code must not be null");
        String trimmedCode = code.trim();
        if (!CODE_PATTERN.matcher(trimmedCode).matches()) {
            throw new IllegalArgumentException("Invalid currency code: " + code);
        }
        code = trimmedCode;

        if (name != null) {
            String trimmedName = name.trim();
            name = trimmedName.isEmpty() ? null : trimmedName;
        }

        if (nominal <= 0) {
            throw new IllegalArgumentException("Nominal must be positive: " + nominal);
        }

        Objects.requireNonNull(value, "Exchange rate value must not be null");
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Exchange rate value must be positive: " + value);
        }
    }

    /**
     * Creates the synthetic MDL base currency rate (1 MDL = 1 MDL).
     */
    public static ExchangeRate mdl() {
        return new ExchangeRate("MDL", "Moldovan Leu", 1, BigDecimal.ONE);
    }

    /**
     * Returns the rate normalized to 1 unit of the currency in MDL.
     */
    public BigDecimal normalizedRate() {
        return value.divide(BigDecimal.valueOf(nominal), MathContext.DECIMAL128);
    }

    /**
     * Formats the currency for UI selectors: ISO code and optional name.
     */
    public String displayLabel() {
        return name != null ? code + " — " + name : code;
    }
}
