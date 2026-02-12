package com.staffschedule.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ConcurrentModificationTest {

    @Test
    void inMemoryStorageDetectsConcurrentModification() {
        InMemoryObjectStorage storage = new InMemoryObjectStorage();
        JsonCodec codec = new JsonCodec();
        PersistenceKeyLayout keyLayout = new PersistenceKeyLayout();
        
        String key = "test-key";
        byte[] originalData = codec.encode(Map.of("version", 1));
        
        // Initial write
        storage.write(key, originalData);
        
        // Read with version
        Optional<ObjectStorage.ObjectVersion> versionedRead = storage.readWithVersion(key);
        assertTrue(versionedRead.isPresent());
        String originalVersion = versionedRead.get().version();
        assertNotNull(originalVersion);
        
        // Simulate concurrent modification by writing directly without version check
        byte[] modifiedData = codec.encode(Map.of("version", 2));
        storage.write(key, modifiedData);
        
        // Attempt to write with old version - should detect conflict
        byte[] conflictData = codec.encode(Map.of("version", 3));
        assertThrows(ConcurrentModificationException.class, () -> {
            storage.writeWithVersion(key, conflictData, originalVersion);
        });
        
        // Verify the data is still the modified version (not the conflicting one)
        Optional<ObjectStorage.ObjectVersion> finalRead = storage.readWithVersion(key);
        assertTrue(finalRead.isPresent());
        Map<String, Object> finalData = codec.decode(finalRead.get().data(), Map.class);
        assertEquals(2, finalData.get("version"));
    }

    @Test
    void versionedWriteSucceedsWithCorrectVersion() {
        InMemoryObjectStorage storage = new InMemoryObjectStorage();
        JsonCodec codec = new JsonCodec();
        
        String key = "test-key";
        byte[] originalData = codec.encode(Map.of("value", "original"));
        
        // Initial write
        storage.write(key, originalData);
        
        // Read with version
        Optional<ObjectStorage.ObjectVersion> versionedRead = storage.readWithVersion(key);
        assertTrue(versionedRead.isPresent());
        String originalVersion = versionedRead.get().version();
        
        // Write with correct version should succeed
        byte[] updatedData = codec.encode(Map.of("value", "updated"));
        storage.writeWithVersion(key, updatedData, originalVersion);
        
        // Verify the update succeeded
        Optional<ObjectStorage.ObjectVersion> finalRead = storage.readWithVersion(key);
        assertTrue(finalRead.isPresent());
        Map<String, Object> finalData = codec.decode(finalRead.get().data(), Map.class);
        assertEquals("updated", finalData.get("value"));
        assertFalse(finalRead.get().version().equals(originalVersion));
    }

    @Test
    void versionedWriteWithNullVersionCreatesNewObject() {
        InMemoryObjectStorage storage = new InMemoryObjectStorage();
        JsonCodec codec = new JsonCodec();
        
        String key = "nonexistent-key";
        byte[] newData = codec.encode(Map.of("value", "new"));
        
        // Write with null version should create new object
        storage.writeWithVersion(key, newData, null);
        
        // Verify it was created
        Optional<ObjectStorage.ObjectVersion> read = storage.readWithVersion(key);
        assertTrue(read.isPresent());
        Map<String, Object> data = codec.decode(read.get().data(), Map.class);
        assertEquals("new", data.get("value"));
        assertNotNull(read.get().version());
    }
}