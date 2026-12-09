package md.lab.currency.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable result of a currency conversion.
 */
public record ConversionResult(
        BigDecimal amount,
        String fromCode,
        String toCode,
        BigDecimal result,
        LocalDate effectiveDate,
        String source
) {
    public ConversionResult {
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(fromCode, "Source currency must not be null");
        Objects.requireNonNull(toCode, "Target currency must not be null");
        Objects.requireNonNull(result, "Result must not be null");
        Objects.requireNonNull(effectiveDate, "Effective date must not be null");
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Source must not be blank");
        }
    }
}
