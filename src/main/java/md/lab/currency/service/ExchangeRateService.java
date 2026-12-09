package md.lab.currency.service;

import md.lab.currency.cache.RateCache;
import md.lab.currency.model.RateLoadResult;
import md.lab.currency.model.RateSnapshot;
import md.lab.currency.provider.BnmRateProvider;
import md.lab.currency.provider.ExchangeRateProvider;
import md.lab.currency.provider.ProviderFetchResult;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;

/**
 * Orchestrates exchange rate fetching, bounded backward date lookup, and cache fallback.
 */
public class ExchangeRateService {

    public static final ZoneId CHISINAU_ZONE = ZoneId.of("Europe/Chisinau");
    public static final int MAX_LOOKBACK_DAYS = 14;
    private static final DateTimeFormatter DISPLAY_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ExchangeRateProvider provider;
    private final RateCache cache;
    private final Clock clock;

    public ExchangeRateService() {
        this(new BnmRateProvider(), new RateCache(), Clock.system(CHISINAU_ZONE));
    }

    public ExchangeRateService(ExchangeRateProvider provider, RateCache cache, Clock clock) {
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.cache = Objects.requireNonNull(cache, "cache must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Loads the latest available rates starting from today in Europe/Chisinau,
     * searching backward up to 14 days only when the provider reports valid empty data.
     */
    public RateLoadResult loadLatestRates() {
        LocalDate today = LocalDate.now(clock.withZone(CHISINAU_ZONE));

        for (int daysBack = 0; daysBack <= MAX_LOOKBACK_DAYS; daysBack++) {
            LocalDate targetDate = today.minusDays(daysBack);
            ProviderFetchResult result = provider.fetch(targetDate);

            switch (result) {
                case ProviderFetchResult.Success success -> {
                    RateSnapshot snapshot = success.snapshot();
                    Optional<String> cacheWarning = cache.save(snapshot);
                    return buildSuccessResult(today, snapshot, cacheWarning);
                }
                case ProviderFetchResult.NoData ignored -> {
                    // Valid empty response: try preceding calendar day within bounded window.
                }
                case ProviderFetchResult.Failure failure -> {
                    return fallbackToCache(failure.message());
                }
            }
        }

        return fallbackToCache(
                "За последние 15 дней (по " + DISPLAY_DATE_FORMAT.format(today) + ") курсы BNM не найдены.");
    }

    private RateLoadResult buildSuccessResult(
            LocalDate today,
            RateSnapshot snapshot,
            Optional<String> cacheWarning
    ) {
        String effectiveFormatted = DISPLAY_DATE_FORMAT.format(snapshot.effectiveDate());
        String warningSuffix = cacheWarning.map(w -> " Внимание: " + w).orElse("");

        if (snapshot.effectiveDate().equals(today)) {
            return RateLoadResult.online(
                    snapshot,
                    "Актуальные курсы BNM на " + effectiveFormatted + " загружены." + warningSuffix);
        }

        return RateLoadResult.earlierDate(
                snapshot,
                "На " + DISPLAY_DATE_FORMAT.format(today)
                        + " курсы не опубликованы. Используются курсы BNM за более раннюю дату: "
                        + effectiveFormatted + "." + warningSuffix);
    }

    private RateLoadResult fallbackToCache(String errorMessage) {
        RateCache.CacheReadResult cached = cache.load();
        if (cached.snapshot().isPresent()) {
            RateSnapshot snapshot = cached.snapshot().get();
            String cacheDate = DISPLAY_DATE_FORMAT.format(snapshot.effectiveDate());
            return RateLoadResult.cacheOffered(
                    snapshot,
                    errorMessage + " Вы можете использовать сохранённый курс от "
                            + cacheDate + " (" + snapshot.source() + ").");
        }

        String noCacheDetail = cached.errorMessage()
                .map(err -> " Сохранённый кэш недоступен: " + err)
                .orElse(" Сохранённый кэш отсутствует.");
        return RateLoadResult.unavailable(errorMessage + noCacheDetail);
    }
}
