package rs.sep.parking.zone;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParkingZoneRepository extends JpaRepository<ParkingZone, UUID> {

    List<ParkingZone> findByActiveTrueOrderByCodeAsc();

    Optional<ParkingZone> findByIdAndActiveTrue(UUID id);
}
