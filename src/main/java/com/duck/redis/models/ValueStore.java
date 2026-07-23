package com.duck.redis.models;

import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ValueStore {
    private String value;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
