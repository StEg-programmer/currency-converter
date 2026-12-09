# Data model
- ExchangeRate: code (unique uppercase three letters), name (optional; displayed alongside ISO code when present), nominal (positive integer), value (positive BigDecimal in MDL per nominal). normalizedRate = value / nominal. MDL synthetic entry nominal=1, value=1.
- RateSnapshot: effectiveDate (LocalDate), fetchedAt (Instant), source (BNM), rates (immutable mapping code -> ExchangeRate). Nonempty foreign rate set required; validate all fields. JSON decimal values may be encoded as strings to preserve precision.
- RateLoadResult: state ONLINE / EARLIER_DATE / CACHE_OFFERED / UNAVAILABLE; optional snapshot; user-readable diagnostic. CACHE_OFFERED is not active until accepted.
- ConversionResult: amount, fromCode, toCode, result, effectiveDate, source.
Example cache (synthetic):
```json
{"effectiveDate":"2026-01-05","fetchedAt":"2026-01-05T12:00:00Z","source":"BNM","rates":{"EUR":{"code":"EUR","nominal":1,"value":"19.50"},"MDL":{"code":"MDL","nominal":1,"value":"1"}}}
```
