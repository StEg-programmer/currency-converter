package md.lab.currency.provider;

import java.time.LocalDate;

/**
 * Abstraction for fetching official exchange rates for a specific date.
 */
public interface ExchangeRateProvider {

    ProviderFetchResult fetch(LocalDate date);
}
