package com.staffschedule.persistence;

import java.util.Optional;
import java.util.logging.Logger;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;


public class S3ObjectStorage implements ObjectStorage {

  private static final Logger LOGGER = Logger.getLogger(S3ObjectStorage.class.getName());

  private final S3Client s3Client;
  private final String bucket;

  public S3ObjectStorage(S3Client s3Client, String bucket) {
    this.s3Client = s3Client;
    this.bucket = bucket;
    LOGGER.info("S3ObjectStorage initialized with bucket: " + bucket);
  }

  @Override
  public Optional<byte[]> read(String key) {
    try {
      LOGGER.fine("Reading S3 object: " + key);
      ResponseBytes<GetObjectResponse> responseBytes =
          s3Client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build());
      return Optional.of(responseBytes.asByteArray());
    } catch (NoSuchKeyException exception) {
      LOGGER.fine("S3 object not found: " + key);
      return Optional.empty();
    } catch (S3Exception exception) {
      if (exception.statusCode() == 404) {
        LOGGER.fine("S3 object not found (404): " + key);
        return Optional.empty();
      }
      LOGGER.warning("S3 read error for key " + key + ": " + exception.getMessage());
      throw exception;
    }
  }

  @Override
  public void write(String key, byte[] payload) {
    LOGGER.info("Writing S3 object: " + key + " (" + payload.length + " bytes)");
    s3Client.putObject(
        PutObjectRequest.builder().bucket(bucket).key(key).contentType("application/json").build(),
        RequestBody.fromBytes(payload));
  }

  @Override
  public Optional<ObjectVersion> readWithVersion(String key) {
    try {
      GetObjectRequest request = GetObjectRequest.builder().bucket(bucket).key(key).build();
      ResponseBytes<GetObjectResponse> responseBytes = s3Client.getObjectAsBytes(request);
      String etag = responseBytes.response().eTag();
      return Optional.of(new ObjectVersion(responseBytes.asByteArray(), etag));
    } catch (NoSuchKeyException exception) {
      return Optional.empty();
    } catch (S3Exception exception) {
      if (exception.statusCode() == 404) {
        return Optional.empty();
      }
      throw exception;
    }
  }

  @Override
  public void writeWithVersion(String key, byte[] payload, String expectedVersion) {
    // TODO: Implement conditional writes when AWS SDK version supports ifMatch
    // For now, just write without version checking
    // In production, this would use the ifMatch header for optimistic concurrency
    write(key, payload);
  }
}
