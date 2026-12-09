package md.lab.currency.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmountValidatorTest {

    private final AmountValidator validator = new AmountValidator();

    @ParameterizedTest
    @CsvSource({
            "1, 1",
            "100, 100",
            "100.50, 100.50",
            "'100,50', 100.50",
            "'  42.125  ', 42.125",
            "0.01, 0.01",
            "'0,0001', 0.0001",
            "12345678901234567890, 12345678901234567890"
    })
    void acceptsValidPositiveDecimals(String rawInput, String expectedDecimal) {
        AmountValidator.ValidationResult result = validator.validate(rawInput);

        assertTrue(result.valid());
        assertEquals(0, new BigDecimal(expectedDecimal).compareTo(result.amount()));
        assertEquals(0, new BigDecimal(expectedDecimal).compareTo(validator.parse(rawInput)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "\t\n",
            "0",
            "0.00",
            "0,000",
            "-1",
            "-10.5",
            "+10",
            "abc",
            "10abc",
            "NaN",
            "Infinity",
            "-Infinity",
            "1e5",
            "1E-2",
            "1,234.56",
            "1.234,56",
            "1 000",
            ".5",
            "5.",
            "5,",
            "1..2",
            "1,,2",
            "123456789012345678901"
    })
    void rejectsInvalidInputs(String rawInput) {
        AmountValidator.ValidationResult result = validator.validate(rawInput);

        assertFalse(result.valid());
        assertNotNull(result.errorMessage());
        assertFalse(result.errorMessage().isBlank());
        assertThrows(IllegalArgumentException.class, () -> validator.parse(rawInput));
    }

    @Test
    void enforcesMaxLengthAfterTrim() {
        String padded20 = "   12345678901234567890   ";
        assertTrue(validator.validate(padded20).valid());
    }
}
