package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.staffschedule.auth.AuthenticatedUser;
import com.staffschedule.auth.UserAccount;
import com.staffschedule.auth.UserAccountPersistenceRepository;
import com.staffschedule.auth.UserAccountPersistenceRepository.PersistedUserAccount;
import com.staffschedule.auth.UserAccountPersistenceRepository.UserAccountDocument;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PersistenceLayerVerificationTest {

    private InMemoryObjectStorage storage;
    private JsonCodec jsonCodec;
    private PersistenceKeyLayout keyLayout;
    private SchedulePersistenceRepository scheduleRepository;
    private UserAccountPersistenceRepository userAccountRepository;
    private DataMigrationHelper migrationHelper;

    @BeforeEach
    void setUp() {
        storage = new InMemoryObjectStorage();
        jsonCodec = new JsonCodec();
        keyLayout = new PersistenceKeyLayout();
        scheduleRepository = new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);
        userAccountRepository = new UserAccountPersistenceRepository(storage, jsonCodec, keyLayout, null);
        migrationHelper = new DataMigrationHelper();
        
        // Inject dependencies using reflection for testing
        injectDependencies(migrationHelper, storage, jsonCodec, keyLayout);
    }

    @SuppressWarnings("unchecked")
    private void injectDependencies(Object target, Object... dependencies) {
        Class<?>[] paramTypes = new Class[dependencies.length];
        for (int i = 0; i < dependencies.length; i++) {
            paramTypes[i] = dependencies[i].getClass();
        }
        
        try {
            var field = target.getClass().getDeclaredField("objectStorage");
            field.setAccessible(true);
            field.set(target, dependencies[0]);
            
            var codecField = target.getClass().getDeclaredField("jsonCodec");
            codecField.setAccessible(true);
            codecField.set(target, dependencies[1]);
            
            var layoutField = target.getClass().getDeclaredField("keyLayout");
            layoutField.setAccessible(true);
            layoutField.set(target, dependencies[2]);
        } catch (Exception e) {
            throw new RuntimeException("Failed to inject dependencies", e);
        }
    }

    @Test
    void verifySchedulePersistenceAcrossApplicationRestarts() {
        String companyId = "restart-test-company";
        String username = "restart-user";
        UserScheduleDocument originalSchedule = new UserScheduleDocument(Map.of(
                "2026-02-09", 480,
                "2026-02-10", 420,
                "2026-02-11", 480));

        // Simulate application restart by creating new repository instances
        SchedulePersistenceRepository originalRepo = scheduleRepository;
        
        // Save schedule in first "application instance"
        originalRepo.saveByCompanyAndUsername(companyId, username, originalSchedule);

        // Simulate restart: create new repository instances with same storage
        SchedulePersistenceRepository restartedRepository = 
            new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);

        // Verify schedule can be retrieved after "restart"
        Optional<UserScheduleDocument> retrieved = 
            restartedRepository.findByCompanyAndUsername(companyId, username);

        assertTrue(retrieved.isPresent(), "Schedule should persist across application restarts");
        UserScheduleDocument retrievedSchedule = retrieved.get();
        assertEquals(originalSchedule.minutesByIsoDate(), retrievedSchedule.minutesByIsoDate());
    }

    @Test
    void verifyUserPersistenceAcrossApplicationRestarts() {
        String companyId = "user-restart-company";
        List<UserAccount> originalUsers = List.of(
                new UserAccount(companyId, "admin", "hashed-admin-password", "admin"),
                new UserAccount(companyId, "user1", "hashed-user-password", "user"),
                new UserAccount(companyId, "user2", "hashed-user2-password", "user")
        );

        // Save users in first "application instance"
        userAccountRepository.saveUsersForCompany(companyId, originalUsers);

        // Simulate restart: create new repository instance with same storage
        UserAccountPersistenceRepository restartedRepository = 
            new UserAccountPersistenceRepository(storage, jsonCodec, keyLayout, null);

        // Verify users can be retrieved after "restart"
        Optional<UserAccount> retrievedAdmin = 
            restartedRepository.findByCompanyAndUsername(companyId, "admin");
        Optional<UserAccount> retrievedUser1 = 
            restartedRepository.findByCompanyAndUsername(companyId, "user1");

        assertTrue(retrievedAdmin.isPresent());
        assertTrue(retrievedUser1.isPresent());
        assertEquals("admin", retrievedAdmin.get().role());
        assertEquals("user", retrievedUser1.get().role());
    }

    @Test
    void verifyTenantIsolation() {
        String company1 = "isolation-company-1";
        String company2 = "isolation-company-2";
        String sameUsername = "sameuser";

        UserScheduleDocument schedule1 = new UserScheduleDocument(Map.of("2026-02-09", 480));
        UserScheduleDocument schedule2 = new UserScheduleDocument(Map.of("2026-02-09", 420));

        // Create repositories for different companies
        SchedulePersistenceRepository repo1 = 
            new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);
        SchedulePersistenceRepository repo2 = 
            new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);

        // Save schedules for different companies
        repo1.saveByCompanyAndUsername(company1, sameUsername, schedule1);
        repo2.saveByCompanyAndUsername(company2, sameUsername, schedule2);

        // Verify isolation using a fresh repository
        SchedulePersistenceRepository verificationRepo = 
            new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);

        Optional<UserScheduleDocument> fromCompany1 = 
            verificationRepo.findByCompanyAndUsername(company1, sameUsername);
        Optional<UserScheduleDocument> fromCompany2 = 
            verificationRepo.findByCompanyAndUsername(company2, sameUsername);

        assertTrue(fromCompany1.isPresent());
        assertTrue(fromCompany2.isPresent());
        assertEquals(480, fromCompany1.get().minutesByIsoDate().get("2026-02-09"));
        assertEquals(420, fromCompany2.get().minutesByIsoDate().get("2026-02-09"));
    }

    @Test
    void verifyDataMigrationHelperBootstrapsData() {
        String companyId = "bootstrap-company";
        List<UserAccount> users = List.of(
                new UserAccount(companyId, "admin", "hashed-admin", "admin")
        );

        // Bootstrap data
        migrationHelper.bootstrapCompanyData(companyId, users);

        // Verify data exists after bootstrap
        assertTrue(migrationHelper.validateDataIntegrity(companyId));
        
        // Verify we can read the bootstrapped data
        Optional<ObjectStorage.ObjectVersion> versionedData = 
            userAccountRepository.findUsersForCompanyWithVersion(companyId);
        
        assertTrue(versionedData.isPresent());
        UserAccountDocument document = jsonCodec.decode(
                versionedData.get().data(), UserAccountDocument.class);
        assertEquals(1, document.users().length);
        assertEquals("admin", document.users()[0].username());
    }

    @Test
    void verifyVersionedOperationsMaintainDataIntegrity() {
        String companyId = "integrity-company";
        String username = "integrity-user";
        
        UserScheduleDocument original = new UserScheduleDocument(Map.of("2026-02-09", 480));
        scheduleRepository.saveByCompanyAndUsername(companyId, username, original);

        // Read with version
        Optional<ObjectStorage.ObjectVersion> versioned = 
            scheduleRepository.findByCompanyAndUsernameWithVersion(companyId, username);
        assertTrue(versioned.isPresent());
        String originalVersion = versioned.get().version();

        // Update with version check
        UserScheduleDocument updated = new UserScheduleDocument(Map.of("2026-02-09", 420, "2026-02-10", 480));
        scheduleRepository.saveByCompanyAndUsernameWithVersionCheck(companyId, username, updated, originalVersion);

        // Verify data integrity after versioned update
        Optional<UserScheduleDocument> finalSchedule = 
            scheduleRepository.findByCompanyAndUsername(companyId, username);
        assertTrue(finalSchedule.isPresent());
        assertEquals(420, finalSchedule.get().minutesByIsoDate().get("2026-02-09"));
        assertEquals(480, finalSchedule.get().minutesByIsoDate().get("2026-02-10"));
    }
}