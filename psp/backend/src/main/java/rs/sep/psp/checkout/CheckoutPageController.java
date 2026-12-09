package rs.sep.psp.checkout;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the static checkout page for any token; the page itself calls {@link CheckoutController}. */
@RestController
class CheckoutPageController {

    private final String page;

    CheckoutPageController() {
        try {
            this.page = new ClassPathResource("checkout/index.html").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("checkout/index.html is missing from the classpath.", exception);
        }
    }

    @GetMapping(value = "/checkout/{token}", produces = MediaType.TEXT_HTML_VALUE)
    String page() {
        return page;
    }
}
