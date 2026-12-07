package com.ses.whodatidols.util;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

public class ImageUtils {

    public static final int DEFAULT_POSTER_MAX_WIDTH = 800;
    public static final int DEFAULT_POSTER_MAX_HEIGHT = 1200;
    public static final float DEFAULT_POSTER_QUALITY = 0.84f;

    public static final int HERO_MAX_WIDTH = 1920;
    public static final int HERO_MAX_HEIGHT = 1080;
    public static final float HERO_QUALITY = 0.85f;

    private static final String[] CLEANUP_EXTENSIONS = { ".jpg", ".jpeg", ".png", ".webp" };

    /**
     * Converts and optimizes an image input stream to JPG format with default poster max dimensions (800x1200).
     */
    public static void saveAsJpg(InputStream inputStream, Path targetPath) throws IOException {
        saveAsJpg(inputStream, targetPath, DEFAULT_POSTER_MAX_WIDTH, DEFAULT_POSTER_MAX_HEIGHT, DEFAULT_POSTER_QUALITY);
    }

    /**
     * Converts, proportionally downscales (if larger than maxWidth/maxHeight), and compresses an image to JPG.
     */
    public static void saveAsJpg(InputStream inputStream, Path targetPath, int maxWidth, int maxHeight, float quality)
            throws IOException {
        byte[] bytes = inputStream.readAllBytes();
        saveAsJpg(bytes, targetPath, maxWidth, maxHeight, quality);
    }

    /**
     * Converts, proportionally downscales (if larger than maxWidth/maxHeight), and compresses image bytes to JPG.
     */
    public static void saveAsJpg(byte[] bytes, Path targetPath, int maxWidth, int maxHeight, float quality)
            throws IOException {
        if (bytes == null || bytes.length == 0) {
            throw new IOException("Empty image data received.");
        }

        if (targetPath.getParent() != null && !Files.exists(targetPath.getParent())) {
            Files.createDirectories(targetPath.getParent());
        }

        byte[] optimized = optimizeToJpgBytes(bytes, maxWidth, maxHeight, quality);
        Files.write(targetPath, optimized != null ? optimized : bytes);
    }

    /**
     * Optimizes an image into targetBaseDir/{baseFileName}.jpg when decodable, or falls back to
     * targetBaseDir/{baseFileName}{fallbackExtension} when the format cannot be decoded (e.g. WebP).
     * Existing image files with the same baseFileName across supported extensions are cleaned up first.
     */
    public static Path saveOptimizedImage(byte[] bytes, Path targetBaseDir, String baseFileName,
            String fallbackExtension, int maxWidth, int maxHeight, float quality) throws IOException {
        if (bytes == null || bytes.length == 0) {
            throw new IOException("Empty image data received.");
        }
        if (!Files.exists(targetBaseDir)) {
            Files.createDirectories(targetBaseDir);
        }

        for (String ext : CLEANUP_EXTENSIONS) {
            Files.deleteIfExists(targetBaseDir.resolve(baseFileName + ext));
        }

        byte[] optimizedJpg = optimizeToJpgBytes(bytes, maxWidth, maxHeight, quality);
        if (optimizedJpg != null) {
            Path jpgPath = targetBaseDir.resolve(baseFileName + ".jpg");
            Files.write(jpgPath, optimizedJpg);
            return jpgPath;
        }

        String ext = (fallbackExtension != null && fallbackExtension.startsWith("."))
                ? fallbackExtension.toLowerCase()
                : ".jpg";
        Path rawPath = targetBaseDir.resolve(baseFileName + ext);
        Files.write(rawPath, bytes);
        return rawPath;
    }

    /**
     * Downloads an image from a URL, optimizes/resizes it, and saves it as JPG.
     */
    public static void saveImageFromUrlAsJpg(String imageUrl, Path targetPath) throws IOException {
        saveImageFromUrlAsJpg(imageUrl, targetPath, DEFAULT_POSTER_MAX_WIDTH, DEFAULT_POSTER_MAX_HEIGHT,
                DEFAULT_POSTER_QUALITY);
    }

    /**
     * Downloads an image from a URL, optimizes/resizes it to the given bounds, and saves it as JPG.
     */
    public static void saveImageFromUrlAsJpg(String imageUrl, Path targetPath, int maxWidth, int maxHeight,
            float quality) throws IOException {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            throw new IOException("Image URL is empty");
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) URI.create(imageUrl.trim()).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36");
            conn.setRequestProperty("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);

            int responseCode = conn.getResponseCode();
            if (responseCode >= 300 && responseCode < 400) {
                String redirectUrl = conn.getHeaderField("Location");
                if (redirectUrl != null) {
                    saveImageFromUrlAsJpg(redirectUrl, targetPath, maxWidth, maxHeight, quality);
                    return;
                }
            }

            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP error " + responseCode + " while downloading image from " + imageUrl);
            }

            try (InputStream in = conn.getInputStream()) {
                saveAsJpg(in, targetPath, maxWidth, maxHeight, quality);
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static byte[] optimizeToJpgBytes(byte[] bytes, int maxWidth, int maxHeight, float quality) {
        BufferedImage originalImage;
        try {
            originalImage = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            return null;
        }
        if (originalImage == null) {
            return null;
        }

        int origW = originalImage.getWidth();
        int origH = originalImage.getHeight();
        boolean needsResize = origW > maxWidth || origH > maxHeight;
        boolean alreadyJpeg = isJpeg(bytes);

        // If already a reasonably compact JPEG within dimension limits, skip re-encoding
        int skipReencodeLimit = (maxWidth >= HERO_MAX_WIDTH) ? 350_000 : 150_000;
        if (alreadyJpeg && !needsResize && bytes.length <= skipReencodeLimit) {
            return bytes;
        }

        int targetW = origW;
        int targetH = origH;
        if (needsResize) {
            double scale = Math.min((double) maxWidth / origW, (double) maxHeight / origH);
            targetW = Math.max(1, (int) Math.round(origW * scale));
            targetH = Math.max(1, (int) Math.round(origH * scale));
        }

        BufferedImage rgbImage = scaleToRgb(originalImage, targetW, targetH);

        try {
            byte[] encoded = encodeJpeg(rgbImage, quality);
            // If no resize was needed and the original JPEG was already smaller, keep original bytes
            if (alreadyJpeg && !needsResize && encoded.length >= bytes.length) {
                return bytes;
            }
            return encoded;
        } catch (IOException e) {
            return alreadyJpeg ? bytes : null;
        }
    }

    private static BufferedImage scaleToRgb(BufferedImage src, int targetW, int targetH) {
        BufferedImage current = src;
        int w = src.getWidth();
        int h = src.getHeight();

        // Multi-step 2x downscale when shrinking significantly for sharper output
        while (w > targetW * 2 && h > targetH * 2) {
            int nextW = Math.max(targetW, w / 2);
            int nextH = Math.max(targetH, h / 2);
            BufferedImage step = new BufferedImage(nextW, nextH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = step.createGraphics();
            applyQualityHints(g);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, nextW, nextH);
            g.drawImage(current, 0, 0, nextW, nextH, null);
            g.dispose();
            current = step;
            w = nextW;
            h = nextH;
        }

        if (w == targetW && h == targetH && current.getType() == BufferedImage.TYPE_INT_RGB) {
            return current;
        }

        BufferedImage rgbImage = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = rgbImage.createGraphics();
        applyQualityHints(g2d);
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, targetW, targetH);
        g2d.drawImage(current, 0, 0, targetW, targetH, null);
        g2d.dispose();
        return rgbImage;
    }

    private static void applyQualityHints(Graphics2D g2d) {
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (writers.hasNext()) {
            ImageWriter writer = writers.next();
            try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
                writer.setOutput(ios);
                ImageWriteParam param = writer.getDefaultWriteParam();
                if (param.canWriteCompressed()) {
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(Math.max(0.1f, Math.min(1.0f, quality)));
                }
                if (param.canWriteProgressive()) {
                    param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
                }
                writer.write(null, new IIOImage(image, null, null), param);
            } finally {
                writer.dispose();
            }
        } else {
            ImageIO.write(image, "jpg", baos);
        }
        return baos.toByteArray();
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length > 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8;
    }
}

