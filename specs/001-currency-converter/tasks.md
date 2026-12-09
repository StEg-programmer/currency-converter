# Ordered implementation tasks
## Implementation branch only
- [x] T01 Verify BNM endpoint and XML schema; record actual observations and dependency choices.
- [x] T02 Initialize Maven Java 21 / JavaFX project, package layout, append to existing .gitignore (without overwriting); verify compile.
- [x] T03 Implement immutable models and AmountValidator.
- [x] T04 Implement ConversionService with nominal normalization and BigDecimal.
- [x] T05 Implement secure XML parser and HTTP provider with bounded timeouts.
- [x] T06 Implement persistent validated JSON cache, atomic replacement, graceful I/O failure.
- [x] T07 Implement rate orchestration, backward lookup, cache offer and error states.
- [x] T08 Implement JavaFX GUI (Russian UI, CSS styling), asynchronous loading, validation, selectors (`MDL` first, sorted by ISO code, showing name if present), Swap button, conversion, refresh, `dd.MM.yyyy` date/source/status and explicit cache acceptance button «Использовать сохранённый курс».
- [x] T09 Run application and verify online/manual scenarios, offline with and without cache, restart, invalid input, identical currencies. Record actual outcomes and failures; mark tasks only when done.
- [x] T10 Update README with actual run instructions; summarize changes. STOP before test branch; user creates PR.
## Tests branch only (after implementation PR)
- [ ] T11 Parser tests: valid fixture, nominal, empty response, malformed XML, invalid values, duplicate code, external entity rejection.
- [ ] T12 Conversion tests: forward, reverse, cross, same currency, nominal, rounding, unknown currency.
- [ ] T13 Validator tests: positive integer/decimal, comma, zero, negative, blank, letters, NaN, infinity, mixed separators.
- [ ] T14 Orchestration tests with fake provider and fixed Clock: current date, holiday fallback, timeout, malformed response, no cache, cached fallback, lookup exhaustion, unchanged cache on failure.
- [ ] T15 Cache tests with temporary directory: round-trip and new instance reload, corrupted cache, no overwrite on failure.
- [ ] T16 Run `mvn clean test`; fix genuine issues and record actual agent model, errors, manual interventions and verification in REPORT.md; update README. STOP for final PR.
