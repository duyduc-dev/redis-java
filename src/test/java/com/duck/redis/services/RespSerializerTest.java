package com.duck.redis.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

public class RespSerializerTest {

    private final RespSerializer respSerializer = new RespSerializer();

    @Test
    void testDeseralizePing() {
        String ping = "*1\r\n$4\r\nPING\r\n";

        var commands = respSerializer.deserialize(ping.getBytes(StandardCharsets.UTF_8));

        for (String[] command : commands) {
            System.out.println("==");
            System.out.println(Arrays.toString(command));
        }

        assertEquals(1, commands.size());
        assertEquals("PING", commands.get(0)[0]);
    }

    @Test
    void testDeseralizeEcho() {
        String echo = "*2\r\n$4\r\nECHO\r\n$5\r\nHello\r\n";

        var commands = respSerializer.deserialize(echo.getBytes(StandardCharsets.UTF_8));

        for (String[] command : commands) {
            System.out.println("==");
            System.out.println(Arrays.toString(command));
        }

        assertEquals(1, commands.size());
        assertEquals("ECHO", commands.get(0)[0]);
        assertEquals("Hello", commands.get(0)[1]);
    }
}
