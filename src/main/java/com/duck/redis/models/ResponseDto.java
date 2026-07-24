package com.duck.redis.models;

import lombok.Data;

@Data
public class ResponseDto {
    private String response = null;
    private byte[] data = null;
}
