package com.staffschedule.persistence;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class InMemoryObjectStorage implements ObjectStorage {

  private final Map<String, byte[]> storage;
  private final Map<String, String> versions;
  private final AtomicLong versionCounter;

  public InMemoryObjectStorage() {
    this(new ConcurrentHashMap<>(), new ConcurrentHashMap<>(), new AtomicLong(1));
  }

  InMemoryObjectStorage(Map<String, byte[]> storage, Map<String, String> versions, AtomicLong versionCounter) {
    this.storage = storage;
    this.versions = versions;
    this.versionCounter = versionCounter;
  }

  @Override
  public Optional<byte[]> read(String key) {
    byte[] payload = storage.get(key);
    if (payload == null) {
      return Optional.empty();
    }
    return Optional.of(payload.clone());
  }

  @Override
  public void write(String key, byte[] payload) {
    storage.put(key, payload.clone());
    versions.put(key, String.valueOf(versionCounter.getAndIncrement()));
  }

  @Override
  public Optional<ObjectVersion> readWithVersion(String key) {
    byte[] payload = storage.get(key);
    String version = versions.get(key);
    if (payload == null) {
      return Optional.empty();
    }
    return Optional.of(new ObjectVersion(payload.clone(), version));
  }

  @Override
  public void writeWithVersion(String key, byte[] payload, String expectedVersion) {
    String currentVersion = versions.get(key);
    if (expectedVersion != null && !expectedVersion.equals(currentVersion)) {
      throw new ConcurrentModificationException("Object was modified by another process");
    }
    storage.put(key, payload.clone());
    versions.put(key, String.valueOf(versionCounter.getAndIncrement()));
  }
}
