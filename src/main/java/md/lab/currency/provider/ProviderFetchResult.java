package md.lab.currency.provider;

import md.lab.currency.model.RateSnapshot;

/**
 * Typed outcome of fetching exchange rates for a single date from a provider.
 */
public sealed interface ProviderFetchResult permits
        ProviderFetchResult.Success,
        ProviderFetchResult.NoData,
        ProviderFetchResult.Failure {

    enum FailureKind {
        TIMEOUT,
        NETWORK_ERROR,
        HTTP_ERROR,
        PARSE_ERROR
    }

    record Success(RateSnapshot snapshot) implements ProviderFetchResult {
    }

    record NoData(String message) implements ProviderFetchResult {
    }

    record Failure(FailureKind kind, String message) implements ProviderFetchResult {
    }

    static ProviderFetchResult success(RateSnapshot snapshot) {
        return new Success(snapshot);
    }

    static ProviderFetchResult noData(String message) {
        return new NoData(message);
    }

    static ProviderFetchResult failure(FailureKind kind, String message) {
        return new Failure(kind, message);
    }
}
