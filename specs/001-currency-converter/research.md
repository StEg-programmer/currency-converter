# Decision record
- BNM selected because it publishes official Moldovan leu reference rates; no API key expected according to assignment. XML endpoint and schema require live verification by implementation agent. No claim that live endpoint has been tested yet.
- JavaFX desktop chosen over web to avoid a separate server. Maven for reproducible dependencies and tests.
- BigDecimal prevents binary floating-point money errors; normalize nominal before cross conversion.
- JSON file instead of database: one snapshot, minimal infrastructure. Save only valid snapshots and disclose stale rates.
- Clock/provider/cache injection permits deterministic tests with no network.
- Backward lookup limited to 14 preceding days to avoid unbounded network calls; this is a design decision, not a requirement of BNM.
- No-data distinguished from HTTP/parse errors to prevent masking failures as holidays.
