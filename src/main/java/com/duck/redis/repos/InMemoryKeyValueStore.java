package com.duck.redis.repos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Repository;

@Repository
public class InMemoryKeyValueStore implements KeyValueStore {

    private final Map<String, String> values = new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value) {
        values.put(key, value);
    }

    @Override
    public String get(String key) {
        return values.getOrDefault(key, "");
    }
}
