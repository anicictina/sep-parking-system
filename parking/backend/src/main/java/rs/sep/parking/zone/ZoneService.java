package rs.sep.parking.zone;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.sep.parking.web.ParkingApiException;
import rs.sep.parking.zone.ZoneDtos.ZoneResponse;

@Service
public class ZoneService {

    private final ParkingZoneRepository zones;
    private final Clock clock;

    ZoneService(ParkingZoneRepository zones, Clock clock) {
        this.zones = zones;
        this.clock = clock;
    }

    public List<ZoneResponse> listActive() {
        return zones.findByActiveTrueOrderByCodeAsc().stream().map(ZoneResponse::from).toList();
    }

    public ParkingZone requireActiveZone(UUID zoneId) {
        return zones.findByIdAndActiveTrue(zoneId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "zone_not_found", "Zone was not found."));
    }

    /** Za prikaz postojecih sesija cija zona je u medjuvremenu mogla postati neaktivna; za pokretanje nove
     * sesije uvek koristi {@link #requireActiveZone}. */
    public ParkingZone requireZone(UUID zoneId) {
        return zones.findById(zoneId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "zone_not_found", "Zone was not found."));
    }

    /** Validira trajanje i radno vreme naplate u odnosu na trenutni trenutak i vraca iznos za naplatu. */
    public BigDecimal validateAndPrice(ParkingZone zone, int durationMinutes) {
        ZonePricing.validateDuration(zone, durationMinutes);
        ZonePricing.validateBillingWindow(zone, LocalTime.now(clock));
        return ZonePricing.priceFor(zone, durationMinutes);
    }
}
