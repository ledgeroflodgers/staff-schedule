package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

@Testcontainers
class S3PersistenceIntegrationTest {

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(
            DockerImageName.parse("localstack/localstack:3.4"))
            .withServices(LocalStackContainer.Service.S3);

    private S3Client s3Client;
    private S3ObjectStorage s3ObjectStorage;
    private JsonCodec jsonCodec;
    private PersistenceKeyLayout keyLayout;
    private SchedulePersistenceRepository scheduleRepository;

    @BeforeEach
    void setUp() {
        // Create S3 client connected to LocalStack
        s3Client = S3Client.builder()
                .endpointOverride(localstack.getEndpoint())
                .region(Region.of(localstack.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(localstack.getAccessKey(), localstack.getSecretKey())))
                .build();

        // Create test bucket
        String bucketName = "test-bucket";
        s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());

        // Initialize persistence components
        s3ObjectStorage = new S3ObjectStorage(s3Client, bucketName);
        jsonCodec = new JsonCodec();
        keyLayout = new PersistenceKeyLayout();
        scheduleRepository = new SchedulePersistenceRepository(s3ObjectStorage, jsonCodec, keyLayout);
    }

    @AfterEach
    void tearDown() {
        if (s3Client != null) {
            s3Client.close();
        }
    }

    @Test
    void schedulePersistenceRoundTripThroughS3() {
        String companyId = "test-company";
        String username = "testuser";
        UserScheduleDocument originalDocument = new UserScheduleDocument(Map.of(
                "2026-02-09", 480,
                "2026-02-10", 420,
                "2026-02-11", 480));

        // Save to S3
        scheduleRepository.saveByCompanyAndUsername(companyId, username, originalDocument);

        // Read from S3
        Optional<UserScheduleDocument> retrieved = scheduleRepository.findByCompanyAndUsername(companyId, username);

        // Verify
        assertTrue(retrieved.isPresent(), "Schedule document should be found");
        UserScheduleDocument retrievedDocument = retrieved.get();
        assertEquals(originalDocument.minutesByIsoDate(), retrievedDocument.minutesByIsoDate());
    }

    @Test
    void versionedReadAndWrite() {
        String companyId = "versioned-company";
        String username = "versionuser";
        UserScheduleDocument originalDocument = new UserScheduleDocument(Map.of("2026-02-09", 480));

        // Save original document
        scheduleRepository.saveByCompanyAndUsername(companyId, username, originalDocument);

        // Read with version
        Optional<ObjectStorage.ObjectVersion> versionedRead = scheduleRepository.findByCompanyAndUsernameWithVersion(companyId, username);
        assertTrue(versionedRead.isPresent(), "Versioned read should succeed");
        
        ObjectStorage.ObjectVersion objectVersion = versionedRead.get();
        assertNotNull(objectVersion.version(), "Version should be present");
        assertEquals(originalDocument.minutesByIsoDate(), jsonCodec.decode(objectVersion.data(), UserScheduleDocument.class).minutesByIsoDate());
    }

    @Test
    void nonExistentKeyReturnsEmpty() {
        Optional<UserScheduleDocument> result = scheduleRepository.findByCompanyAndUsername("nonexistent", "user");
        assertFalse(result.isPresent(), "Non-existent key should return empty");
    }

    @Test
    void companyIsolation() {
        String company1 = "company1";
        String company2 = "company2";
        String username = "sameuser";
        
        UserScheduleDocument doc1 = new UserScheduleDocument(Map.of("2026-02-09", 480));
        UserScheduleDocument doc2 = new UserScheduleDocument(Map.of("2026-02-09", 420));

        // Save for different companies
        scheduleRepository.saveByCompanyAndUsername(company1, username, doc1);
        scheduleRepository.saveByCompanyAndUsername(company2, username, doc2);

        // Verify isolation
        Optional<UserScheduleDocument> fromCompany1 = scheduleRepository.findByCompanyAndUsername(company1, username);
        Optional<UserScheduleDocument> fromCompany2 = scheduleRepository.findByCompanyAndUsername(company2, username);

        assertTrue(fromCompany1.isPresent());
        assertTrue(fromCompany2.isPresent());
        assertEquals(480, fromCompany1.get().minutesByIsoDate().get("2026-02-09"));
        assertEquals(420, fromCompany2.get().minutesByIsoDate().get("2026-02-09"));
    }
}