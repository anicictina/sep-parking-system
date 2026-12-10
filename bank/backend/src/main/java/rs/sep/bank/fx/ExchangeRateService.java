package rs.sep.bank.fx;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.sep.bank.web.BankApiException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The bank's exchange rate for converting a foreign-currency amount into RSD (NBS IPS only supports RSD).
 * Rates come from the official NBS exchange rate list published by kurs.resenje.org; the bank applies its
 * selling rate ("exchange_sell") by default. Static rates can be configured for offline demos and tests.
 */
@Service
public class ExchangeRateService {

    public static final String DOMESTIC_CURRENCY = "RSD";
    private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final URI baseUri;
    private final String rateField;
    private final Duration cacheTtl;
    private final Map<String, BigDecimal> staticRates;
    private final Map<String, CachedQuote> cache = new ConcurrentHashMap<>();

    ExchangeRateService(ObjectMapper json, @Value("${bank.fx.base-url}") String baseUrl,
                        @Value("${bank.fx.rate-type}") String rateType,
                        @Value("${bank.fx.cache-ttl}") Duration cacheTtl,
                        @Value("${bank.fx.static-rates:}") String staticRates) {
        this.json = json;
        this.baseUri = URI.create(baseUrl.endsWith("/") ? baseUrl : baseUrl + "/");
        this.rateField = switch (rateType.toLowerCase(Locale.ROOT)) {
            case "sell" -> "exchange_sell";
            case "middle" -> "exchange_middle";
            case "buy" -> "exchange_buy";
            default -> throw new IllegalStateException("BANK_FX_RATE_TYPE must be sell, middle or buy");
        };
        this.cacheTtl = cacheTtl;
        this.staticRates = parseStaticRates(staticRates);
    }

    /** RSD per one unit of {@code currency}. */
    public ExchangeQuote quote(String currency) {
        if (currency == null || !CURRENCY.matcher(currency).matches()) {
            throw unsupported();
        }
        if (DOMESTIC_CURRENCY.equals(currency)) {
            return new ExchangeQuote(currency, BigDecimal.ONE, LocalDate.now(), "identity");
        }
        BigDecimal configured = staticRates.get(currency);
        if (configured != null) {
            return new ExchangeQuote(currency, configured, LocalDate.now(), "static");
        }
        var cached = cache.get(currency);
        if (cached != null && cached.fetchedAt().plus(cacheTtl).isAfter(Instant.now())) {
            return cached.quote();
        }
        var quote = fetch(currency);
        cache.put(currency, new CachedQuote(quote, Instant.now()));
        return quote;
    }

    /** Converts {@code amount} of {@code currency} to RSD, rounded half-up to 2 decimals. */
    public Conversion toRsd(BigDecimal amount, String currency) {
        var quote = quote(currency);
        BigDecimal rsd = amount.multiply(quote.rate()).setScale(2, RoundingMode.HALF_UP);
        return new Conversion(rsd, quote);
    }

    private ExchangeQuote fetch(String currency) {
        var request = HttpRequest.newBuilder(baseUri.resolve("api/v1/currencies/"
                        + currency.toLowerCase(Locale.ROOT) + "/rates/today"))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw unavailable();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
        if (response.statusCode() == 404) {
            throw unsupported();
        }
        if (response.statusCode() / 100 != 2) {
            throw unavailable();
        }
        try {
            JsonNode body = json.readTree(response.body());
            JsonNode rate = body.path(rateField);
            if (!rate.isNumber()) {
                throw unavailable();
            }
            int parity = body.path("parity").isNumber() ? body.path("parity").intValue() : 1;
            BigDecimal perUnit = BigDecimal.valueOf(rate.doubleValue())
                    .divide(BigDecimal.valueOf(Math.max(parity, 1)), 6, RoundingMode.HALF_UP);
            LocalDate date = body.path("date").isString() ? LocalDate.parse(body.path("date").stringValue())
                    : LocalDate.now();
            return new ExchangeQuote(currency, perUnit, date, "NBS kursna lista (" + rateField + ")");
        } catch (RuntimeException exception) {
            if (exception instanceof BankApiException bankApiException) {
                throw bankApiException;
            }
            throw unavailable();
        }
    }

    private static Map<String, BigDecimal> parseStaticRates(String value) {
        Map<String, BigDecimal> rates = new ConcurrentHashMap<>();
        if (value == null || value.isBlank()) {
            return rates;
        }
        for (String entry : value.split(",")) {
            String[] parts = entry.trim().split("=");
            if (parts.length != 2 || !CURRENCY.matcher(parts[0].trim()).matches()) {
                throw new IllegalStateException("BANK_FX_STATIC_RATES must look like EUR=117.5,USD=101.2");
            }
            rates.put(parts[0].trim(), new BigDecimal(parts[1].trim()));
        }
        return rates;
    }

    private static BankApiException unavailable() {
        return new BankApiException(HttpStatus.SERVICE_UNAVAILABLE, "fx_unavailable", "Exchange rate is unavailable.");
    }

    private static BankApiException unsupported() {
        return new BankApiException(HttpStatus.UNPROCESSABLE_CONTENT, "currency_not_supported",
                "Currency is not supported.");
    }

    public record ExchangeQuote(String currency, BigDecimal rate, LocalDate date, String source) {
    }

    public record Conversion(BigDecimal rsdAmount, ExchangeQuote quote) {
    }

    private record CachedQuote(ExchangeQuote quote, Instant fetchedAt) {
    }
}
