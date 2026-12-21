package com.lau.igaccounts.ocr;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;

/** Preprocesado básico pensado para capturas de móvil: escala, gris, contraste y umbral. */
public final class ImagePreprocessor {

    private ImagePreprocessor() {
    }

    public static BufferedImage prepare(BufferedImage source) {
        BufferedImage scaled = upscale(source);
        BufferedImage gray = toGray(scaled);
        invertIfDark(gray);
        BufferedImage stretched = stretchContrast(gray);
        return binarizeOtsu(stretched);
    }

    private static BufferedImage upscale(BufferedImage source) {
        double factor = Math.min(2.0, Math.max(1.0, 1400.0 / source.getWidth()));
        if (factor == 1.0) {
            return source;
        }
        int width = (int) Math.round(source.getWidth() * factor);
        int height = (int) Math.round(source.getHeight() * factor);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    private static BufferedImage toGray(BufferedImage source) {
        BufferedImage gray = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        new ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null).filter(source, gray);
        return gray;
    }

    /** Invierte el modo oscuro para dejar texto negro sobre fondo claro. */
    private static void invertIfDark(BufferedImage gray) {
        long sum = 0;
        int pixels = gray.getWidth() * gray.getHeight();
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                sum += gray.getRGB(x, y) & 0xFF;
            }
        }
        if (sum / pixels >= 110) {
            return;
        }
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                int v = gray.getRGB(x, y) & 0xFF;
                setGray(gray, x, y, 255 - v);
            }
        }
    }

    /** Estira el rango de grises entre el percentil 1 y el 99 para ganar contraste. */
    private static BufferedImage stretchContrast(BufferedImage gray) {
        int[] histogram = histogram(gray);
        int total = gray.getWidth() * gray.getHeight();
        int low = percentile(histogram, total, 0.01);
        int high = percentile(histogram, total, 0.99);
        if (high - low < 10) {
            return gray;
        }
        byte[] lut = new byte[256];
        for (int i = 0; i < 256; i++) {
            int value = (int) Math.round((i - low) * 255.0 / (high - low));
            lut[i] = (byte) Math.max(0, Math.min(255, value));
        }
        BufferedImage result = new BufferedImage(gray.getWidth(), gray.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                setGray(result, x, y, lut[gray.getRGB(x, y) & 0xFF] & 0xFF);
            }
        }
        return result;
    }

    /** Umbral de Otsu: buen equilibrio para texto sobre fondos claros uniformes. */
    private static BufferedImage binarizeOtsu(BufferedImage gray) {
        int[] histogram = histogram(gray);
        int total = gray.getWidth() * gray.getHeight();
        double sum = 0;
        for (int i = 0; i < 256; i++) {
            sum += i * (double) histogram[i];
        }

        double backgroundWeight = 0;
        double backgroundSum = 0;
        double bestVariance = -1;
        int threshold = 127;

        for (int t = 0; t < 256; t++) {
            backgroundWeight += histogram[t];
            if (backgroundWeight == 0) {
                continue;
            }
            double foregroundWeight = total - backgroundWeight;
            if (foregroundWeight == 0) {
                break;
            }
            backgroundSum += t * (double) histogram[t];
            double backgroundMean = backgroundSum / backgroundWeight;
            double foregroundMean = (sum - backgroundSum) / foregroundWeight;
            double variance = backgroundWeight * foregroundWeight
                    * (backgroundMean - foregroundMean) * (backgroundMean - foregroundMean);
            if (variance > bestVariance) {
                bestVariance = variance;
                threshold = t;
            }
        }

        BufferedImage result = new BufferedImage(gray.getWidth(), gray.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                int v = gray.getRGB(x, y) & 0xFF;
                setGray(result, x, y, v < threshold ? 0 : 255);
            }
        }
        return result;
    }

    private static int[] histogram(BufferedImage gray) {
        int[] histogram = new int[256];
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                histogram[gray.getRGB(x, y) & 0xFF]++;
            }
        }
        return histogram;
    }

    private static int percentile(int[] histogram, int total, double fraction) {
        int target = (int) Math.round(total * fraction);
        int count = 0;
        for (int i = 0; i < 256; i++) {
            count += histogram[i];
            if (count >= target) {
                return i;
            }
        }
        return 255;
    }

    private static void setGray(BufferedImage image, int x, int y, int value) {
        image.setRGB(x, y, (0xFF000000) | (value << 16) | (value << 8) | value);
    }
}
