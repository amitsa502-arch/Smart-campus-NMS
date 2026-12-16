package edu.campus.nms.config;

import edu.campus.nms.domain.AdminUser;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.DeviceEvent;
import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.domain.UserRole;
import edu.campus.nms.repository.AdminUserRepository;
import edu.campus.nms.repository.DeviceEventRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.security.CredentialEncryptionService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Seeds initial campus accounts and sample lab devices when enabled and tables are empty.
 */
@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Bean
    public CommandLineRunner seedInitialData(
            AdminUserRepository userRepository,
            NetworkDeviceRepository deviceRepository,
            DeviceEventRepository eventRepository,
            PasswordEncoder passwordEncoder,
            CredentialEncryptionService encryptionService,
            @Value("${nms.seed.enabled:false}") boolean seedDevicesEnabled
    ) {
        return args -> {
            seedUsersIfEmpty(userRepository, passwordEncoder);
            if (seedDevicesEnabled && deviceRepository.count() == 0) {
                seedSampleCampusDevices(deviceRepository, eventRepository, encryptionService);
            }
        };
    }

    private void seedUsersIfEmpty(AdminUserRepository userRepository, PasswordEncoder passwordEncoder) {
        if (userRepository.count() > 0) {
            return;
        }
        AdminUser admin = new AdminUser();
        admin.setUsername("admin");
        admin.setEmail("admin@campus.edu");
        admin.setFullName("Campus Network Administrator");
        admin.setRole(UserRole.ROLE_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode("Admin@123"));

        AdminUser operator = new AdminUser();
        operator.setUsername("operator");
        operator.setEmail("operator@campus.edu");
        operator.setFullName("Campus NOC Operator");
        operator.setRole(UserRole.ROLE_OPERATOR);
        operator.setPasswordHash(passwordEncoder.encode("Operator@123"));

        userRepository.saveAll(List.of(admin, operator));
        log.info("Seeded default campus users (admin, operator). Change default passwords before production use.");
    }

    private void seedSampleCampusDevices(
            NetworkDeviceRepository deviceRepository,
            DeviceEventRepository eventRepository,
            CredentialEncryptionService encryptionService
    ) {
        NetworkDevice coreRouter = buildSampleDevice(
                "RTR-CORE-01", "Main Campus Core Router", "10.10.1.1",
                DeviceType.ROUTER, "Cisco", "Catalyst 8500", "Data Center Rack A1",
                ManagementProtocol.MULTI, encryptionService
        );
        NetworkDevice distSwitch = buildSampleDevice(
                "SW-ENG-01", "Engineering Block Distribution Switch", "10.10.20.2",
                DeviceType.SWITCH, "Aruba", "CX 6300M", "Engineering Building MDF",
                ManagementProtocol.SNMP, encryptionService
        );
        NetworkDevice perimeterFw = buildSampleDevice(
                "FW-EDGE-01", "Campus Perimeter Firewall", "10.10.0.254",
                DeviceType.FIREWALL, "Juniper", "SRX1500", "DMZ Rack B2",
                ManagementProtocol.NETCONF, encryptionService
        );
        NetworkDevice libraryAp = buildSampleDevice(
                "AP-LIB-01", "Central Library Wi-Fi 6E AP", "10.10.30.15",
                DeviceType.ACCESS_POINT, "Cisco", "Catalyst 9130AX", "Central Library Floor 2",
                ManagementProtocol.RESTCONF, encryptionService
        );

        List<NetworkDevice> saved = deviceRepository.saveAll(List.of(coreRouter, distSwitch, perimeterFw, libraryAp));
        DeviceEvent initEvent = new DeviceEvent();
        initEvent.setDevice(saved.get(0));
        initEvent.setEventType("INVENTORY_SEEDED");
        initEvent.setProtocol("SYSTEM");
        initEvent.setSeverity("INFO");
        initEvent.setDataSource(DataSourceType.SYSTEM);
        initEvent.setMessage("Seeded 4 sample campus network devices in explicit lab simulationMode=true.");
        eventRepository.save(initEvent);
        log.info("Seeded 4 sample campus network devices in explicit lab simulationMode=true.");
    }

    private NetworkDevice buildSampleDevice(
            String code,
            String name,
            String ip,
            DeviceType type,
            String vendor,
            String model,
            String location,
            ManagementProtocol protocol,
            CredentialEncryptionService encryptionService
    ) {
        NetworkDevice d = new NetworkDevice();
        d.setDeviceCode(code);
        d.setDeviceName(name);
        d.setIpAddress(ip);
        d.setDeviceType(type);
        d.setVendor(vendor);
        d.setModel(model);
        d.setLocation(location);
        d.setManagementProtocol(protocol);
        d.setStatus(DeviceStatus.UNKNOWN);
        d.setSimulationMode(true);
        d.setEncryptedSnmpCommunity(encryptionService.encrypt("campus-lab-ro"));
        d.setNetconfUsername("netconf-lab");
        d.setEncryptedNetconfPassword(encryptionService.encrypt("netconf-lab-pass"));
        d.setRestconfBaseUrl("https://" + ip + "/restconf");
        d.setRestconfUsername("restconf-lab");
        d.setEncryptedRestconfPassword(encryptionService.encrypt("restconf-lab-pass"));
        return d;
    }
}
