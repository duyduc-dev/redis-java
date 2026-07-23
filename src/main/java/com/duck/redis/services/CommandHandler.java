package com.duck.redis.services;

import java.util.logging.Logger;

import org.springframework.stereotype.Service;

import com.duck.redis.models.Client;
import com.duck.redis.models.ValueStore;
import com.duck.redis.repos.KeyValueStore;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommandHandler {
    private final RespSerializer respSerializer;

    private static final Logger logger = Logger.getLogger(CommandHandler.class.getName());

    private final KeyValueStore store;

    public void handle(String[] command, Client client) {
        byte[] response = null;
        logger.info("Received command: " + String.join(" ", command) + " from client ID: " + client.getId());
        switch (command[0]) {
            case "PING":
                response = ping();
                break;
            case "ECHO":
                response = echo(command);
                break;
            case "SET":
                response = set(command);
                break;
            case "GET":
                response = get(command);
                break;
        }

        if (response != null) {
            try {
                client.getOutputStream().write(response);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private byte[] ping() {
        return respSerializer.serializeSimpleString("PONG");
    }

    private byte[] echo(String[] command) {
        return respSerializer.serializeBulkString(command[1]);
    }

    private byte[] set(String[] command) {
        String key = command[1];
        String value = command[2];
        long ttl = Long.parseLong(command[4]);
        logger.info("Setting key: " + key + " with value: " + value + " and TTL: " + ttl);
        store.set(key, value, ttl);
        return respSerializer.serializeSimpleString("OK");
    }

    private byte[] get(String[] command) {
        var value = store.get(command[1]);
        if (value == null) {
            return respSerializer.serializeNullBulkString();
        }
        return respSerializer.serializeBulkString(value);
    }

}
