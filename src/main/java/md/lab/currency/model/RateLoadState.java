package md.lab.currency.model;

/**
 * Outcome state of loading exchange rates.
 */
public enum RateLoadState {
    ONLINE,
    EARLIER_DATE,
    CACHE_OFFERED,
    UNAVAILABLE
}
