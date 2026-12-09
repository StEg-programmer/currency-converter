package md.lab.currency.validation;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Validates and parses user-entered monetary amounts according to strict decimal grammar.
 */
public class AmountValidator {
    public static final int MAX_LENGTH = 20;
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("^[0-9]+([.,][0-9]+)?$");

    public ValidationResult validate(String rawInput) {
        if (rawInput == null) {
            return ValidationResult.invalid("Введите сумму для конвертации.");
        }

        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return ValidationResult.invalid("Введите сумму для конвертации.");
        }

        if (trimmed.length() > MAX_LENGTH) {
            return ValidationResult.invalid(
                    "Сумма слишком длинная (максимум " + MAX_LENGTH + " символов).");
        }

        if (!AMOUNT_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.invalid(
                    "Некорректный формат суммы. Используйте положительное число с точкой или запятой (например, 100.50).");
        }

        String normalized = trimmed.replace(',', '.');
        BigDecimal amount = new BigDecimal(normalized);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return ValidationResult.invalid("Сумма должна быть больше нуля.");
        }

        return ValidationResult.valid(amount);
    }

    /**
     * Parses a valid amount string or throws IllegalArgumentException with a Russian diagnostic.
     */
    public BigDecimal parse(String rawInput) {
        ValidationResult result = validate(rawInput);
        if (!result.valid()) {
            throw new IllegalArgumentException(result.errorMessage());
        }
        return result.amount();
    }

    public record ValidationResult(boolean valid, BigDecimal amount, String errorMessage) {
        public static ValidationResult valid(BigDecimal amount) {
            return new ValidationResult(true, amount, null);
        }

        public static ValidationResult invalid(String errorMessage) {
            return new ValidationResult(false, null, errorMessage);
        }
    }
}
