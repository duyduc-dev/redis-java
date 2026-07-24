package com.duck.redis.models;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@AllArgsConstructor
@RequiredArgsConstructor
@Builder
public class Slave {
    private Client client;

    @Builder.Default
    private List<String> capabilities = new ArrayList<>();

}
