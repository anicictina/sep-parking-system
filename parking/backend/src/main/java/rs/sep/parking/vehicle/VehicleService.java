package rs.sep.parking.vehicle;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import rs.sep.parking.vehicle.VehicleDtos.CreateVehicleRequest;
import rs.sep.parking.vehicle.VehicleDtos.VehicleResponse;
import rs.sep.parking.web.ParkingApiException;

@Service
class VehicleService {

    private final VehicleRepository vehicles;

    VehicleService(VehicleRepository vehicles) {
        this.vehicles = vehicles;
    }

    List<VehicleResponse> list(UUID userId) {
        return vehicles.findByUserIdOrderByCreatedAtDesc(userId).stream().map(VehicleResponse::from).toList();
    }

    VehicleResponse create(UUID userId, CreateVehicleRequest request) {
        String normalized;
        try {
            normalized = Vehicle.normalize(request.licensePlate());
        } catch (IllegalArgumentException exception) {
            throw new ParkingApiException(HttpStatus.BAD_REQUEST, "invalid_license_plate",
                    "License plate must be 2-16 characters (letters, digits, hyphens).");
        }
        if (vehicles.existsByUserIdAndLicensePlate(userId, normalized)) {
            throw new ParkingApiException(HttpStatus.CONFLICT, "vehicle_already_registered",
                    "This license plate is already registered to your account.");
        }
        return VehicleResponse.from(vehicles.save(Vehicle.register(userId, request.licensePlate())));
    }

    void delete(UUID userId, UUID vehicleId) {
        var vehicle = vehicles.findByIdAndUserId(vehicleId, userId)
                .orElseThrow(() -> new ParkingApiException(HttpStatus.NOT_FOUND, "vehicle_not_found",
                        "Vehicle was not found."));
        vehicles.delete(vehicle);
    }
}
