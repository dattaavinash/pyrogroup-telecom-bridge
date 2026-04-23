package com.pyrogroup.gateway_service.util;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class DiameterMessageBuilder {

    private static final int APP_ID = 4;
    private static final int END_TO_END = 99999;

    public static byte[] buildCER() {
        return buildMessage(0x80, 257, APP_ID, 1, new byte[0]);
    }

    public static byte[] buildDWR() {
        return buildMessage(0x80, 280, APP_ID, 2, new byte[0]);
    }

    public static byte[] buildCCR(
            int hopId,
            String msisdn,
            int amount) {

        ByteArrayOutputStream avps =
                new ByteArrayOutputStream();

        try {
            avps.write(buildAVP(
                    443,
                    msisdn.getBytes(
                            StandardCharsets.UTF_8)));

            avps.write(buildAVP(
                    420,
                    ByteBuffer.allocate(4)
                            .putInt(amount)
                            .array()));

        } catch (Exception ignored) {
        }

        return buildMessage(
                0x80,
                272,
                APP_ID,
                hopId,
                avps.toByteArray());
    }

    private static byte[] buildMessage(
            int flags,
            int commandCode,
            int appId,
            int hopId,
            byte[] avps) {

        int totalLength = 20 + avps.length;

        ByteBuffer buffer =
                ByteBuffer.allocate(totalLength);

        buffer.put((byte) 1);

        buffer.put((byte) ((totalLength >> 16) & 0xff));
        buffer.put((byte) ((totalLength >> 8) & 0xff));
        buffer.put((byte) (totalLength & 0xff));

        buffer.put((byte) flags);

        buffer.put((byte) ((commandCode >> 16) & 0xff));
        buffer.put((byte) ((commandCode >> 8) & 0xff));
        buffer.put((byte) (commandCode & 0xff));

        buffer.putInt(appId);

        buffer.putInt(hopId);

        buffer.putInt(END_TO_END);

        buffer.put(avps);

        return buffer.array();
    }

    private static byte[] buildAVP(
            int code,
            byte[] data) {

        int rawLen = 8 + data.length;

        int paddedLen =
                ((rawLen + 3) / 4) * 4;

        ByteBuffer buffer =
                ByteBuffer.allocate(paddedLen);

        buffer.putInt(code);

        buffer.put((byte) 0x40);

        buffer.put((byte) ((rawLen >> 16) & 0xff));
        buffer.put((byte) ((rawLen >> 8) & 0xff));
        buffer.put((byte) (rawLen & 0xff));

        buffer.put(data);


        return buffer.array();
    }
}