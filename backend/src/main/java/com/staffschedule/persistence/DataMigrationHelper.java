package com.staffschedule.persistence;

import com.staffschedule.auth.UserAccount;
import com.staffschedule.auth.UserAccountPersistenceRepository.PersistedUserAccount;
import com.staffschedule.auth.UserAccountPersistenceRepository.UserAccountDocument;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

@ApplicationScoped
public class DataMigrationHelper {

    private static final Logger LOGGER = Logger.getLogger(DataMigrationHelper.class.getName());

    @Inject
    ObjectStorage objectStorage;
    
    @Inject
    JsonCodec jsonCodec;
    
    @Inject
    PersistenceKeyLayout keyLayout;

    public void bootstrapCompanyData(String companyId, List<UserAccount> users) {
        LOGGER.info("Bootstrapping data for company: " + companyId);
        
        String normalizedCompanyId = normalized(companyId);
        
        // Bootstrap users
        if (!objectStorage.read(keyLayout.usersKey(normalizedCompanyId)).isPresent()) {
            LOGGER.info("Creating initial user data for company: " + companyId);
            UserAccountDocument document = new UserAccountDocument(
                users.stream()
                    .map(user -> new PersistedUserAccount(normalized(user.username()), user.passwordHash(), user.role()))
                    .toArray(PersistedUserAccount[]::new));
            objectStorage.write(keyLayout.usersKey(normalizedCompanyId), jsonCodec.encode(document));
        }
    }

    public void migrateFromInMemoryIfNeeded(String companyId, List<UserAccount> inMemoryUsers) {
        String normalizedCompanyId = normalized(companyId);
        String usersKey = keyLayout.usersKey(normalizedCompanyId);
        
        if (objectStorage.read(usersKey).isPresent()) {
            LOGGER.info("Data already exists for company: " + companyId + ", skipping migration");
            return;
        }
        
        LOGGER.info("Migrating in-memory data to S3 for company: " + companyId);
        bootstrapCompanyData(companyId, inMemoryUsers);
    }

    public boolean validateDataIntegrity(String companyId) {
        String normalizedCompanyId = normalized(companyId);
        String usersKey = keyLayout.usersKey(normalizedCompanyId);
        
        try {
            return objectStorage.read(usersKey).isPresent();
        } catch (Exception e) {
            LOGGER.warning("Data integrity check failed for company " + companyId + ": " + e.getMessage());
            return false;
        }
    }

    private static String normalized(String rawValue) {
        return rawValue.trim().toLowerCase(Locale.ROOT);
    }
}