package com.duck.redis.services;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;

import com.duck.redis.repos.KeyValueStore;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommandHandler {

    private final KeyValueStore store;

    public byte[] handle(String command) {
        if (command.startsWith("PING")) {
            return encodeResponseString("PONG");
        }

        if (command.startsWith("ECHO")) {
            return encodeResponseString(command.substring(5));
        }

        if (command.startsWith("SET")) {
            String arguments = command.substring(4);
            String key = arguments.split(" ")[0];
            String value = arguments.substring(key.length() + 1);
            store.set(key, value);
            return encodeResponseString("OK");
        }

        if (command.startsWith("GET")) {
            String key = command.substring(4).trim();
            return encodeResponseString(store.get(key));
        }

        return new byte[0];
    }

    private byte[] encodeResponseString(String response) {
        return ("+" + response + "\r\n").getBytes(StandardCharsets.UTF_8);
    }
}
