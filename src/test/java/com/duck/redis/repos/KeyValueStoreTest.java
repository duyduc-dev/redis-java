package com.duck.redis.repos;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@SpringBootTest
public class KeyValueStoreTest {

    @Autowired
    private KeyValueStore keyValueStore;

    @Test
    void testGetAndSet() {
        String key = "testKey";
        String value = "testValue";

        keyValueStore.set(key, value);
        String retrievedValue = keyValueStore.get(key);
        assert retrievedValue.equals(value) : "Retrieved value does not match the set value.";
    }

    @Test
    void testKeys() {
        String key1 = "key1";
        String key2 = "key2";

        keyValueStore.set(key1, "value1");
        keyValueStore.set(key2, "value2");

        assert keyValueStore.keys().contains(key1) : "Key1 should be present in the keys set.";
        assert keyValueStore.keys().contains(key2) : "Key2 should be present in the keys set.";
    }

    @Test
    void testSetWithTTL() {
        String key = "tempKey";
        String value = "tempValue";
        long ttl = 1000; // 1 second

        keyValueStore.set(key, value, ttl);
        String retrievedValue = keyValueStore.get(key);
        assert retrievedValue.equals(value) : "Retrieved value does not match the set value.";

        try {
            Thread.sleep(ttl + 500); // Wait for TTL to expire
        } catch (InterruptedException e) {
            log.error("Thread interrupted: " + e.getMessage());
        }
        retrievedValue = keyValueStore.get(key);
        assert retrievedValue == null : "Value should be null after TTL expiration.";
    }

    @Test
    void testConcurrencySetting() throws InterruptedException {
        String key = "concurrentKey";
        String value1 = "value1";
        String value2 = "value2";

        Thread thread1 = new Thread(() -> keyValueStore.set(key, value1));
        Thread thread2 = new Thread(() -> keyValueStore.set(key, value2));

        thread1.start();
        thread2.start();

        thread1.join();
        thread2.join();

        String retrievedValue = keyValueStore.get(key);

        assertTrue(
                retrievedValue.equals(value1) || retrievedValue.equals(value2),
                "Retrieved value should be one of the set values.");
    }

}
