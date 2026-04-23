import java.nio.ByteBuffer;

public class DiameterResponseBuilder {

    private static final int APP_ID = 4;

    public static byte[] buildCEA(int hopId) {
        return buildResponse(257, hopId);
    }

    public static byte[] buildDWA(int hopId) {
        return buildResponse(280, hopId);
    }

    public static byte[] buildCCA(int hopId) {
        return buildResponse(272, hopId);
    }

    private static byte[] buildResponse(
            int commandCode,
            int hopId) {

        int totalLength = 20;

        ByteBuffer buffer =
                ByteBuffer.allocate(totalLength);

        buffer.put((byte) 1);

        buffer.put((byte) 0);
        buffer.put((byte) 0);
        buffer.put((byte) 20);

        buffer.put((byte) 0x00);

        buffer.put((byte) ((commandCode >> 16) & 0xff));
        buffer.put((byte) ((commandCode >> 8) & 0xff));
        buffer.put((byte) (commandCode & 0xff));

        buffer.putInt(APP_ID);
        buffer.putInt(hopId);
        buffer.putInt(99999);

        return buffer.array();
    }
}