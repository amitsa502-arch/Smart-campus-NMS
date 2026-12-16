package edu.campus.nms.repository;

import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NetworkDeviceRepository extends JpaRepository<NetworkDevice, Long> {

    boolean existsByIpAddress(String ipAddress);
    boolean existsByDeviceCode(String deviceCode);
    Optional<NetworkDevice> findByIpAddress(String ipAddress);
    long countByStatus(DeviceStatus status);

    @Query("""
            SELECT d FROM NetworkDevice d
            WHERE (:status IS NULL OR d.status = :status)
              AND (:deviceType IS NULL OR d.deviceType = :deviceType)
              AND (:protocol IS NULL OR d.managementProtocol = :protocol)
              AND (:search IS NULL OR LOWER(d.deviceName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.ipAddress) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.vendor) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.location) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.deviceCode) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<NetworkDevice> searchDevices(
            @Param("status") DeviceStatus status,
            @Param("deviceType") DeviceType deviceType,
            @Param("protocol") ManagementProtocol protocol,
            @Param("search") String search,
            Pageable pageable
    );
}
