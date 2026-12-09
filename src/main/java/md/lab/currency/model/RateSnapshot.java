package md.lab.currency.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable validated snapshot of exchange rates for a specific effective date.
 */
public record RateSnapshot(
        LocalDate effectiveDate,
        Instant fetchedAt,
        String source,
        Map<String, ExchangeRate> rates
) {
    public static final String SOURCE_BNM = "BNM";

    public RateSnapshot {
        Objects.requireNonNull(effectiveDate, "Effective date must not be null");
        Objects.requireNonNull(fetchedAt, "Fetched timestamp must not be null");
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Source must not be blank");
        }
        source = source.trim();

        Objects.requireNonNull(rates, "Rates map must not be null");
        Map<String, ExchangeRate> copy = new LinkedHashMap<>();
        for (Map.Entry<String, ExchangeRate> entry : rates.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "Rate key must not be null");
            ExchangeRate rate = Objects.requireNonNull(entry.getValue(), "Rate value must not be null");
            if (!key.equals(rate.code())) {
                throw new IllegalArgumentException(
                        "Map key '" + key + "' does not match rate code '" + rate.code() + "'");
            }
            copy.put(key, rate);
        }

        ExchangeRate mdl = copy.get("MDL");
        if (mdl == null) {
            throw new IllegalArgumentException("Snapshot must include synthetic MDL rate");
        }
        if (mdl.nominal() != 1 || mdl.value().compareTo(BigDecimal.ONE) != 0) {
            throw new IllegalArgumentException("MDL rate must have nominal=1 and value=1");
        }

        boolean hasForeignRate = copy.keySet().stream().anyMatch(code -> !"MDL".equals(code));
        if (!hasForeignRate) {
            throw new IllegalArgumentException("Snapshot must contain at least one foreign currency rate");
        }

        rates = Collections.unmodifiableMap(copy);
    }

    /**
     * Builds a validated snapshot, inserting the synthetic MDL rate if absent.
     */
    public static RateSnapshot of(
            LocalDate effectiveDate,
            Instant fetchedAt,
            String source,
            Map<String, ExchangeRate> inputRates
    ) {
        Objects.requireNonNull(inputRates, "Rates map must not be null");
        Map<String, ExchangeRate> withMdl = new LinkedHashMap<>(inputRates);
        withMdl.putIfAbsent("MDL", ExchangeRate.mdl());
        return new RateSnapshot(effectiveDate, fetchedAt, source, withMdl);
    }

    /**
     * Returns currencies sorted with MDL first followed by remaining codes alphabetically.
     */
    public List<ExchangeRate> sortedRates() {
        List<ExchangeRate> list = new ArrayList<>(rates.values());
        list.sort(Comparator
                .comparing((ExchangeRate r) -> !"MDL".equals(r.code()))
                .thenComparing(ExchangeRate::code));
        return Collections.unmodifiableList(list);
    }
}
