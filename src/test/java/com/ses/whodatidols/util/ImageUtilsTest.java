package com.ses.whodatidols.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageUtilsTest {

    @TempDir
    Path tempDir;

    @Test
    void downscalesOversizedHeroPngToMax1920x1080Jpg() throws Exception {
        BufferedImage big = new BufferedImage(3840, 2160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = big.createGraphics();
        g.setColor(new Color(20, 140, 90, 200));
        g.fillRect(0, 0, 3840, 2160);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(big, "png", baos);

        Path saved = ImageUtils.saveOptimizedImage(
                baos.toByteArray(),
                tempDir,
                "hero-1",
                ".png",
                ImageUtils.HERO_MAX_WIDTH,
                ImageUtils.HERO_MAX_HEIGHT,
                ImageUtils.HERO_QUALITY
        );

        assertEquals("hero-1.jpg", saved.getFileName().toString());
        assertTrue(Files.exists(saved));

        BufferedImage decoded = ImageIO.read(saved.toFile());
        assertNotNull(decoded);
        assertEquals(1920, decoded.getWidth());
        assertEquals(1080, decoded.getHeight());
    }

    @Test
    void downscalesOversizedPosterPreservingAspectRatio() throws Exception {
        BufferedImage bigPoster = new BufferedImage(2000, 3000, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bigPoster.createGraphics();
        g.setColor(Color.DARK_GRAY);
        g.fillRect(0, 0, 2000, 3000);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(bigPoster, "png", baos);

        Path out = tempDir.resolve("poster-1.jpg");
        ImageUtils.saveAsJpg(new java.io.ByteArrayInputStream(baos.toByteArray()), out);

        BufferedImage decoded = ImageIO.read(out.toFile());
        assertNotNull(decoded);
        assertEquals(800, decoded.getWidth());
        assertEquals(1200, decoded.getHeight());
    }

    @Test
    void fallsBackToOriginalExtensionWhenUndecodable() throws Exception {
        byte[] fakeWebp = "RIFF0000WEBP".getBytes(StandardCharsets.US_ASCII);
        Path saved = ImageUtils.saveOptimizedImage(
                fakeWebp,
                tempDir,
                "hero-webp",
                ".webp",
                ImageUtils.HERO_MAX_WIDTH,
                ImageUtils.HERO_MAX_HEIGHT,
                ImageUtils.HERO_QUALITY
        );

        assertEquals("hero-webp.webp", saved.getFileName().toString());
        assertArrayEquals(fakeWebp, Files.readAllBytes(saved));
    }
}
