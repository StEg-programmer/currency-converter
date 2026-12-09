# Technical plan
Java 21, JavaFX, Maven, JUnit 5, Jackson JSON (or equivalent documented choice), built-in HttpClient and JAXP. Choose stable, mutually compatible dependency versions for Java 21 and verify build. Standard Maven layout under package `md.lab.currency`.
## Components
- ConverterApplication / ConverterController: JavaFX controls styled with CSS, Swap button, dedicated «Использовать сохранённый курс» cache-acceptance button, currencies sorted with `MDL` first then by ISO code (showing ISO code and name when available), dates formatted `dd.MM.yyyy`, status and asynchronous refresh; UI thread updates only.
- AmountValidator: trim whitespace, enforce maximum length of 20 characters after trim, strict positive decimal grammar `^[0-9]+([.,][0-9]+)?$`, normalize comma to dot, parse to BigDecimal and require value > 0.
- ConversionService: `amount * normalizedSourceRate / normalizedTargetRate`; use `BigDecimal` with `DECIMAL128` for intermediate calculations, round only the final display result to scale 2 `HALF_UP`. Reject unknown currencies and nonpositive rates.
- ExchangeRateProvider interface: fetch(LocalDate) -> valid snapshot or typed no-data / failure result.
- BnmRateProvider: HTTPS GET `https://www.bnm.md/en/official_exchange_rates?get_xml=1&date=DD.MM.YYYY`, connection timeout 5 seconds, request timeout 10 seconds, distinguish HTTP and network failure. Verify actual response schema before implementing; endpoint supplied in assignment, not independently verified here.
- BnmXmlParser: parse ValCurs/Valute fields (verify actual schema), Date, CharCode, Nominal, Value, optional Name; disable DTD/external entities, reject the entire XML snapshot if any rate entry is malformed/invalid/duplicate or if the date is invalid; insert MDL=1. Valid empty list is distinct from malformed XML.
- RateCache: JSON snapshot in user home `.currency-converter/rates.json`; validate on read, atomic temporary-file replacement where supported, no overwriting valid cache with failures. Cache I/O failure is nonfatal and disclosed.
- ExchangeRateService: inject provider, cache and Clock; use Europe/Chisinau; search backward only on no-data, bound lookup to 15 dates including today; offer cache on failure. Never label requested date as actual effective date; use verified response date. Distinguish online, earlier-date, offline-cache and unavailable states.
## Execution
Refresh -> service -> provider -> parser -> validate snapshot -> persist -> UI. On failure -> validated cache -> offer user choice -> UI. Conversion uses the accepted snapshot, no network request on every click.
## Build
`mvn clean test`, `mvn javafx:run`. Provide Maven Wrapper if available, otherwise document Maven prerequisite. No module-info required unless agent explicitly justifies modular setup.
## Branches
Specification branch merged first; implementation branch from updated main; tests branch from updated main after implementation PR. Do not automatically push, commit, or merge without user instruction.
