package edu.campus.nms.repository;

import edu.campus.nms.domain.DeviceMetric;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceMetricRepository extends JpaRepository<DeviceMetric, Long> {

    void deleteByDeviceId(Long deviceId);

    List<DeviceMetric> findByDeviceIdOrderByRecordedAtDesc(Long deviceId, Pageable pageable);

    List<DeviceMetric> findByDeviceIdAndRecordedAtAfterOrderByRecordedAtAsc(Long deviceId, Instant after);

    @Query("""
            SELECT m FROM DeviceMetric m
            JOIN FETCH m.device
            WHERE m.recordedAt >= :since
            ORDER BY m.recordedAt ASC
            """)
    List<DeviceMetric> findRecentWithDevice(@Param("since") Instant since);
}
