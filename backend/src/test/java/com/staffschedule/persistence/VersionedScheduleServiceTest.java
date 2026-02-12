package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.staffschedule.auth.AuthenticatedUser;
import com.staffschedule.persistence.VersionedScheduleService.VersionedSchedule;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VersionedScheduleServiceTest {

    private InMemoryObjectStorage storage;
    private VersionedScheduleService service;
    private JsonCodec jsonCodec;
    private PersistenceKeyLayout keyLayout;
    private SchedulePersistenceRepository repository;
    private AuthenticatedUser testUser;

    @BeforeEach
    void setUp() {
        storage = new InMemoryObjectStorage();
        jsonCodec = new JsonCodec();
        keyLayout = new PersistenceKeyLayout();
        repository = new SchedulePersistenceRepository(storage, jsonCodec, keyLayout);
        service = new VersionedScheduleService();
        
        // Use reflection to inject dependencies for testing
        try {
            var field = service.getClass().getDeclaredField("scheduleRepository");
            field.setAccessible(true);
            field.set(service, repository);
            
            var codecField = service.getClass().getDeclaredField("jsonCodec");
            codecField.setAccessible(true);
            codecField.set(service, jsonCodec);
        } catch (Exception e) {
            throw new RuntimeException("Failed to inject dependencies", e);
        }
        
        testUser = new AuthenticatedUser("test-company", "testuser", "user");
    }

    @Test
    void createNewScheduleWhenNotExists() {
        Map<String, Integer> scheduleData = Map.of("2026-02-09", 480);
        
        VersionedScheduleService.ScheduleUpdateResult result = 
            service.updateSchedule(testUser, scheduleData, null);
        
        assertTrue(result.isSuccess());
        assertEquals(VersionedScheduleService.ResultType.CREATED, result.getType());
        assertNotNull(result.getSchedule());
        assertEquals(480, result.getSchedule().minutesByIsoDate().get("2026-02-09"));
    }

    @Test
    void updateScheduleWithCorrectVersion() {
        // Create initial schedule
        Map<String, Integer> initialData = Map.of("2026-02-09", 480);
        service.updateSchedule(testUser, initialData, null);
        
        // Get the version
        Optional<VersionedSchedule> versionedSchedule = service.getScheduleWithVersion(testUser);
        assertTrue(versionedSchedule.isPresent());
        String version = versionedSchedule.get().version();
        
        // Update with correct version
        Map<String, Integer> updatedData = Map.of("2026-02-09", 420, "2026-02-10", 480);
        VersionedScheduleService.ScheduleUpdateResult result = 
            service.updateSchedule(testUser, updatedData, version);
        
        assertTrue(result.isSuccess());
        assertEquals(VersionedScheduleService.ResultType.UPDATED, result.getType());
        assertEquals(420, result.getSchedule().minutesByIsoDate().get("2026-02-09"));
        assertEquals(480, result.getSchedule().minutesByIsoDate().get("2026-02-10"));
    }

    @Test
    void conflictWhenUpdatingWithWrongVersion() {
        // Create initial schedule
        Map<String, Integer> initialData = Map.of("2026-02-09", 480);
        service.updateSchedule(testUser, initialData, null);
        
        // Try to update with wrong version
        Map<String, Integer> updatedData = Map.of("2026-02-09", 420);
        VersionedScheduleService.ScheduleUpdateResult result = 
            service.updateSchedule(testUser, updatedData, "wrong-version");
        
        assertTrue(result.isConflict());
        assertEquals(VersionedScheduleService.ResultType.CONFLICT, result.getType());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    void getScheduleWithVersionReturnsCorrectData() {
        // Create initial schedule
        Map<String, Integer> initialData = Map.of("2026-02-09", 480);
        service.updateSchedule(testUser, initialData, null);
        
        // Get schedule with version
        Optional<VersionedSchedule> versionedSchedule = service.getScheduleWithVersion(testUser);
        
        assertTrue(versionedSchedule.isPresent());
        VersionedSchedule schedule = versionedSchedule.get();
        assertEquals(480, schedule.schedule().minutesByIsoDate().get("2026-02-09"));
        assertNotNull(schedule.version());
    }
}