# Lab 3 report — complete (T01–T16)

1. Source: BNM (`https://www.bnm.md/en/official_exchange_rates?get_xml=1&date=DD.MM.YYYY`); official MDL reference rates, XML with `Nominal`, `CharCode`, `Name`, `Value` (dot decimal separator), and `ValCurs/@Date` in `dd.MM.yyyy`.
   - Live verification (T01, `09.12.2026`): HTTP 200 returned 40 `<Valute>` entries (e.g., `EUR=20.1454`, `USD=18.5843`, `JPY=11.5675` per `Nominal=100`).
   - Unpublished future dates (`10.12.2026`, `31.12.2030`) and pre-MDL dates (`01.01.1992`) returned HTTP 404 with empty body (`Content-Length: 0`). Historical date `01.01.1994` contained `<Nominal>0</Nominal>` for `UAK`, confirming the need for strict `nominal > 0` validation.
2. Antigravity model(s) and stages:
   - Specification clarifications & Implementation stage (`T01–T10`): Gemini 4 Hydrogen (High).
   - Tests stage (`T11–T16`): Gemini 4 Hydrogen (Medium).
3. Correct first-attempt results:
   - Maven dependency resolution (`JavaFX 21.0.5`, `Jackson 2.18.2`, `JUnit 5.11.4`) and compilation of all 16 Java classes on JDK 21 succeeded on the first attempt.
   - Live `.\mvnw.cmd javafx:run` started the desktop window without exceptions, fetched 40 live BNM rates for `09.12.2026` (41 total with synthetic `MDL`), and persisted `~/.currency-converter/rates.json`.
   - User manual testing of the desktop application succeeded (reported by user after `T01–T10`).
   - Automated unit test suites `RateCacheTest` (12), `BnmXmlParserTest` (18), `ConversionServiceTest` (10), `ExchangeRateServiceTest` (8), and `AmountValidatorTest` (35) passed on the first run; `BnmRateProviderTest` (9) passed after fixing parameter ordering.
4. Agent errors, discrepancies and manual fixes:
   - Environment discrepancy (`T02`): `mvn` was not registered on Windows `PATH`. Resolved by locating IntelliJ IDEA's bundled Maven 3.9.9 (`C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.3\plugins\maven\lib\maven3\bin\mvn.cmd`) and generating project-local Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`).
   - UI validation edge case (`T08`): `ConverterController.updateUiState()` initially checked `!rawAmount.trim().isEmpty()`, which hid the validation error label when only whitespace was entered. Fixed to `!rawAmount.isEmpty()` and increased initial scene size from `580x520` to `640x540` so `ISO — Name` currency labels fit comfortably.
   - Provider defect (`T11` / `BnmRateProvider`): `BnmRateProvider.fetch(LocalDate)` initially treated every non-200 HTTP response as `FailureKind.HTTP_ERROR`, including HTTP 404 with an empty body that BNM returns for unpublished dates. Fixed to treat `status == 404 && (body == null || body.isBlank())` as `ProviderFetchResult.NoData` (triggering backward date lookup), while keeping non-empty HTTP 404 and other HTTP error codes (`400`, `403`, `500`, `502`, `503`) as `FailureKind.HTTP_ERROR`.
   - Test bug (`T11` / `BnmRateProviderTest`): `@ParameterizedTest` `treatsOrdinaryHttpErrorsAsFailuresWithoutFallback` initially placed `@TempDir Path` before `int status`, causing `ParameterResolutionException` on 5 cases; fixed parameter order to `(int status, @TempDir Path tempDir)`.
5. Final specification compliance:
   - `T01–T16` completed.
   - Automated verification (`.\mvnw.cmd clean test`): **92 tests run, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`)**.
   - Manual verification: live GUI session tested successfully by user.
6. Workflow deviation: specifications were authored with ChatGPT, not generated through GitHub Spec Kit or Copilot. Application implementation and unit tests were performed in Antigravity.
