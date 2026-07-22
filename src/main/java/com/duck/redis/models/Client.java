package com.duck.redis.models;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@AllArgsConstructor
@RequiredArgsConstructor
@Builder
public class Client {
    public int id;
    private Socket socket;
    private InputStream inputStream;
    private OutputStream outputStream;
}
