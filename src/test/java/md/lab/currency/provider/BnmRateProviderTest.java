package md.lab.currency.provider;

import com.sun.net.httpserver.HttpServer;
import md.lab.currency.cache.RateCache;
import md.lab.currency.model.RateLoadResult;
import md.lab.currency.model.RateLoadState;
import md.lab.currency.service.ExchangeRateService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class BnmRateProviderTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-01-06T10:00:00Z"), ZoneId.of("Europe/Chisinau"));

    private HttpServer server;
    private final Map<String, StubResponse> responsesByDate = new ConcurrentHashMap<>();
    private BnmRateProvider provider;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/rates", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            String dateParam = extractDateParam(query);
            StubResponse stub = responsesByDate.getOrDefault(
                    dateParam, new StubResponse(500, "Unexpected date: " + dateParam));
            byte[] bytes = stub.body().getBytes(StandardCharsets.UTF_8);
            if (bytes.length == 0) {
                exchange.sendResponseHeaders(stub.status(), -1);
            } else {
                exchange.sendResponseHeaders(stub.status(), bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
            exchange.close();
        });
        server.start();

        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/rates";
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        provider = new BnmRateProvider(client, new BnmXmlParser(), FIXED_CLOCK, endpoint);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void returnsSuccessOnHttp200WithValidXml() {
        responsesByDate.put("06.01.2026", new StubResponse(200, """
                <ValCurs Date="06.01.2026">
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute>
                </ValCurs>
                """));

        ProviderFetchResult result = provider.fetch(LocalDate.of(2026, 1, 6));
        ProviderFetchResult.Success success = assertInstanceOf(ProviderFetchResult.Success.class, result);
        assertEquals(LocalDate.of(2026, 1, 6), success.snapshot().effectiveDate());
    }

    @Test
    void treatsHttp404WithEmptyBodyAsNoDataAndTriggersEarlierDateLookup(@TempDir Path tempDir) {
        responsesByDate.put("06.01.2026", new StubResponse(404, ""));
        responsesByDate.put("05.01.2026", new StubResponse(200, """
                <ValCurs Date="05.01.2026">
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute>
                </ValCurs>
                """));

        ProviderFetchResult singleResult = provider.fetch(LocalDate.of(2026, 1, 6));
        assertInstanceOf(ProviderFetchResult.NoData.class, singleResult);

        ExchangeRateService service = new ExchangeRateService(
                provider, new RateCache(tempDir.resolve("rates.json")), FIXED_CLOCK);
        RateLoadResult loadResult = service.loadLatestRates();
        assertEquals(RateLoadState.EARLIER_DATE, loadResult.state());
        assertEquals(LocalDate.of(2026, 1, 5), loadResult.snapshot().orElseThrow().effectiveDate());
    }

    @Test
    void treatsHttp404WithNonEmptyBodyAsHttpError() {
        responsesByDate.put("06.01.2026", new StubResponse(404, "<html><body>Not Found</body></html>"));

        ProviderFetchResult result = provider.fetch(LocalDate.of(2026, 1, 6));
        ProviderFetchResult.Failure failure = assertInstanceOf(ProviderFetchResult.Failure.class, result);
        assertEquals(ProviderFetchResult.FailureKind.HTTP_ERROR, failure.kind());
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 403, 500, 502, 503})
    void treatsOrdinaryHttpErrorsAsFailuresWithoutFallback(int status, @TempDir Path tempDir) {
        responsesByDate.put("06.01.2026", new StubResponse(status, ""));
        responsesByDate.put("05.01.2026", new StubResponse(200, """
                <ValCurs Date="05.01.2026">
                  <Valute><CharCode>EUR</CharCode><Nominal>1</Nominal><Value>19.50</Value></Valute>
                </ValCurs>
                """));

        ProviderFetchResult result = provider.fetch(LocalDate.of(2026, 1, 6));
        ProviderFetchResult.Failure failure = assertInstanceOf(ProviderFetchResult.Failure.class, result);
        assertEquals(ProviderFetchResult.FailureKind.HTTP_ERROR, failure.kind());

        ExchangeRateService service = new ExchangeRateService(
                provider, new RateCache(tempDir.resolve("rates.json")), FIXED_CLOCK);
        RateLoadResult loadResult = service.loadLatestRates();
        assertEquals(RateLoadState.UNAVAILABLE, loadResult.state());
    }

    @Test
    void returnsParseErrorOnMalformedBodyWithHttp200() {
        responsesByDate.put("06.01.2026", new StubResponse(200, "<broken"));

        ProviderFetchResult result = provider.fetch(LocalDate.of(2026, 1, 6));
        ProviderFetchResult.Failure failure = assertInstanceOf(ProviderFetchResult.Failure.class, result);
        assertEquals(ProviderFetchResult.FailureKind.PARSE_ERROR, failure.kind());
    }

    private static String extractDateParam(String query) {
        if (query == null) {
            return "";
        }
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && "date".equals(kv[0])) {
                return kv[1];
            }
        }
        return "";
    }

    private record StubResponse(int status, String body) {
    }
}
