package com.duck.redis.repos;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Repository;

import com.duck.redis.models.ValueStore;

@Repository
public class InMemoryKeyValueStore implements KeyValueStore {

    private final Map<String, ValueStore> values = new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value) {
        var cache = ValueStore.builder()
                .value(value)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.MAX)
                .build();

        values.put(key, cache);
    }

    @Override
    public String get(String key) {
        var value = values.get(key);
        if (value != null && value.getExpiresAt().isBefore(LocalDateTime.now())) {
            values.remove(key);
            return null;
        }
        return value != null ? value.getValue() : null;
    }

    @Override
    public void set(String key, String value, long ttl) {
        var cache = ValueStore.builder()
                .value(value)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plus(ttl, java.time.temporal.ChronoUnit.MILLIS))
                .build();

        values.put(key, cache);
    }

    @Override
    public Set<String> keys() {
        return values.keySet();
    }
}
