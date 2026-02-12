package com.staffschedule.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.Locale;
import java.util.Optional;
import org.eclipse.microprofile.config.Config;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@ApplicationScoped
public class ObjectStorageProducer {

  private final Config config;

  public ObjectStorageProducer(Config config) {
    this.config = config;
  }

  @Produces
  @ApplicationScoped
  public ObjectStorage objectStorage() {
    String provider =
        config
            .getOptionalValue("staffschedule.persistence.provider", String.class)
            .orElse("memory")
            .trim()
            .toLowerCase(Locale.ROOT);

    if (!"s3".equals(provider)) {
      return new InMemoryObjectStorage();
    }

    String bucket = config.getValue("staffschedule.persistence.s3.bucket", String.class);
    Optional<String> configuredRegion =
        config
            .getOptionalValue("staffschedule.persistence.s3.region", String.class)
            .map(String::trim)
            .filter(region -> !region.isBlank());

    S3Client s3Client =
        configuredRegion
            .map(region -> S3Client.builder().region(Region.of(region)).build())
            .orElseGet(() -> S3Client.builder().build());
    return new S3ObjectStorage(s3Client, bucket);
  }
}
