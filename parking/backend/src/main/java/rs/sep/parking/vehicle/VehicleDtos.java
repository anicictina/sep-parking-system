package rs.sep.parking.vehicle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

final class VehicleDtos {

    private VehicleDtos() {
    }

    record CreateVehicleRequest(@NotBlank @Size(max = 16) String licensePlate) {
    }

    record VehicleResponse(UUID id, String licensePlate, Instant createdAt) {

        static VehicleResponse from(Vehicle vehicle) {
            return new VehicleResponse(vehicle.getId(), vehicle.getLicensePlate(), vehicle.getCreatedAt());
        }
    }
}
