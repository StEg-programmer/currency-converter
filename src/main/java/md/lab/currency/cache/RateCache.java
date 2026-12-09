package md.lab.currency.cache;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Persists and validates the last known good RateSnapshot as JSON.
 */
public class RateCache {

    private final Path cacheFile;
    private final ObjectMapper objectMapper;

    public RateCache() {
        this(defaultCachePath());
    }

    public RateCache(Path cacheFile) {
        this.cacheFile = Objects.requireNonNull(cacheFile, "cacheFile must not be null");
        this.objectMapper = createObjectMapper();
    }

    public static Path defaultCachePath() {
        return Path.of(System.getProperty("user.home"), ".currency-converter", "rates.json");
    }

    public Path getCacheFile() {
        return cacheFile;
    }

    /**
     * Reads and validates the cached snapshot. Never throws on I/O or corruption.
     */
    public CacheReadResult load() {
        if (!Files.exists(cacheFile)) {
            return CacheReadResult.absent();
        }
        if (!Files.isRegularFile(cacheFile)) {
            return CacheReadResult.failed("Путь кэша не является обычным файлом: " + cacheFile);
        }

        String json;
        try {
            json = Files.readString(cacheFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return CacheReadResult.failed("Не удалось прочитать файл кэша: " + describeError(e));
        }

        if (json.isBlank()) {
            return CacheReadResult.failed("Файл кэша пуст или повреждён.");
        }

        try {
            SnapshotDto dto = objectMapper.readValue(json, SnapshotDto.class);
            RateSnapshot snapshot = toDomain(dto);
            return CacheReadResult.loaded(snapshot);
        } catch (JsonProcessingException | IllegalArgumentException | NullPointerException e) {
            return CacheReadResult.failed("Сохранённый кэш повреждён или недействителен: " + describeError(e));
        }
    }

    /**
     * Atomically writes the validated snapshot to disk. Returns an optional warning on I/O error.
     */
    public Optional<String> save(RateSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot must not be null");
        SnapshotDto dto = fromDomain(snapshot);

        String json;
        try {
            json = objectMapper.writeValueAsString(dto);
        } catch (JsonProcessingException e) {
            return Optional.of("Не удалось сериализовать кэш курсов: " + describeError(e));
        }

        Path parent = cacheFile.toAbsolutePath().getParent();
        Path tempFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
                tempFile = Files.createTempFile(parent, "rates-", ".tmp");
            } else {
                tempFile = Files.createTempFile("rates-", ".tmp");
            }

            Files.writeString(tempFile, json, StandardCharsets.UTF_8);
            try {
                Files.move(
                        tempFile,
                        cacheFile,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, cacheFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return Optional.empty();
        } catch (IOException e) {
            return Optional.of("Не удалось сохранить кэш курсов (" + describeError(e) + ").");
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temp file
                }
            }
        }
    }

    private static ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        return mapper;
    }

    private static SnapshotDto fromDomain(RateSnapshot snapshot) {
        Map<String, RateDto> rateDtos = new LinkedHashMap<>();
        for (Map.Entry<String, ExchangeRate> entry : snapshot.rates().entrySet()) {
            ExchangeRate rate = entry.getValue();
            rateDtos.put(entry.getKey(), new RateDto(
                    rate.code(),
                    rate.name(),
                    rate.nominal(),
                    rate.value().toPlainString()
            ));
        }
        return new SnapshotDto(snapshot.effectiveDate(), snapshot.fetchedAt(), snapshot.source(), rateDtos);
    }

    private static RateSnapshot toDomain(SnapshotDto dto) {
        if (dto == null) {
            throw new IllegalArgumentException("JSON object is null");
        }
        if (dto.rates() == null) {
            throw new IllegalArgumentException("Missing rates map");
        }
        Map<String, ExchangeRate> rates = new LinkedHashMap<>();
        for (Map.Entry<String, RateDto> entry : dto.rates().entrySet()) {
            RateDto rateDto = entry.getValue();
            if (rateDto == null) {
                throw new IllegalArgumentException("Null rate entry for " + entry.getKey());
            }
            if (rateDto.value() == null || rateDto.value().isBlank()) {
                throw new IllegalArgumentException("Missing value for " + entry.getKey());
            }
            BigDecimal decimalValue;
            try {
                decimalValue = new BigDecimal(rateDto.value().trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid numeric value for " + entry.getKey(), e);
            }
            ExchangeRate rate = new ExchangeRate(rateDto.code(), rateDto.name(), rateDto.nominal(), decimalValue);
            rates.put(entry.getKey(), rate);
        }
        return new RateSnapshot(dto.effectiveDate(), dto.fetchedAt(), dto.source(), rates);
    }

    private static String describeError(Exception e) {
        String message = e.getMessage();
        return (message == null || message.isBlank()) ? e.getClass().getSimpleName() : message;
    }

    public record CacheReadResult(Optional<RateSnapshot> snapshot, Optional<String> errorMessage) {
        public static CacheReadResult absent() {
            return new CacheReadResult(Optional.empty(), Optional.empty());
        }

        public static CacheReadResult loaded(RateSnapshot snapshot) {
            return new CacheReadResult(Optional.of(snapshot), Optional.empty());
        }

        public static CacheReadResult failed(String errorMessage) {
            return new CacheReadResult(Optional.empty(), Optional.of(errorMessage));
        }
    }

    private record SnapshotDto(
            LocalDate effectiveDate,
            Instant fetchedAt,
            String source,
            Map<String, RateDto> rates
    ) {
    }

    private record RateDto(
            String code,
            String name,
            int nominal,
            String value
    ) {
    }
}
