package com.duck.redis.services;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class RespSerializer {

    private static final byte ARRAY_PREFIX = '*';
    private static final byte BULK_STRING_PREFIX = '$';
    private static final byte CARRIAGE_RETURN = '\r';
    private static final byte LINE_FEED = '\n';

    private static final String CRLF = "\r\n";

    public List<String[]> deserialize(byte[] data) {
        if (data == null || data.length == 0) {
            return List.of();
        }

        Parser parser = new Parser(data);
        List<String[]> commands = new ArrayList<>();

        while (parser.hasRemaining()) {
            commands.add(parser.readCommand());
        }

        return commands;
    }

    public byte[] serializeSimpleString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Simple string cannot be null");
        }

        validateNoCrlf(value);

        return ("+" + value + CRLF)
                .getBytes(StandardCharsets.UTF_8);
    }

    public byte[] serializeError(String message) {
        if (message == null) {
            throw new IllegalArgumentException("Error message cannot be null");
        }

        validateNoCrlf(message);

        return ("-" + message + CRLF)
                .getBytes(StandardCharsets.UTF_8);
    }

    public byte[] serializeInteger(long value) {
        return (":" + value + CRLF)
                .getBytes(StandardCharsets.US_ASCII);
    }

    public byte[] serializeBulkString(String value) {
        if (value == null) {
            return serializeNullBulkString();
        }

        return serializeBulkString(
                value.getBytes(StandardCharsets.UTF_8));
    }

    public byte[] serializeBulkString(byte[] value) {
        if (value == null) {
            return serializeNullBulkString();
        }

        byte[] header = ("$" + value.length + CRLF)
                .getBytes(StandardCharsets.US_ASCII);

        byte[] result = new byte[header.length
                + value.length
                + CRLF.length()];

        int position = 0;

        System.arraycopy(
                header,
                0,
                result,
                position,
                header.length);
        position += header.length;

        System.arraycopy(
                value,
                0,
                result,
                position,
                value.length);
        position += value.length;

        result[position] = CARRIAGE_RETURN;
        result[position + 1] = LINE_FEED;

        return result;
    }

    public byte[] serializeNullBulkString() {
        return "$-1\r\n".getBytes(StandardCharsets.US_ASCII);
    }

    public byte[] serializeArray(List<String> values) {
        if (values == null) {
            return "*-1\r\n".getBytes(StandardCharsets.US_ASCII);
        }

        List<byte[]> serializedValues = values.stream()
                .map(this::serializeBulkString)
                .toList();

        int totalLength = serializedValues.stream()
                .mapToInt(value -> value.length)
                .sum();

        byte[] header = ("*" + values.size() + CRLF)
                .getBytes(StandardCharsets.US_ASCII);

        byte[] result = new byte[header.length + totalLength];

        int position = 0;

        System.arraycopy(
                header,
                0,
                result,
                position,
                header.length);
        position += header.length;

        for (byte[] serializedValue : serializedValues) {
            System.arraycopy(
                    serializedValue,
                    0,
                    result,
                    position,
                    serializedValue.length);

            position += serializedValue.length;
        }

        return result;
    }

    private void validateNoCrlf(String value) {
        if (value.contains("\r") || value.contains("\n")) {
            throw new IllegalArgumentException(
                    "RESP simple strings and errors cannot contain CR or LF");
        }
    }

    private static final class Parser {

        private final byte[] data;
        private int position;

        private Parser(byte[] data) {
            this.data = data;
        }

        private boolean hasRemaining() {
            return position < data.length;
        }

        private String[] readCommand() {
            expect(ARRAY_PREFIX);

            int argumentCount = readIntegerUntilCrlf();

            if (argumentCount < 0) {
                throw error("Array length cannot be negative");
            }

            String[] command = new String[argumentCount];

            for (int i = 0; i < argumentCount; i++) {
                command[i] = readBulkString();
            }

            return command;
        }

        private String readBulkString() {
            expect(BULK_STRING_PREFIX);

            int length = readIntegerUntilCrlf();

            if (length == -1) {
                return null;
            }

            if (length < -1) {
                throw error(
                        "Invalid bulk string length: " + length);
            }

            ensureAvailable(length + 2);

            String value = new String(
                    data,
                    position,
                    length,
                    StandardCharsets.UTF_8);

            position += length;

            expectCrlf();

            return value;
        }

        private int readIntegerUntilCrlf() {
            int lineStart = position;

            while (position < data.length
                    && data[position] != CARRIAGE_RETURN) {
                position++;
            }

            if (position >= data.length) {
                throw error("Incomplete RESP line");
            }

            String numberText = new String(
                    data,
                    lineStart,
                    position - lineStart,
                    StandardCharsets.US_ASCII);

            expectCrlf();

            try {
                return Integer.parseInt(numberText);
            } catch (NumberFormatException exception) {
                throw error(
                        "Invalid RESP number: " + numberText);
            }
        }

        private void expect(byte expected) {
            ensureAvailable(1);

            byte actual = data[position];

            if (actual != expected) {
                throw error(
                        "Expected '" + (char) expected
                                + "' but received '"
                                + (char) actual
                                + "'");
            }

            position++;
        }

        private void expectCrlf() {
            ensureAvailable(2);

            if (data[position] != CARRIAGE_RETURN
                    || data[position + 1] != LINE_FEED) {
                throw error("Expected CRLF");
            }

            position += 2;
        }

        private void ensureAvailable(int requiredBytes) {
            if (position + requiredBytes > data.length) {
                throw error("Incomplete RESP message");
            }
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(
                    message + " at byte position " + position);
        }
    }
}