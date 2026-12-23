package net.nightverix.runtime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class Streams {
    private static final int BUFFER_SIZE = 8_192;

    private Streams() {
    }

    public static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(BUFFER_SIZE);
        byte[] buffer = new byte[BUFFER_SIZE];
        for (int length = input.read(buffer); length >= 0; length = input.read(buffer)) output.write(buffer, 0, length);
        return output.toByteArray();
    }
}
