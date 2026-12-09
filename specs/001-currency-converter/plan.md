# Technical plan
Java 21, JavaFX, Maven, JUnit 5, Jackson JSON (or equivalent documented choice), built-in HttpClient and JAXP. Choose mutually compatible dependency versions and verify build. Standard Maven layout under package `md.lab.currency`.
## Components
- ConverterApplication / ConverterController: JavaFX controls, status and asynchronous refresh; UI thread updates only.
- AmountValidator: strict positive decimal grammar, trim whitespace, normalize comma to dot, BigDecimal; reasonable documented input length limit.
- ConversionService: amount * normalized source rate / normalized target rate; use DECIMAL128 for intermediate divisions, final scale 2 HALF_UP. Reject unknown currencies and nonpositive rates.
- ExchangeRateProvider interface: fetch(LocalDate) -> valid snapshot or typed no-data / failure result.
- BnmRateProvider: HTTPS GET `https://www.bnm.md/en/official_exchange_rates?get_xml=1&date=DD.MM.YYYY`, bounded connection/request timeouts, distinguish HTTP and network failure. Verify actual response schema before implementing; endpoint supplied in assignment, not independently verified here.
- BnmXmlParser: parse ValCurs/Valute fields (verify actual schema), Date, CharCode, Nominal, Value, optional Name; disable DTD/external entities, reject malformed/invalid/duplicate rates and invalid dates; insert MDL=1. Valid empty list is distinct from malformed XML.
- RateCache: JSON snapshot in user home `.currency-converter/rates.json`; validate on read, atomic temporary-file replacement where supported, no overwriting valid cache with failures. Cache I/O failure is nonfatal and disclosed.
- ExchangeRateService: inject provider, cache and Clock; use Europe/Chisinau; search backward only on no-data, bound lookup to 15 dates including today; offer cache on failure. Never label requested date as actual effective date; use verified response date. Distinguish online, earlier-date, offline-cache and unavailable states.
## Execution
Refresh -> service -> provider -> parser -> validate snapshot -> persist -> UI. On failure -> validated cache -> offer user choice -> UI. Conversion uses the accepted snapshot, no network request on every click.
## Build
`mvn clean test`, `mvn javafx:run`. Provide Maven Wrapper if available, otherwise document Maven prerequisite. No module-info required unless agent explicitly justifies modular setup.
## Branches
Specification branch merged first; implementation branch from updated main; tests branch from updated main after implementation PR. Do not automatically push, commit, or merge without user instruction.
