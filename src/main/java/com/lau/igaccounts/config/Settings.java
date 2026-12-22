package com.lau.igaccounts.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Configuración cargada desde {@code config.properties} en el directorio de trabajo.
 * Si el archivo no existe se usan los valores por defecto.
 */
public final class Settings {

    private static final String FILE = "config.properties";

    private final Path capturesDir;
    private final Path dataDir;
    private final String language;
    private final String dataPath;
    private final int minLength;
    private final int maxLength;
    private final String cropMode;
    private final double cropLeft;
    private final double cropTop;
    private final double cropRight;
    private final double cropBottom;
    private final boolean cropDebug;
    private final String adbPath;
    private final String adbDevice;
    private final int adbMaxCaptures;
    private final int adbDelayMs;
    private final double adbSwipeX;
    private final double adbSwipeStartY;
    private final double adbSwipeEndY;
    private final int adbSwipeDurationMs;
    private final int adbEndAfterSameScreens;
    private final boolean endDetect;
    private final int endTrimMarginPx;
    private final int endMinKeepHeight;
    private final int endMinConfidence;

    private Settings(Properties p) {
        this.capturesDir = Path.of(read(p, "capturas.dir", "capturas"));
        this.dataDir = Path.of(read(p, "datos.dir", "datos"));
        this.language = read(p, "ocr.language", "eng").strip();
        this.dataPath = read(p, "ocr.datapath", "").strip();
        this.minLength = Integer.parseInt(read(p, "username.min-length", "3").strip());
        this.maxLength = Integer.parseInt(read(p, "username.max-length", "30").strip());
        if (minLength < 1 || maxLength < minLength) {
            throw new IllegalArgumentException("Longitudes de usuario inválidas en config.properties");
        }
        this.cropMode = read(p, "crop.mode", "auto").strip().toLowerCase(Locale.ROOT);
        if (!cropMode.equals("auto") && !cropMode.equals("manual") && !cropMode.equals("off")) {
            throw new IllegalArgumentException("crop.mode debe ser auto, manual u off");
        }
        this.cropLeft = readRatio(p, "crop.left", 0.03);
        this.cropTop = readRatio(p, "crop.top", 0.27);
        this.cropRight = readRatio(p, "crop.right", 0.67);
        this.cropBottom = readRatio(p, "crop.bottom", 0.94);
        if (cropLeft < 0 || cropTop < 0 || cropRight > 1 || cropBottom > 1
                || cropLeft >= cropRight || cropTop >= cropBottom) {
            throw new IllegalArgumentException("Ratios de recorte inválidos en config.properties");
        }
        this.cropDebug = Boolean.parseBoolean(read(p, "crop.debug", "false").strip());
        this.adbPath = read(p, "adb.path", "adb").strip();
        this.adbDevice = read(p, "adb.device", "").strip();
        this.adbMaxCaptures = readInt(p, "adb.maxCaptures", 800, 1, 100000);
        this.adbDelayMs = readInt(p, "adb.delayMs", 1200, 100, 60000);
        this.adbSwipeX = readRatio(p, "adb.swipe.x", 0.50);
        this.adbSwipeStartY = readRatio(p, "adb.swipe.startY", 0.75);
        this.adbSwipeEndY = readRatio(p, "adb.swipe.endY", 0.35);
        this.adbSwipeDurationMs = readInt(p, "adb.swipe.durationMs", 500, 50, 10000);
        this.adbEndAfterSameScreens = readInt(p, "adb.endAfterSameScreens", 5, 2, 20);
        if (adbSwipeStartY <= adbSwipeEndY) {
            throw new IllegalArgumentException("adb.swipe.startY debe ser mayor que adb.swipe.endY");
        }
        this.endDetect = Boolean.parseBoolean(read(p, "end.detect", "true").strip());
        this.endTrimMarginPx = readInt(p, "end.trimMarginPx", 12, 0, 200);
        this.endMinKeepHeight = readInt(p, "end.minKeepHeight", 120, 50, 2000);
        this.endMinConfidence = readInt(p, "end.minConfidence", 60, 0, 100);
    }

    public static Settings load() {
        Properties p = new Properties();
        Path file = Path.of(FILE);
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("No se pudo leer " + FILE, e);
            }
        }
        return new Settings(p);
    }

    private static String read(Properties p, String key, String fallback) {
        String value = p.getProperty(key);
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private static double readRatio(Properties p, String key, double fallback) {
        return Double.parseDouble(read(p, key, Double.toString(fallback)).strip());
    }

    private static int readInt(Properties p, String key, int fallback, int min, int max) {
        int value = Integer.parseInt(read(p, key, Integer.toString(fallback)).strip());
        if (value < min || value > max) {
            throw new IllegalArgumentException(key + " fuera de rango (" + min + "-" + max + ")");
        }
        return value;
    }

    public Path capturesDir() {
        return capturesDir;
    }

    public Path dataDir() {
        return dataDir;
    }

    public String language() {
        return language;
    }

    /** Ruta al directorio tessdata, o cadena vacía para usar la incluida con Tess4J. */
    public String dataPath() {
        return dataPath;
    }

    public int minLength() {
        return minLength;
    }

    public int maxLength() {
        return maxLength;
    }

    /** auto = recorta capturas completas, manual = siempre recorta, off = no recorta. */
    public String cropMode() {
        return cropMode;
    }

    public double cropLeft() {
        return cropLeft;
    }

    public double cropTop() {
        return cropTop;
    }

    public double cropRight() {
        return cropRight;
    }

    public double cropBottom() {
        return cropBottom;
    }

    public boolean cropDebug() {
        return cropDebug;
    }

    public String adbPath() {
        return adbPath;
    }

    public String adbDevice() {
        return adbDevice;
    }

    public int adbMaxCaptures() {
        return adbMaxCaptures;
    }

    public int adbDelayMs() {
        return adbDelayMs;
    }

    public double adbSwipeX() {
        return adbSwipeX;
    }

    public double adbSwipeStartY() {
        return adbSwipeStartY;
    }

    public double adbSwipeEndY() {
        return adbSwipeEndY;
    }

    public int adbSwipeDurationMs() {
        return adbSwipeDurationMs;
    }

    public int adbEndAfterSameScreens() {
        return adbEndAfterSameScreens;
    }

    /** true = recorta antes de "Suggested for you" al capturar y al escanear. */
    public boolean endDetect() {
        return endDetect;
    }

    public int endTrimMarginPx() {
        return endTrimMarginPx;
    }

    public int endMinKeepHeight() {
        return endMinKeepHeight;
    }

    public int endMinConfidence() {
        return endMinConfidence;
    }
}
