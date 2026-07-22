package com.duck.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.duck.redis.services.CommandHandler;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class AppTest {

    @Autowired
    private CommandHandler handler;

    @Test
    void springBootInjectsCommandHandlerDependencies() {
        assertEquals("+OK\r\n", new String(handler.handle("SET name Duck"), StandardCharsets.UTF_8));
        assertEquals("+Duck\r\n", new String(handler.handle("GET name"), StandardCharsets.UTF_8));
    }
}
