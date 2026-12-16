package edu.campus.nms.repository;

import edu.campus.nms.domain.DeviceEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceEventRepository extends JpaRepository<DeviceEvent, Long> {

    @Modifying
    @Query("UPDATE DeviceEvent e SET e.device = null WHERE e.device.id = :deviceId")
    void detachDevice(@Param("deviceId") Long deviceId);

    @Query(
            value = """
                    SELECT e FROM DeviceEvent e
                    LEFT JOIN FETCH e.device d
                    WHERE (:deviceId IS NULL OR d.id = :deviceId)
                    ORDER BY e.occurredAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(e) FROM DeviceEvent e
                    WHERE (:deviceId IS NULL OR e.device.id = :deviceId)
                    """
    )
    Page<DeviceEvent> findRecentEvents(@Param("deviceId") Long deviceId, Pageable pageable);
}
