package com.staffschedule.persistence;

import com.staffschedule.auth.AuthenticatedUser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

@ApplicationScoped
public class VersionedScheduleService {

    private static final Logger LOGGER = Logger.getLogger(VersionedScheduleService.class.getName());

    @Inject
    SchedulePersistenceRepository scheduleRepository;

    @Inject
    JsonCodec jsonCodec;

    public ScheduleUpdateResult updateSchedule(
            AuthenticatedUser user,
            Map<String, Integer> scheduleUpdates,
            String expectedVersion) {
        
        String companyId = user.company();
        String username = user.username();
        
        try {
            // Read current schedule with version
            Optional<ObjectStorage.ObjectVersion> current = 
                scheduleRepository.findByCompanyAndUsernameWithVersion(companyId, username);
            
            if (current.isEmpty()) {
                LOGGER.info("Creating new schedule for user: " + username + " in company: " + companyId);
                UserScheduleDocument newDocument = new UserScheduleDocument(scheduleUpdates);
                scheduleRepository.saveByCompanyAndUsername(companyId, username, newDocument);
                return new ScheduleUpdateResult(ResultType.CREATED, newDocument, null);
            }
            
            // Verify version matches if provided
            if (expectedVersion != null && !expectedVersion.equals(current.get().version())) {
                LOGGER.warning("Version mismatch for schedule update. Expected: " + expectedVersion + 
                             ", Current: " + current.get().version());
                return new ScheduleUpdateResult(ResultType.CONFLICT, null, "Schedule was modified by another user");
            }
            
            // Update with version check
            UserScheduleDocument currentSchedule = 
                jsonCodec.decode(current.get().data(), UserScheduleDocument.class);
            UserScheduleDocument updatedDocument = 
                new UserScheduleDocument(mergeSchedules(currentSchedule.minutesByIsoDate(), scheduleUpdates));
            scheduleRepository.saveByCompanyAndUsernameWithVersionCheck(
                companyId, username, updatedDocument, expectedVersion);
            
            LOGGER.info("Successfully updated schedule for user: " + username);
            return new ScheduleUpdateResult(ResultType.UPDATED, updatedDocument, null);
            
        } catch (ConcurrentModificationException e) {
            LOGGER.warning("Concurrent modification detected for schedule update: " + e.getMessage());
            return new ScheduleUpdateResult(ResultType.CONFLICT, null, "Schedule was modified by another user. Please refresh and try again.");
        } catch (Exception e) {
            LOGGER.severe("Unexpected error updating schedule: " + e.getMessage());
            return new ScheduleUpdateResult(ResultType.ERROR, null, "Internal error: " + e.getMessage());
        }
    }

    public Optional<VersionedSchedule> getScheduleWithVersion(AuthenticatedUser user) {
        Optional<ObjectStorage.ObjectVersion> objectVersion = 
            scheduleRepository.findByCompanyAndUsernameWithVersion(user.company(), user.username());
        
        return objectVersion.map(ov -> {
            UserScheduleDocument schedule = jsonCodec.decode(ov.data(), UserScheduleDocument.class);
            return new VersionedSchedule(schedule, ov.version());
        });
    }

    private Map<String, Integer> mergeSchedules(
            Map<String, Integer> current, 
            Map<String, Integer> updates) {
        
        Map<String, Integer> merged = new java.util.HashMap<>(current);
        merged.putAll(updates);
        return merged;
    }

    public record VersionedSchedule(UserScheduleDocument schedule, String version) {}
    
    public enum ResultType { CREATED, UPDATED, CONFLICT, ERROR }
    
    public static class ScheduleUpdateResult {
        private final ResultType type;
        private final UserScheduleDocument schedule;
        private final String errorMessage;
        
        private ScheduleUpdateResult(ResultType type, UserScheduleDocument schedule, String errorMessage) {
            this.type = type;
            this.schedule = schedule;
            this.errorMessage = errorMessage;
        }
        
        public boolean isSuccess() {
            return type == ResultType.CREATED || type == ResultType.UPDATED;
        }
        
        public boolean isConflict() {
            return type == ResultType.CONFLICT;
        }
        
        public boolean isError() {
            return type == ResultType.ERROR;
        }
        
        public UserScheduleDocument getSchedule() {
            return schedule;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
        
        public ResultType getType() {
            return type;
        }
    }
}