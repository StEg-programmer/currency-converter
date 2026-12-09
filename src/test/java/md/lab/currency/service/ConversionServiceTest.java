package md.lab.currency.service;

import md.lab.currency.model.ConversionResult;
import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConversionServiceTest {

    private static final LocalDate EFFECTIVE_DATE = LocalDate.of(2026, 1, 5);
    private static final RateSnapshot FIXTURE_SNAPSHOT = RateSnapshot.of(
            EFFECTIVE_DATE,
            Instant.parse("2026-01-05T12:00:00Z"),
            RateSnapshot.SOURCE_BNM,
            Map.of(
                    "EUR", new ExchangeRate("EUR", "Euro", 1, new BigDecimal("19.50")),
                    "USD", new ExchangeRate("USD", "US Dollar", 1, new BigDecimal("17.20")),
                    "JPY", new ExchangeRate("JPY", "Japanese Yen", 100, new BigDecimal("12.00"))
            )
    );

    private final ConversionService service = new ConversionService();

    @ParameterizedTest
    @CsvSource({
            "100, EUR, MDL, 1950.00",
            "195, MDL, EUR, 10.00",
            "100, EUR, USD, 113.37",
            "100, JPY, MDL, 12.00",
            "1000, JPY, EUR, 6.15",
            "100, USD, USD, 100.00",
            "10.555, EUR, EUR, 10.56",
            "10.554, EUR, EUR, 10.55"
    })
    void convertsForwardReverseCrossNominalAndSameCurrency(
            String rawAmount,
            String fromCode,
            String toCode,
            String expectedResult
    ) {
        ConversionResult result = service.convert(
                new BigDecimal(rawAmount), fromCode, toCode, FIXTURE_SNAPSHOT);

        assertEquals(new BigDecimal(expectedResult), result.result());
        assertEquals(fromCode, result.fromCode());
        assertEquals(toCode, result.toCode());
        assertEquals(EFFECTIVE_DATE, result.effectiveDate());
        assertEquals("BNM", result.source());
    }

    @Test
    void roundsHalfUpOnlyAtFinalStep() {
        RateSnapshot snapshot = RateSnapshot.of(
                EFFECTIVE_DATE,
                Instant.parse("2026-01-05T12:00:00Z"),
                RateSnapshot.SOURCE_BNM,
                Map.of(
                        "AAA", new ExchangeRate("AAA", null, 3, new BigDecimal("10.00")),
                        "BBB", new ExchangeRate("BBB", null, 1, new BigDecimal("3.00"))
                )
        );
        // 0.0045 * (10/3) / 3 = 0.005 -> HALF_UP => 0.01
        ConversionResult result = service.convert(new BigDecimal("0.0045"), "AAA", "BBB", snapshot);
        assertEquals(new BigDecimal("0.01"), result.result());
    }

    @Test
    void rejectsUnknownCurrenciesAndNonPositiveAmounts() {
        assertThrows(IllegalArgumentException.class,
                () -> service.convert(new BigDecimal("10"), "GBP", "MDL", FIXTURE_SNAPSHOT));
        assertThrows(IllegalArgumentException.class,
                () -> service.convert(new BigDecimal("10"), "MDL", "GBP", FIXTURE_SNAPSHOT));
        assertThrows(IllegalArgumentException.class,
                () -> service.convert(BigDecimal.ZERO, "EUR", "MDL", FIXTURE_SNAPSHOT));
        assertThrows(IllegalArgumentException.class,
                () -> service.convert(new BigDecimal("-5"), "EUR", "MDL", FIXTURE_SNAPSHOT));
    }
}
