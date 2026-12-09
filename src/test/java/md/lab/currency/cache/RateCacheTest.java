package md.lab.currency.cache;

import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateCacheTest {

    @TempDir
    Path tempDir;

    @Test
    void roundTripsSnapshotAndReloadsFromNewInstance() {
        Path cacheFile = tempDir.resolve("nested").resolve("rates.json");
        RateSnapshot original = RateSnapshot.of(
                LocalDate.of(2026, 1, 5),
                Instant.parse("2026-01-05T12:00:00Z"),
                RateSnapshot.SOURCE_BNM,
                Map.of(
                        "EUR", new ExchangeRate("EUR", "Euro", 1, new BigDecimal("19.5000")),
                        "JPY", new ExchangeRate("JPY", "Japanese Yen", 100, new BigDecimal("12.0000"))
                )
        );

        RateCache writer = new RateCache(cacheFile);
        Optional<String> warning = writer.save(original);
        assertTrue(warning.isEmpty());
        assertTrue(Files.exists(cacheFile));

        RateCache reader = new RateCache(cacheFile);
        RateCache.CacheReadResult loaded = reader.load();
        assertTrue(loaded.errorMessage().isEmpty());
        assertTrue(loaded.snapshot().isPresent());
        assertEquals(original, loaded.snapshot().get());
    }

    @Test
    void returnsAbsentResultWhenCacheFileDoesNotExist() {
        RateCache cache = new RateCache(tempDir.resolve("missing.json"));
        RateCache.CacheReadResult result = cache.load();

        assertTrue(result.snapshot().isEmpty());
        assertTrue(result.errorMessage().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "{not-json",
            "{\"effectiveDate\":\"2026-01-05\"}",
            "{\"effectiveDate\":\"2026-01-05\",\"fetchedAt\":\"2026-01-05T12:00:00Z\",\"source\":\"BNM\",\"rates\":{}}",
            "{\"effectiveDate\":\"2026-01-05\",\"fetchedAt\":\"2026-01-05T12:00:00Z\",\"source\":\"BNM\",\"rates\":{\"MDL\":{\"code\":\"MDL\",\"nominal\":1,\"value\":\"1\"}}}",
            "{\"effectiveDate\":\"2026-01-05\",\"fetchedAt\":\"2026-01-05T12:00:00Z\",\"source\":\"BNM\",\"rates\":{\"EUR\":{\"code\":\"EUR\",\"nominal\":1,\"value\":\"-19.50\"},\"MDL\":{\"code\":\"MDL\",\"nominal\":1,\"value\":\"1\"}}}",
            "{\"effectiveDate\":\"2026-01-05\",\"fetchedAt\":\"2026-01-05T12:00:00Z\",\"source\":\"BNM\",\"rates\":{\"EUR\":{\"code\":\"EUR\",\"nominal\":1,\"value\":\"19.50\"},\"MDL\":{\"code\":\"MDL\",\"nominal\":10,\"value\":\"1\"}}}",
            "{\"effectiveDate\":\"2026-01-05\",\"fetchedAt\":\"2026-01-05T12:00:00Z\",\"source\":\"BNM\",\"extra\":1,\"rates\":{\"EUR\":{\"code\":\"EUR\",\"nominal\":1,\"value\":\"19.50\"},\"MDL\":{\"code\":\"MDL\",\"nominal\":1,\"value\":\"1\"}}}"
    })
    void rejectsCorruptedOrInvalidCachePayloads(String payload) throws IOException {
        Path cacheFile = tempDir.resolve("corrupt.json");
        Files.writeString(cacheFile, payload, StandardCharsets.UTF_8);

        RateCache cache = new RateCache(cacheFile);
        RateCache.CacheReadResult result = cache.load();

        assertTrue(result.snapshot().isEmpty());
        assertTrue(result.errorMessage().isPresent());
    }

    @Test
    void handlesNonFileCachePathGracefullyWithoutThrowing() throws IOException {
        Path directoryInsteadOfFile = Files.createDirectory(tempDir.resolve("dir-cache"));
        RateCache cache = new RateCache(directoryInsteadOfFile);

        RateCache.CacheReadResult readResult = cache.load();
        assertTrue(readResult.snapshot().isEmpty());
        assertTrue(readResult.errorMessage().isPresent());

        RateSnapshot snapshot = RateSnapshot.of(
                LocalDate.of(2026, 1, 5),
                Instant.parse("2026-01-05T12:00:00Z"),
                RateSnapshot.SOURCE_BNM,
                Map.of("EUR", new ExchangeRate("EUR", "Euro", 1, new BigDecimal("19.50")))
        );
        Optional<String> saveWarning = cache.save(snapshot);
        assertTrue(saveWarning.isPresent());
    }
}
