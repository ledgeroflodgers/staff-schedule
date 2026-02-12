package com.staffschedule.persistence;

import java.util.Optional;

public interface ObjectStorage {

  Optional<byte[]> read(String key);

  void write(String key, byte[] payload);

  Optional<ObjectVersion> readWithVersion(String key);

  void writeWithVersion(String key, byte[] payload, String expectedVersion);

  record ObjectVersion(byte[] data, String version) {}
}
