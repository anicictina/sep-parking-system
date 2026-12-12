package rs.sep.parking.zone;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

public final class ZoneDtos {

    private ZoneDtos() {
    }

    public record ZoneResponse(UUID id, String code, String name, String currency, BigDecimal pricePerHour,
                               int minDurationMinutes, int maxDurationMinutes, LocalTime billingStartTime,
                               LocalTime billingEndTime, int maxExtensions, boolean extensionsAllowed) {

        public static ZoneResponse from(ParkingZone zone) {
            return new ZoneResponse(zone.getId(), zone.getCode(), zone.getName(), zone.getCurrency(),
                    zone.getPricePerHour(), zone.getMinDurationMinutes(), zone.getMaxDurationMinutes(),
                    zone.getBillingStartTime(), zone.getBillingEndTime(), zone.getMaxExtensions(),
                    zone.isExtensionsAllowed());
        }
    }
}
