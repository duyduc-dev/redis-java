package com.duck.redis.configs;

import java.util.UUID;

import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
public class RedisConfig {

    private Role role = Role.MASTER;
    private int port = 6379;

    private String masterHost;
    private int masterPort;

    private String masterReplId = generateReplicationId();
    private long masterReplOffset = 0L;

    private static String generateReplicationId() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8);
    }

    public boolean isMaster() {
        return Role.MASTER.equals(role);
    }

    public boolean isSlave() {
        return Role.SLAVE.equals(role);
    }

    public enum Role {
        MASTER, 
        SLAVE
    }
}