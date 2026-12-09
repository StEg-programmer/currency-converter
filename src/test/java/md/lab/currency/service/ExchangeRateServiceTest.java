package md.lab.currency.service;

import md.lab.currency.cache.RateCache;
import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateLoadResult;
import md.lab.currency.model.RateLoadState;
import md.lab.currency.model.RateSnapshot;
import md.lab.currency.provider.ExchangeRateProvider;
import md.lab.currency.provider.ProviderFetchResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExchangeRateServiceTest {

    private static final ZoneId CHISINAU = ZoneId.of("Europe/Chisinau");
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-01-07T10:00:00Z"), CHISINAU);
    private static final LocalDate TODAY = LocalDate.of(2026, 1, 7);

    @TempDir
    Path tempDir;

    @Test
    void loadsCurrentDateOnlineAndPersistsCache() {
        RateSnapshot todaySnapshot = snapshotFor(TODAY, "19.50");
        RateCache cache = new RateCache(tempDir.resolve("rates.json"));
        ExchangeRateProvider provider = date -> date.equals(TODAY)
                ? ProviderFetchResult.success(todaySnapshot)
                : ProviderFetchResult.noData("No data");

        RateLoadResult result = new ExchangeRateService(provider, cache, FIXED_CLOCK).loadLatestRates();

        assertEquals(RateLoadState.ONLINE, result.state());
        assertEquals(todaySnapshot, result.snapshot().orElseThrow());
        assertTrue(cache.load().snapshot().isPresent());
        assertEquals(TODAY, cache.load().snapshot().orElseThrow().effectiveDate());
    }

    @Test
    void fallsBackOnHolidaysAndReturnsEarlierDate() {
        LocalDate earlier = LocalDate.of(2026, 1, 5);
        RateSnapshot earlierSnapshot = snapshotFor(earlier, "19.45");
        RateCache cache = new RateCache(tempDir.resolve("rates.json"));
        List<LocalDate> requestedDates = new ArrayList<>();

        ExchangeRateProvider provider = date -> {
            requestedDates.add(date);
            if (date.equals(earlier)) {
                return ProviderFetchResult.success(earlierSnapshot);
            }
            return ProviderFetchResult.noData("No rates");
        };

        RateLoadResult result = new ExchangeRateService(provider, cache, FIXED_CLOCK).loadLatestRates();

        assertEquals(RateLoadState.EARLIER_DATE, result.state());
        assertEquals(earlier, result.snapshot().orElseThrow().effectiveDate());
        assertEquals(List.of(TODAY, TODAY.minusDays(1), earlier), requestedDates);
        assertTrue(result.message().contains("05.01.2026"));
    }

    @Test
    void stopsAfterFifteenDatesWhenLookupExhaustedAndOffersCacheIfPresent() throws IOException {
        Path cacheFile = tempDir.resolve("rates.json");
        RateCache cache = new RateCache(cacheFile);
        RateSnapshot cached = snapshotFor(LocalDate.of(2025, 12, 20), "19.10");
        cache.save(cached);
        String originalJson = Files.readString(cacheFile);

        List<LocalDate> requestedDates = new ArrayList<>();
        ExchangeRateProvider emptyProvider = date -> {
            requestedDates.add(date);
            return ProviderFetchResult.noData("Empty");
        };

        RateLoadResult resultWithCache = new ExchangeRateService(emptyProvider, cache, FIXED_CLOCK).loadLatestRates();

        assertEquals(15, requestedDates.size());
        assertEquals(TODAY, requestedDates.getFirst());
        assertEquals(TODAY.minusDays(14), requestedDates.getLast());
        assertEquals(RateLoadState.CACHE_OFFERED, resultWithCache.state());
        assertEquals(cached, resultWithCache.snapshot().orElseThrow());
        assertEquals(originalJson, Files.readString(cacheFile));

        RateCache missingCache = new RateCache(tempDir.resolve("missing.json"));
        RateLoadResult resultWithoutCache =
                new ExchangeRateService(date -> ProviderFetchResult.noData("Empty"), missingCache, FIXED_CLOCK)
                        .loadLatestRates();
        assertEquals(RateLoadState.UNAVAILABLE, resultWithoutCache.state());
        assertTrue(resultWithoutCache.snapshot().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(ProviderFetchResult.FailureKind.class)
    void offersCacheAndPreservesItWithoutBackwardLookupOnProviderFailures(
            ProviderFetchResult.FailureKind failureKind
    ) throws IOException {
        Path cacheFile = tempDir.resolve("rates.json");
        RateCache cache = new RateCache(cacheFile);
        RateSnapshot cached = snapshotFor(LocalDate.of(2026, 1, 5), "19.50");
        cache.save(cached);
        String originalJson = Files.readString(cacheFile);

        List<LocalDate> requestedDates = new ArrayList<>();
        ExchangeRateProvider failingProvider = date -> {
            requestedDates.add(date);
            return ProviderFetchResult.failure(failureKind, "Сбой провайдера: " + failureKind);
        };

        RateLoadResult withCache = new ExchangeRateService(failingProvider, cache, FIXED_CLOCK).loadLatestRates();
        assertEquals(List.of(TODAY), requestedDates);
        assertEquals(RateLoadState.CACHE_OFFERED, withCache.state());
        assertEquals(cached, withCache.snapshot().orElseThrow());
        assertEquals(originalJson, Files.readString(cacheFile));

        RateCache absentCache = new RateCache(tempDir.resolve("absent.json"));
        RateLoadResult withoutCache = new ExchangeRateService(failingProvider, absentCache, FIXED_CLOCK)
                .loadLatestRates();
        assertEquals(RateLoadState.UNAVAILABLE, withoutCache.state());
        assertTrue(withoutCache.snapshot().isEmpty());
    }

    @Test
    void usesEuropeChisinauDateAcrossUtcMidnight() {
        // 22:30 UTC on 2026-01-05 is 00:30 on 2026-01-06 in Europe/Chisinau (UTC+2 in winter)
        Clock lateNightUtc = Clock.fixed(Instant.parse("2026-01-05T22:30:00Z"), ZoneId.of("UTC"));
        LocalDate expectedChisinauDate = LocalDate.of(2026, 1, 6);
        List<LocalDate> requested = new ArrayList<>();

        ExchangeRateProvider provider = date -> {
            requested.add(date);
            return ProviderFetchResult.success(snapshotFor(expectedChisinauDate, "19.50"));
        };

        RateLoadResult result = new ExchangeRateService(
                provider, new RateCache(tempDir.resolve("tz-rates.json")), lateNightUtc).loadLatestRates();

        assertEquals(List.of(expectedChisinauDate), requested);
        assertEquals(RateLoadState.ONLINE, result.state());
    }

    private static RateSnapshot snapshotFor(LocalDate effectiveDate, String eurRate) {
        return RateSnapshot.of(
                effectiveDate,
                Instant.parse("2026-01-05T12:00:00Z"),
                RateSnapshot.SOURCE_BNM,
                Map.of("EUR", new ExchangeRate("EUR", "Euro", 1, new BigDecimal(eurRate)))
        );
    }
}
