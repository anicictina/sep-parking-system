package rs.sep.parking.vehicle;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.sep.parking.identity.AppUserPrincipal;
import rs.sep.parking.vehicle.VehicleDtos.CreateVehicleRequest;
import rs.sep.parking.vehicle.VehicleDtos.VehicleResponse;

/** Spec: "unos i cuvanje jednog ili vise vozila, odnosno registarskih oznaka". */
@RestController
@RequestMapping("/api/vehicles")
class VehicleController {

    private final VehicleService vehicles;

    VehicleController(VehicleService vehicles) {
        this.vehicles = vehicles;
    }

    @GetMapping
    List<VehicleResponse> list(@AuthenticationPrincipal AppUserPrincipal principal) {
        return vehicles.list(principal.id());
    }

    @PostMapping
    ResponseEntity<VehicleResponse> create(@AuthenticationPrincipal AppUserPrincipal principal,
                                           @Valid @RequestBody CreateVehicleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicles.create(principal.id(), request));
    }

    @DeleteMapping("/{vehicleId}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID vehicleId) {
        vehicles.delete(principal.id(), vehicleId);
        return ResponseEntity.noContent().build();
    }
}
