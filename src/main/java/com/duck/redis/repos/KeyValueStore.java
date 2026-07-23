package com.duck.redis.repos;

import java.util.Set;


public interface KeyValueStore {

    void set(String key, String value);
    void set(String key, String value, long ttl);
    Set<String> keys();
    String get(String key);
}
