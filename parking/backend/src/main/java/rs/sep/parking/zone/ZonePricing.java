package rs.sep.parking.zone;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import org.springframework.http.HttpStatus;
import rs.sep.parking.web.ParkingApiException;

/** Pravila zone (spec: "Sistem mora spreciti pokretanje ili produzenje parking sesije suprotno pravilima
 * odabrane zone"). Cista logika bez zavisnosti od Spring konteksta ili baze, radi jednostavnog testiranja. */
public final class ZonePricing {

    private ZonePricing() {
    }

    public static void validateDuration(ParkingZone zone, int durationMinutes) {
        if (durationMinutes < zone.getMinDurationMinutes() || durationMinutes > zone.getMaxDurationMinutes()) {
            throw new ParkingApiException(HttpStatus.BAD_REQUEST, "duration_out_of_range",
                    "Duration must be between " + zone.getMinDurationMinutes() + " and " + zone.getMaxDurationMinutes()
                            + " minutes for zone " + zone.getCode() + ".");
        }
    }

    public static void validateBillingWindow(ParkingZone zone, LocalTime at) {
        if (!withinWindow(zone.getBillingStartTime(), zone.getBillingEndTime(), at)) {
            throw new ParkingApiException(HttpStatus.BAD_REQUEST, "zone_closed",
                    "Zone " + zone.getCode() + " does not accept new parking sessions at this time.");
        }
    }

    /** Spec: cena prikazana korisniku mora odgovarati iznosu koji se prosledjuje na placanje - jedina formula
     * za obracun cene, deljena izmedju pregleda cene i stvarnog pokretanja sesije. */
    public static BigDecimal priceFor(ParkingZone zone, int durationMinutes) {
        return zone.getPricePerHour()
                .multiply(BigDecimal.valueOf(durationMinutes))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private static boolean withinWindow(LocalTime start, LocalTime end, LocalTime at) {
        if (!start.isAfter(end)) {
            return !at.isBefore(start) && !at.isAfter(end);
        }
        // Prozor koji prelazi preko ponoci (npr. 22:00-06:00).
        return !at.isBefore(start) || !at.isAfter(end);
    }
}
