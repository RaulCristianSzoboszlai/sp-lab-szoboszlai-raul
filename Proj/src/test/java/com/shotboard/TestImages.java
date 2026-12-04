package com.shotboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Small real images generated in memory for the upload tests.
 */
public final class TestImages {

    private TestImages() {
    }

    public static byte[] png() throws IOException {
        return encode("png");
    }

    public static byte[] jpg() throws IOException {
        return encode("jpg");
    }

    private static byte[] encode(String format) throws IOException {
        BufferedImage image = new BufferedImage(16, 9, BufferedImage.TYPE_INT_RGB);
        image.setRGB(3, 3, 0xFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
