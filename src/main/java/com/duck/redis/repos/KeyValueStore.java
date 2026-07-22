package com.duck.redis.repos;

public interface KeyValueStore {

    void set(String key, String value);

    String get(String key);
}
