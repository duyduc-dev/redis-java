package com.duck.redis.services;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;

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

    private static final String EMPTY_RDB_FILE = "UkVESVMwMDEx+glyZWRpcy12ZXIFNy4yLjD6CnJlZGlzLWJpdHPAQPoFY3RpbWXCbQi8ZfoIdXNlZC1tZW3CsMQQAPoIYW9mLWJhc2XAAP/wbjv+wP9aog==";

    private final RespSerializer respSerializer;
    private final KeyValueStore store;
    private final RedisConfig redisConfig;
    private final ConnectionPool connectionPool;

    public void handle(String[] command, Client client) {
        if (command == null || command.length == 0) {
            return;
        }

        log.info(
                "Received command: {} from client ID: {}",
                String.join(" ", command),
                client.getId());

        CommandResponse result = switch (command[0].toUpperCase()) {
            case "PING" -> CommandResponse.of(ping());
            case "ECHO" -> CommandResponse.of(echo(command));
            case "SET" -> {
                if (redisConfig.isSlave()) {
                    yield CommandResponse.of(respSerializer.serializeError(
                            "READONLY You can't write against a read only replica."));
                }
                var res = CommandResponse.of(set(command));
                CompletableFuture.runAsync(() -> broadcastCommand(command, client));
                yield res;
            }
            case "GET" -> CommandResponse.of(get(command));
            case "INFO" -> CommandResponse.of(info(command));
            case "REPLCONF" -> CommandResponse.of(replconf(command, client));
            case "PSYNC" -> psync(command);
            default ->
                CommandResponse.of(
                        respSerializer.serializeError(
                                "ERR unknown command '" + command[0] + "'"));
        };

        try {
            client.sendResponse(
                    result.response(),
                    result.extraData());
        } catch (Exception e) {
            log.error(
                    "Error writing response to client ID: {}",
                    client.getId(),
                    e);
        }
    }

    private byte[] ping() {
        return respSerializer.serializeSimpleString("PONG");
    }

    private byte[] echo(String[] command) {
        if (command.length != 2) {
            return wrongNumberOfArguments("echo");
        }

        return respSerializer.serializeBulkString(command[1]);
    }

    private byte[] get(String[] command) {
        if (command.length != 2) {
            return wrongNumberOfArguments("get");
        }

        String value = store.get(command[1]);

        if (value == null) {
            return respSerializer.serializeNullBulkString();
        }

        return respSerializer.serializeBulkString(value);
    }

    private byte[] set(String[] command) {

        if (command.length < 3) {
            return wrongNumberOfArguments("set");
        }

        String key = command[1];
        String value = command[2];

        int pxIndex = indexOf(command, "PX");

        if (pxIndex == -1) {
            store.set(key, value);
            return respSerializer.serializeSimpleString("OK");
        }

        if (pxIndex + 1 >= command.length) {
            return respSerializer.serializeError("ERR syntax error");
        }

        try {
            long ttl = Long.parseLong(command[pxIndex + 1]);

            if (ttl <= 0) {
                return respSerializer.serializeError(
                        "ERR invalid expire time in 'set' command");
            }

            store.set(key, value, ttl);

            return respSerializer.serializeSimpleString("OK");

        } catch (NumberFormatException e) {
            return respSerializer.serializeError(
                    "ERR value is not an integer or out of range");
        }
    }

    private byte[] info(String[] command) {
        if (indexOf(command, "REPLICATION") == -1) {
            return respSerializer.serializeNullBulkString();
        }

        String info = String.join(
                "\r\n",
                "role:" + redisConfig.getRole().name().toLowerCase(),
                "master_replid:" + redisConfig.getMasterReplId(),
                "master_repl_offset:" + redisConfig.getMasterReplOffset());

        return respSerializer.serializeBulkString(info);
    }

    private byte[] replconf(String[] command, Client client) {
        if (command.length < 2) {
            return wrongNumberOfArguments("replconf");
        }

        return switch (command[1].toLowerCase()) {
            case "listening-port" -> {
                connectionPool.removeClient(client);

                connectionPool.addSlave(
                        Slave.builder()
                                .client(client)
                                .build());

                yield respSerializer.serializeSimpleString("OK");
            }

            case "capa" -> {
                if (command.length < 3) {
                    yield wrongNumberOfArguments("replconf");
                }

                Slave slave = connectionPool.getSlave(client);

                if (slave != null) {
                    slave.getCapabilities().add(command[2]);
                }

                yield respSerializer.serializeSimpleString("OK");
            }

            default ->
                respSerializer.serializeError(
                        "ERR unknown REPLCONF option '" + command[1] + "'");
        };
    }

    private CommandResponse psync(String[] command) {
        if (command.length != 3) {
            return CommandResponse.of(
                    wrongNumberOfArguments("psync"));
        }

        String replicationId = command[1];
        String offset = command[2];

        if (!"?".equals(replicationId) || !"-1".equals(offset)) {
            return CommandResponse.of(
                    respSerializer.serializeError(
                            "ERR unsupported PSYNC parameters"));
        }

        byte[] rdbData = Base64.getDecoder().decode(EMPTY_RDB_FILE);

        byte[] rdbHeader = ("$" + rdbData.length + "\r\n")
                .getBytes(StandardCharsets.UTF_8);

        byte[] fullRdb = concat(rdbHeader, rdbData);

        byte[] response = respSerializer.serializeSimpleString(
                "FULLRESYNC "
                        + redisConfig.getMasterReplId()
                        + " "
                        + redisConfig.getMasterReplOffset());

        return new CommandResponse(response, fullRdb);
    }

    private byte[] wrongNumberOfArguments(String command) {
        return respSerializer.serializeError(
                "ERR wrong number of arguments for '"
                        + command
                        + "' command");
    }

    private int indexOf(String[] command, String target) {
        for (int i = 0; i < command.length; i++) {
            if (command[i].equalsIgnoreCase(target)) {
                return i;
            }
        }

        return -1;
    }

    private byte[] concat(byte[] first, byte[] second) {
        byte[] result = new byte[first.length + second.length];

        System.arraycopy(
                first,
                0,
                result,
                0,
                first.length);

        System.arraycopy(
                second,
                0,
                result,
                first.length,
                second.length);

        return result;
    }

    private void broadcastCommand(String[] command, Client client) {
        byte[] response = respSerializer.serializeArray(List.of(command));
        for (Slave slave : connectionPool.getSlaves()) {
            try {
                slave.getClient().sendResponse(response);
            } catch (Exception e) {
                log.error(
                        "Error broadcasting command to slave with client ID: {}",
                        slave.getClient().getId(),
                        e);
            }
        }
    }

    private record CommandResponse(
            byte[] response,
            byte[] extraData) {

        private static CommandResponse of(byte[] response) {
            return new CommandResponse(response, null);
        }
    }
}