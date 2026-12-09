package md.lab.currency.model;

import java.util.Objects;
import java.util.Optional;

/**
 * Result of rate orchestration containing state, optional snapshot, and a user-facing diagnostic.
 */
public record RateLoadResult(
        RateLoadState state,
        Optional<RateSnapshot> snapshot,
        String message
) {
    public RateLoadResult {
        Objects.requireNonNull(state, "State must not be null");
        Objects.requireNonNull(snapshot, "Snapshot optional must not be null");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Diagnostic message must not be blank");
        }
        if (state == RateLoadState.UNAVAILABLE && snapshot.isPresent()) {
            throw new IllegalArgumentException("UNAVAILABLE result cannot carry a snapshot");
        }
        if (state != RateLoadState.UNAVAILABLE && snapshot.isEmpty()) {
            throw new IllegalArgumentException("State " + state + " requires a snapshot");
        }
    }

    public static RateLoadResult online(RateSnapshot snapshot, String message) {
        return new RateLoadResult(RateLoadState.ONLINE, Optional.of(snapshot), message);
    }

    public static RateLoadResult earlierDate(RateSnapshot snapshot, String message) {
        return new RateLoadResult(RateLoadState.EARLIER_DATE, Optional.of(snapshot), message);
    }

    public static RateLoadResult cacheOffered(RateSnapshot snapshot, String message) {
        return new RateLoadResult(RateLoadState.CACHE_OFFERED, Optional.of(snapshot), message);
    }

    public static RateLoadResult unavailable(String message) {
        return new RateLoadResult(RateLoadState.UNAVAILABLE, Optional.empty(), message);
    }
}
