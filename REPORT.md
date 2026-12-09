# Lab 3 report — implementation stage (T01–T10)

1. Source: BNM (`https://www.bnm.md/en/official_exchange_rates?get_xml=1&date=DD.MM.YYYY`); official MDL reference rates, XML with `Nominal`, `CharCode`, `Name`, `Value` (dot decimal separator), and `ValCurs/@Date` in `dd.MM.yyyy`.
   - Live verification (T01, `09.12.2026`): HTTP 200 returned 40 `<Valute>` entries (e.g., `EUR=20.1454`, `USD=18.5843`, `JPY=11.5675` per `Nominal=100`).
   - Unpublished future dates (`10.12.2026`, `31.12.2030`) and pre-MDL dates (`01.01.1992`) returned HTTP 404 with empty body (`Content-Length: 0`). Historical date `01.01.1994` contained `<Nominal>0</Nominal>` for `UAK`, confirming the need for strict `nominal > 0` validation.
2. Antigravity model(s) and stages:
   - Specification clarifications & Implementation stage (`T01–T10`): Gemini 4 Hydrogen (High).
   - Tests stage (`T11–T16`): pending.
3. Correct first-attempt results:
   - Maven dependency resolution (`JavaFX 21.0.5`, `Jackson 2.18.2`, `JUnit 5.11.4`) and compilation of all 16 Java classes on JDK 21 succeeded on the first attempt.
   - Live `.\mvnw.cmd javafx:run` started the desktop window without exceptions, fetched 40 live BNM rates for `09.12.2026` (41 total with synthetic `MDL`), and persisted `~/.currency-converter/rates.json`.
   - Runtime verification script (`VerifyApp`) passed checks for live BNM fetch, acceptance-fixture conversions (`100 EUR -> 113.37 USD`, `195 MDL -> 10.00 EUR`, `100 JPY -> 12.00 MDL`, `100 USD -> 100.00 USD`), `AmountValidator` rules, holiday fallback (`EARLIER_DATE`), offline cache preservation (`CACHE_OFFERED` / `UNAVAILABLE`), corrupted cache rejection, and JavaFX `ConverterController` construction.
4. Agent errors, discrepancies and manual fixes:
   - Environment discrepancy (`T02`): `mvn` was not registered on Windows `PATH`. Resolved by locating IntelliJ IDEA's bundled Maven 3.9.9 (`C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.3\plugins\maven\lib\maven3\bin\mvn.cmd`) and generating project-local Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`).
   - UI validation edge case (`T08`): `ConverterController.updateUiState()` initially checked `!rawAmount.trim().isEmpty()`, which hid the validation error label when only whitespace was entered. Fixed to `!rawAmount.isEmpty()` and increased initial scene size from `580x520` to `640x540` so `ISO — Name` currency labels fit comfortably.
   - Verification scope note: interactive manual clicking inside the GUI window (entering amounts, clicking Swap/Convert/Refresh/Accept Cache in a live desktop session and disconnecting host network manually) was not performed by a human user during T09; backend/UI-controller flows were verified via live `javafx:run` startup + `VerifyApp` runtime checks.
5. Final specification compliance:
   - `T01–T10` implemented and compiled cleanly (`.\mvnw.cmd compile`).
   - `T11–T16` (unit tests and `mvn clean test`) pending separate tests branch.
6. Workflow deviation: specifications authored with ChatGPT, not generated through GitHub Spec Kit/Copilot. Application generation performed in Antigravity.
