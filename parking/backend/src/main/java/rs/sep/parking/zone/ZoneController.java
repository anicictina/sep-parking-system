package rs.sep.parking.zone;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.parking.zone.ZoneDtos.ZoneResponse;

/** Spec: "pregled dostupnih parking zona i parking lokacija sa informacijama o ceni, dozvoljenom trajanju i
 * pravilima parkiranja". Javna ruta - pregled cenovnika ne zahteva prijavu. */
@RestController
@RequestMapping("/api/zones")
class ZoneController {

    private final ZoneService zones;

    ZoneController(ZoneService zones) {
        this.zones = zones;
    }

    @GetMapping
    List<ZoneResponse> list() {
        return zones.listActive();
    }
}
