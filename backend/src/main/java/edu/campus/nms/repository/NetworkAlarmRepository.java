package edu.campus.nms.repository;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.domain.NetworkAlarm;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NetworkAlarmRepository extends JpaRepository<NetworkAlarm, Long> {

    void deleteByDeviceId(Long deviceId);

    Optional<NetworkAlarm> findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
            Long deviceId,
            String conditionKey,
            Collection<AlarmLifecycleStatus> openStatuses
    );

    long countByLifecycleStatusIn(Collection<AlarmLifecycleStatus> statuses);

    long countBySeverityAndLifecycleStatusIn(
            AlarmSeverity severity,
            Collection<AlarmLifecycleStatus> statuses
    );

    @Query(
            value = """
                    SELECT a FROM NetworkAlarm a
                    JOIN FETCH a.device d
                    WHERE (:severity IS NULL OR a.severity = :severity)
                      AND (:status IS NULL OR a.lifecycleStatus = :status)
                      AND (:deviceId IS NULL OR d.id = :deviceId)
                    ORDER BY a.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(a) FROM NetworkAlarm a
                    WHERE (:severity IS NULL OR a.severity = :severity)
                      AND (:status IS NULL OR a.lifecycleStatus = :status)
                      AND (:deviceId IS NULL OR a.device.id = :deviceId)
                    """
    )
    Page<NetworkAlarm> searchAlarms(
            @Param("severity") AlarmSeverity severity,
            @Param("status") AlarmLifecycleStatus status,
            @Param("deviceId") Long deviceId,
            Pageable pageable
    );

    List<NetworkAlarm> findByDeviceIdAndLifecycleStatusIn(
            Long deviceId,
            Collection<AlarmLifecycleStatus> statuses
    );
}
