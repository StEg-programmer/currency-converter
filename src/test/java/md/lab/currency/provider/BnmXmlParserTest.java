package md.lab.currency.provider;

import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BnmXmlParserTest {

    private static final Instant FETCHED_AT = Instant.parse("2026-01-05T12:00:00Z");
    private final BnmXmlParser parser = new BnmXmlParser();

    @Test
    void parsesValidFixtureWithNominalAndInsertsMdl() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <ValCurs Date="05.01.2026" name="Official exchange rate">
                  <Valute ID="47">
                    <NumCode>978</NumCode>
                    <CharCode>EUR</CharCode>
                    <Nominal>1</Nominal>
                    <Name>Euro</Name>
                    <Value>19.5000</Value>
                  </Valute>
                  <Valute ID="25">
                    <NumCode>392</NumCode>
                    <CharCode>JPY</CharCode>
                    <Nominal>100</Nominal>
                    <Name>Japanese Yen</Name>
                    <Value>12.0000</Value>
                  </Valute>
                </ValCurs>
                """;

        Optional<RateSnapshot> parsed = parser.parse(xml, FETCHED_AT);
        assertTrue(parsed.isPresent());

        RateSnapshot snapshot = parsed.get();
        assertEquals(LocalDate.of(2026, 1, 5), snapshot.effectiveDate());
        assertEquals(FETCHED_AT, snapshot.fetchedAt());
        assertEquals("BNM", snapshot.source());
        assertEquals(3, snapshot.rates().size());

        ExchangeRate mdl = snapshot.rates().get("MDL");
        assertEquals(1, mdl.nominal());
        assertEquals(BigDecimal.ONE, mdl.value());

        ExchangeRate jpy = snapshot.rates().get("JPY");
        assertEquals(100, jpy.nominal());
        assertEquals(new BigDecimal("12.0000"), jpy.value());
        assertEquals(0, new BigDecimal("0.12").compareTo(jpy.normalizedRate()));

        List<String> sortedCodes = snapshot.sortedRates().stream().map(ExchangeRate::code).toList();
        assertEquals(List.of("MDL", "EUR", "JPY"), sortedCodes);
    }

    @Test
    void returnsEmptyForValidEmptyValCurs() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <ValCurs Date="05.01.2026" name="Official exchange rate"/>
                """;

        Optional<RateSnapshot> parsed = parser.parse(xml, FETCHED_AT);
        assertTrue(parsed.isEmpty());
    }

    @Test
    void rejectsMalformedXmlAndBlankInput() {
        assertThrows(BnmXmlParseException.class, () -> parser.parse("", FETCHED_AT));
        assertThrows(BnmXmlParseException.class, () -> parser.parse("   ", FETCHED_AT));
        assertThrows(BnmXmlParseException.class, () -> parser.parse("<ValCurs Date=\"05.01.2026\">", FETCHED_AT));
        assertThrows(BnmXmlParseException.class, () -> parser.parse("<OtherRoot Date=\"05.01.2026\"/>", FETCHED_AT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<ValCurs Date=\"31.02.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"2026-01-05\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EU</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>eur</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>0</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>-1</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>ten</Nominal><Value>19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>0</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>-19.50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19,50</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>abc</Value></Valute></ValCurs>",
            "<ValCurs Date=\"05.01.2026\"><Valute><CharCode>EUR</CharCode><Nominal>1</Nominal></Valute></ValCurs>"
    })
    void rejectsInvalidDatesAndInvalidValuteValues(String xml) {
        assertThrows(BnmXmlParseException.class, () -> parser.parse(xml, FETCHED_AT));
    }

    @Test
    void rejectsDuplicateCurrencyCodeAndExplicitMdl() {
        String duplicateXml = """
                <ValCurs Date="05.01.2026">
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute>
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.60</Value></Valute>
                </ValCurs>
                """;
        assertThrows(BnmXmlParseException.class, () -> parser.parse(duplicateXml, FETCHED_AT));

        String mdlXml = """
                <ValCurs Date="05.01.2026">
                  <Valute><CharCode>MDL</CharCode><Nominal>1</Nominal><Value>1.00</Value></Valute>
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute>
                </ValCurs>
                """;
        assertThrows(BnmXmlParseException.class, () -> parser.parse(mdlXml, FETCHED_AT));
    }

    @Test
    void rejectsDtdAndExternalEntityInjection() {
        String xxeXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE ValCurs [
                  <!ENTITY xxe SYSTEM "file:///etc/passwd">
                ]>
                <ValCurs Date="05.01.2026">
                  <Valute>
                    <CharCode>EUR</CharCode>
                    <Nominal>1</Nominal>
                    <Name>&xxe;</Name>
                    <Value>19.50</Value>
                  </Valute>
                </ValCurs>
                """;
        assertThrows(BnmXmlParseException.class, () -> parser.parse(xxeXml, FETCHED_AT));
    }
}
