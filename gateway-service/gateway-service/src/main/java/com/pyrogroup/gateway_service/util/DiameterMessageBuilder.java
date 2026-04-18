package com.pyrogroup.gateway_service.util;

import java.nio.ByteBuffer;

public class DiameterMessageBuilder {

    public static byte[] buildCCR(int hopId) {

        ByteBuffer buffer = ByteBuffer.allocate(32);

        buffer.put((byte)1);
        buffer.put((byte)0);
        buffer.putShort((short)32);

        buffer.put((byte)0x80);
        buffer.put((byte)0);
        buffer.putShort((short)272);

        buffer.putInt(4);
        buffer.putInt(hopId);
        buffer.putInt(99999);

        buffer.put("CCRDATA".getBytes());

        return buffer.array();
    }
}
