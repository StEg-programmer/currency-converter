# Currency converter — functional specification
## Goal
A desktop GUI converting currencies using official BNM rates. User selects currencies and enters a positive decimal amount. No login or database.
## User stories and acceptance
- US1: Select source and target from available currencies including MDL; enter amount; click Convert; see result with target code, effective rate date and BNM source. Cross-currency and reverse conversions are correct.
- US2: Invalid amounts (empty, whitespace, zero, negative, letters, NaN, infinity, scientific notation, leading/trailing/multiple separators, length > 20 characters after trim) show an understandable validation message and prevent conversion. Allowed grammar after trim: `^[0-9]+([.,][0-9]+)?$` with value strictly > 0. Button disabled until required selections and a valid amount exist and rates are available. Accept decimal dot or comma, not grouping separators.
- US3: Same currency returns the input rounded for display; no division error.
- US4: On startup and Refresh, fetch current date in Europe/Chisinau. If a valid empty response means no rates for the date, search backward up to 14 preceding calendar days. Display actual rate date and explicitly identify fallback. Never assume weekend dates are published.
- US5: On connection failure, timeout, HTTP error, malformed XML, invalid/duplicate rate entry or exhausted lookup, show an understandable error and offer last valid cached snapshot if present via a dedicated «Использовать сохранённый курс» button. User explicitly accepts cached use. If absent, show retry and disable conversion. Preserve existing valid cache on any failure.
- US6: Persist a successfully fetched and validated snapshot locally. On restart without internet, offer the saved snapshot with its date and source.
## Interface
Single window: amount field, source and target selectors, Swap button (swapping source and target currencies), Convert button, result, effective rate date (formatted `dd.MM.yyyy`), data source, status/error label, Refresh button and dedicated «Использовать сохранённый курс» button when cached fallback is offered. Currency selectors list `MDL` first followed by remaining currencies sorted by ISO code, displaying ISO code and currency name when present. No historical date picker required. Clear stale conversion result when amount/currencies/rates change. Loading state visible; HTTP work runs off JavaFX application thread. UI language Russian; currency codes ISO-style.
## Acceptance examples (synthetic rates)
EUR=19.50 MDL per unit; USD=17.20; JPY=12.00 MDL per 100 units. 100 EUR -> 113.37 USD; 195 MDL -> 10.00 EUR; 100 JPY -> 12.00 MDL; 100 USD -> 100.00 USD. These are fixtures, not live exchange rates.
## Scope exclusions
Trading, fees, historical charts, accounts, automatic transactions, authentication.
