package com.duck.redis.services;

import org.springframework.stereotype.Service;

import com.duck.redis.configs.ConnectionPool;
import com.duck.redis.configs.RedisConfig;
import com.duck.redis.models.Client;
import com.duck.redis.models.Slave;
import com.duck.redis.repos.KeyValueStore;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommandHandler {

    private static final String emptyRbdFile = "UkVESVMwMDEx+glyZWRpcy12ZXIFNy4yLjD6CnJlZGlzLWJpdHPAQPoFY3RpbWXCbQi8ZfoIdXNlZC1tZW3CsMQQAPoIYW9mLWJhc2XAAP/wbjv+wP9aog==";

    private final RespSerializer respSerializer;
    private final KeyValueStore store;
    private final RedisConfig redisConfig;
    private final ConnectionPool connectionPool;

    public void handle(String[] command, Client client) {
        byte[] response = null;
        log.info("Received command: " + String.join(" ", command) + " from client ID: " + client.getId());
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
            case "INFO":
                response = info(command);
                break;
            case "REPLCONF":
                response = replconf(command, client);
                break;
            case "PSYNC":
                response = psync(command);
                break;
            default:
                response = respSerializer.serializeError("ERR: Unknown command '" + command[0] + "'");
                break;
        }

        if (response != null) {
            try {
                client.getOutputStream().write(response);
            } catch (Exception e) {
                log.error("Error writing response to client ID: " + client.getId(), e);
            }
        }
    }

    private byte[] psync(String[] command) {
        String replIdMaster = command[1];
        String replOffsetStr = command[2];

        if (replIdMaster.equals("?") && replOffsetStr.equals("-1")) {
            // Full resynchronization
            return respSerializer.serializeSimpleString(
                    "FULLRESYNC " + redisConfig.getMasterReplId() + " " + redisConfig.getMasterReplOffset());
        }

        return respSerializer.serializeError("ERR: Operation not supported for PSYNC with given parameters.");
    }

    private byte[] replconf(String[] command, Client client) {
        // Implement REPLCONF handling logic here
        switch (command[1]) {
            case "listening-port":
                connectionPool.removeClient(client);
                connectionPool.addSlave(Slave.builder().client(client).build());
                return respSerializer.serializeSimpleString("OK");
            case "capa":
                Slave slave = connectionPool.getSlave(client);
                if (slave != null) {
                    slave.getCapabilities().add(command[2]);
                }
                return respSerializer.serializeSimpleString("OK");
            default:
                return respSerializer.serializeError("ERR: Unknown REPLCONF option '" + command[1] + "'");
        }
        // This line is unreachable because all cases return a response.
    }

    private byte[] info(String[] command) {
        int idxReplication = indexOf(command, "REPLICATION");
        if (idxReplication != -1) {
            String role = "role:" + redisConfig.getRole();
            String masterReplId = "master_replid:" + redisConfig.getMasterReplId();
            String masterReplOffset = "master_repl_offset:" + redisConfig.getMasterReplOffset();

            String[] info = {
                    role,
                    masterReplId,
                    masterReplOffset
            };

            return respSerializer.serializeBulkString(String.join("\r\n", info));
        }
        return respSerializer.serializeNullBulkString();
    }

    private byte[] ping() {
        return respSerializer.serializeSimpleString("PONG");
    }

    private byte[] echo(String[] command) {
        return respSerializer.serializeBulkString(command[1]);
    }

    private byte[] set(String[] command) {
        if (redisConfig.isSlave()) {
            return respSerializer.serializeError("ERR: Cannot execute SET on a slave node.");
        }

        String key = command[1];
        String value = command[2];

        // miliseconds TTL handling
        int pxIndex = indexOf(command, "PX");
        long ttl = 0;
        if (pxIndex != -1 && pxIndex + 1 < command.length) {
            ttl = Long.parseLong(command[pxIndex + 1]);
        }

        if (pxIndex != -1) {
            store.set(key, value, ttl);
        } else {
            store.set(key, value);
        }

        return respSerializer.serializeSimpleString("OK");
    }

    private byte[] get(String[] command) {
        var value = store.get(command[1]);
        if (value == null) {
            return respSerializer.serializeNullBulkString();
        }
        return respSerializer.serializeBulkString(value);
    }

    private int indexOf(String[] command, String target) {
        for (int i = 0; i < command.length; i++) {
            if (command[i].equals(target)) {
                return i;
            }
        }
        return -1;
    }

}
