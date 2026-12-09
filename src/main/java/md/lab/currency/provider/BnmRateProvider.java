package md.lab.currency.provider;

import md.lab.currency.model.RateSnapshot;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;

/**
 * Fetches official BNM XML rates over HTTPS with bounded connection and request timeouts.
 */
public class BnmRateProvider implements ExchangeRateProvider {

    public static final String DEFAULT_ENDPOINT = "https://www.bnm.md/en/official_exchange_rates";
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private static final DateTimeFormatter QUERY_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final HttpClient httpClient;
    private final BnmXmlParser parser;
    private final Clock clock;
    private final String endpointBaseUrl;

    public BnmRateProvider() {
        this(
                HttpClient.newBuilder()
                        .connectTimeout(CONNECT_TIMEOUT)
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build(),
                new BnmXmlParser(),
                Clock.systemUTC(),
                DEFAULT_ENDPOINT
        );
    }

    public BnmRateProvider(
            HttpClient httpClient,
            BnmXmlParser parser,
            Clock clock,
            String endpointBaseUrl
    ) {
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient must not be null");
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (endpointBaseUrl == null || endpointBaseUrl.isBlank()) {
            throw new IllegalArgumentException("endpointBaseUrl must not be blank");
        }
        this.endpointBaseUrl = endpointBaseUrl;
    }

    @Override
    public ProviderFetchResult fetch(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        String formattedDate = QUERY_DATE_FORMAT.format(date);
        URI uri = URI.create(endpointBaseUrl + "?get_xml=1&date=" + formattedDate);

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/xml, text/xml")
                .GET()
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            return ProviderFetchResult.failure(
                    ProviderFetchResult.FailureKind.TIMEOUT,
                    "Превышено время ожидания ответа от BNM (" + REQUEST_TIMEOUT.toSeconds() + " с).");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ProviderFetchResult.failure(
                    ProviderFetchResult.FailureKind.NETWORK_ERROR,
                    "Запрос курсов BNM был прерван.");
        } catch (IOException e) {
            return ProviderFetchResult.failure(
                    ProviderFetchResult.FailureKind.NETWORK_ERROR,
                    "Не удалось подключиться к серверу BNM: " + describeIoError(e));
        }

        int status = response.statusCode();
        String body = response.body();
        if (status == 404 && (body == null || body.isBlank())) {
            return ProviderFetchResult.noData(
                    "На дату " + formattedDate + " курсы BNM не опубликованы.");
        }
        if (status != 200) {
            return ProviderFetchResult.failure(
                    ProviderFetchResult.FailureKind.HTTP_ERROR,
                    "Сервер BNM вернул HTTP-статус " + status + " для даты " + formattedDate + ".");
        }

        try {
            Optional<RateSnapshot> parsed = parser.parse(body, clock.instant());
            return parsed
                    .map(ProviderFetchResult::success)
                    .orElseGet(() -> ProviderFetchResult.noData(
                            "На дату " + formattedDate + " курсы BNM не опубликованы."));
        } catch (BnmXmlParseException e) {
            return ProviderFetchResult.failure(
                    ProviderFetchResult.FailureKind.PARSE_ERROR,
                    e.getMessage());
        }
    }

    private String describeIoError(IOException e) {
        String message = e.getMessage();
        return (message == null || message.isBlank()) ? e.getClass().getSimpleName() : message;
    }
}
