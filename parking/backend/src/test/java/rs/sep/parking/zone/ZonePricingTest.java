package rs.sep.parking.zone;

import java.math.BigDecimal;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import rs.sep.parking.web.ParkingApiException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZonePricingTest {

    private static final ParkingZone ZONE_1 = new ParkingZone("ZONA-1", "Zona 1 - Centar", "RSD",
            new BigDecimal("120.0000"), 30, 180, LocalTime.of(7, 0), LocalTime.of(21, 0), 2, true, true);

    private static final ParkingZone OVERNIGHT_ZONE = new ParkingZone("ZONA-N", "Nocna zona", "RSD",
            new BigDecimal("60.0000"), 30, 180, LocalTime.of(22, 0), LocalTime.of(6, 0), 0, false, true);

    @Test
    void pricesProportionallyToDuration() {
        assertThat(ZonePricing.priceFor(ZONE_1, 60)).isEqualByComparingTo("120.00");
        assertThat(ZonePricing.priceFor(ZONE_1, 30)).isEqualByComparingTo("60.00");
        assertThat(ZonePricing.priceFor(ZONE_1, 90)).isEqualByComparingTo("180.00");
    }

    @Test
    void roundsToTwoDecimalsHalfUp() {
        // 120.00 / 60 * 25 = 50.00 exactly; 45 minutes = 90.00 exactly - use a price that forces rounding.
        ParkingZone oddPrice = new ParkingZone("ZONA-X", "Test", "RSD", new BigDecimal("100.00"), 1, 180,
                LocalTime.of(0, 0), LocalTime.of(23, 59), 0, false, true);
        assertThat(ZonePricing.priceFor(oddPrice, 10)).isEqualByComparingTo("16.67");
    }

    @Test
    void acceptsDurationWithinBounds() {
        ZonePricing.validateDuration(ZONE_1, 30);
        ZonePricing.validateDuration(ZONE_1, 180);
        ZonePricing.validateDuration(ZONE_1, 90);
    }

    @Test
    void rejectsDurationOutsideBounds() {
        assertThatThrownBy(() -> ZonePricing.validateDuration(ZONE_1, 29))
                .isInstanceOf(ParkingApiException.class);
        assertThatThrownBy(() -> ZonePricing.validateDuration(ZONE_1, 181))
                .isInstanceOf(ParkingApiException.class);
    }

    @Test
    void acceptsStartWithinBillingWindow() {
        ZonePricing.validateBillingWindow(ZONE_1, LocalTime.of(7, 0));
        ZonePricing.validateBillingWindow(ZONE_1, LocalTime.of(14, 30));
        ZonePricing.validateBillingWindow(ZONE_1, LocalTime.of(21, 0));
    }

    @Test
    void rejectsStartOutsideBillingWindow() {
        assertThatThrownBy(() -> ZonePricing.validateBillingWindow(ZONE_1, LocalTime.of(6, 59)))
                .isInstanceOf(ParkingApiException.class);
        assertThatThrownBy(() -> ZonePricing.validateBillingWindow(ZONE_1, LocalTime.of(21, 1)))
                .isInstanceOf(ParkingApiException.class);
    }

    @Test
    void handlesBillingWindowsThatWrapPastMidnight() {
        ZonePricing.validateBillingWindow(OVERNIGHT_ZONE, LocalTime.of(23, 0));
        ZonePricing.validateBillingWindow(OVERNIGHT_ZONE, LocalTime.of(1, 0));
        assertThatThrownBy(() -> ZonePricing.validateBillingWindow(OVERNIGHT_ZONE, LocalTime.of(12, 0)))
                .isInstanceOf(ParkingApiException.class);
    }
}
