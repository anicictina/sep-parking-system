package rs.sep.bank.fx;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.sep.bank.web.BankApiException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExchangeRateServiceTest {

    private HttpServer server;
    private final AtomicInteger requests = new AtomicInteger();

    @BeforeEach
    void startFakeRateApi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/currencies/eur/rates/today", exchange -> {
            requests.incrementAndGet();
            respond(exchange, 200, """
                    {"code":"EUR","date":"2026-12-10","parity":1,"exchange_buy":117.3198,
                     "exchange_middle":117.6728,"exchange_sell":118.0258}""");
        });
        server.createContext("/api/v1/currencies/jpy/rates/today", exchange -> respond(exchange, 200, """
                {"code":"JPY","date":"2026-12-10","parity":100,"exchange_middle":70.5,"exchange_sell":71.0}"""));
        server.createContext("/api/v1/currencies/xyz/rates/today", exchange -> respond(exchange, 404, "{}"));
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void convertsWithTheBankSellingRateAndRoundsToTwoDecimals() {
        var conversion = service("sell", "").toRsd(new BigDecimal("2.50"), "EUR");

        assertThat(conversion.quote().rate()).isEqualByComparingTo("118.0258");
        assertThat(conversion.rsdAmount()).isEqualByComparingTo("295.06");
        assertThat(conversion.rsdAmount().scale()).isEqualTo(2);
    }

    @Test
    void canUseTheMiddleRate() {
        assertThat(service("middle", "").quote("EUR").rate()).isEqualByComparingTo("117.6728");
    }

    @Test
    void dividesByParity() {
        assertThat(service("sell", "").quote("JPY").rate()).isEqualByComparingTo("0.71");
    }

    @Test
    void doesNotConvertRsd() {
        var conversion = service("sell", "").toRsd(new BigDecimal("150.0000"), "RSD");
        assertThat(conversion.rsdAmount()).isEqualByComparingTo("150.00");
        assertThat(requests).hasValue(0);
    }

    @Test
    void cachesRates() {
        var service = service("sell", "");
        service.quote("EUR");
        service.quote("EUR");
        assertThat(requests).hasValue(1);
    }

    @Test
    void staticRatesTakePrecedence() {
        assertThat(service("sell", "EUR=117.5,USD=101").quote("EUR").rate()).isEqualByComparingTo("117.5");
        assertThat(requests).hasValue(0);
    }

    @Test
    void reportsUnsupportedCurrencies() {
        assertThatThrownBy(() -> service("sell", "").quote("XYZ"))
                .isInstanceOfSatisfying(BankApiException.class,
                        error -> assertThat(error.code()).isEqualTo("currency_not_supported"));
    }

    @Test
    void reportsAnUnreachableRateApi() {
        var unreachable = new ExchangeRateService(JsonMapper.builder().build(), "http://127.0.0.1:1", "sell",
                Duration.ofMinutes(10), "");
        assertThatThrownBy(() -> unreachable.quote("EUR"))
                .isInstanceOfSatisfying(BankApiException.class,
                        error -> assertThat(error.code()).isEqualTo("fx_unavailable"));
    }

    private ExchangeRateService service(String rateType, String staticRates) {
        return new ExchangeRateService(JsonMapper.builder().build(),
                "http://127.0.0.1:" + server.getAddress().getPort(), rateType, Duration.ofMinutes(10), staticRates);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
