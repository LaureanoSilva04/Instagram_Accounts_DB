package com.lau.igaccounts.ocr;

import com.lau.igaccounts.config.Settings;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.Word;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Recorta capturas completas de Instagram para dejar la columna de usuarios.
 *
 * <p>En modo {@code auto} solo recorta imágenes que parecen una captura completa
 * (portrait, ancha). Las imágenes ya recortadas se dejan intactas.</p>
 */
public final class ScreenshotCropper {

    private static final double MIN_FULL_ASPECT = 0.35;   // ancho/alto mínimo de captura completa
    private static final double MAX_CROPPED_ASPECT = 0.42; // por debajo de esto ya parece recorte
    private static final double MIN_WIDTH_FOR_AUTO = 700;  // las capturas completas suelen ser anchas

    private final Settings settings;

    public ScreenshotCropper(Settings settings) {
        this.settings = settings;
    }

    public BufferedImage crop(BufferedImage source, Path originalPath, Tesseract tesseract) {
        if ("off".equals(settings.cropMode()) || source == null) {
            return source;
        }

        boolean likelyFull = isLikelyFullScreenshot(source);
        if ("auto".equals(settings.cropMode()) && !likelyFull) {
            return source;
        }

        Rectangle rect = ratioRect(source);
        rect = refineWithAnchors(source, rect, tesseract);
        rect = clamp(rect, source.getWidth(), source.getHeight());

        if (rect.width < 120 || rect.height < 120) {
            return source;
        }

        BufferedImage cropped = source.getSubimage(rect.x, rect.y, rect.width, rect.height);
        saveDebug(cropped, originalPath);
        return cropped;
    }

    /** Recorte determinista por ratios (sin OCR). Útil para comparar pantallas. */
    public BufferedImage cropByRatios(BufferedImage source) {
        if (source == null) {
            return null;
        }
        Rectangle rect = clamp(ratioRect(source), source.getWidth(), source.getHeight());
        if (rect.width < 120 || rect.height < 120) {
            return source;
        }
        return source.getSubimage(rect.x, rect.y, rect.width, rect.height);
    }

    static boolean isLikelyFullScreenshot(BufferedImage image) {
        double aspect = (double) image.getWidth() / (double) image.getHeight();
        return image.getWidth() >= MIN_WIDTH_FOR_AUTO
                && aspect >= MIN_FULL_ASPECT
                && aspect > MAX_CROPPED_ASPECT;
    }

    private Rectangle ratioRect(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        int x = (int) Math.round(w * settings.cropLeft());
        int y = (int) Math.round(h * settings.cropTop());
        int x2 = (int) Math.round(w * settings.cropRight());
        int y2 = (int) Math.round(h * settings.cropBottom());
        return new Rectangle(x, y, Math.max(1, x2 - x), Math.max(1, y2 - y));
    }

    /**
     * Ajusta el recorte usando palabras detectadas por OCR: baja el tope si encuentra
     * cabeceras ("followers/seguidores/...") y recorta a la derecha antes de botones.
     */
    private Rectangle refineWithAnchors(BufferedImage source, Rectangle base, Tesseract tesseract) {
        List<Word> words;
        try {
            words = tesseract.getWords(source, ITessAPI.TessPageIteratorLevel.RIL_WORD);
        } catch (RuntimeException e) {
            return base; // si el OCR falla, nos quedamos con el recorte por ratios
        }
        if (words == null || words.isEmpty()) {
            return base;
        }

        int top = base.y;
        int right = base.x + base.width;
        int headerBottom = -1;
        int buttonLeft = Integer.MAX_VALUE;

        for (Word word : words) {
            String text = normalize(word.getText());
            Rectangle b = word.getBoundingBox();
            if (text.isEmpty() || b == null) {
                continue;
            }

            if (isHeaderWord(text) && b.y < source.getHeight() * 0.45) {
                headerBottom = Math.max(headerBottom, b.y + b.height);
            }
            if (isActionButton(text) && b.x > source.getWidth() * 0.45) {
                buttonLeft = Math.min(buttonLeft, b.x);
            }
        }

        if (headerBottom > 0) {
            int candidateTop = headerBottom + (int) Math.round(source.getHeight() * 0.01);
            int maxTop = (int) Math.round(source.getHeight() * 0.45);
            if (candidateTop > top && candidateTop < maxTop) {
                top = candidateTop;
            }
        }

        if (buttonLeft < Integer.MAX_VALUE) {
            int candidateRight = buttonLeft - (int) Math.round(source.getWidth() * 0.01);
            int minRight = base.x + (int) Math.round(base.width * 0.55);
            if (candidateRight > minRight && candidateRight < right) {
                right = candidateRight;
            }
        }

        // No mover el borde izquierdo: contiene avatar+usuario y la detección es ruidosa.
        return new Rectangle(base.x, top, Math.max(1, right - base.x),
                Math.max(1, (base.y + base.height) - top));
    }

    static boolean isHeaderWord(String normalized) {
        return switch (normalized) {
            case "followers", "following", "seguidores", "siguiendo", "followers,", "following,",
                    "mutual", "mutuos", "for", "you", "para", "ti" -> true;
            default -> false;
        };
    }

    static boolean isActionButton(String normalized) {
        return switch (normalized) {
            case "message", "mensaje", "mensajes", "follow", "seguir", "following", "siguiendo",
                    "requested", "solicitado" -> true;
            default -> false;
        };
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-záéíóúñü]", "").strip();
    }

    private static Rectangle clamp(Rectangle rect, int width, int height) {
        int x = Math.max(0, Math.min(rect.x, width - 1));
        int y = Math.max(0, Math.min(rect.y, height - 1));
        int w = Math.max(1, Math.min(rect.width, width - x));
        int h = Math.max(1, Math.min(rect.height, height - y));
        return new Rectangle(x, y, w, h);
    }

    private void saveDebug(BufferedImage image, Path originalPath) {
        if (!settings.cropDebug() || originalPath == null) {
            return;
        }
        try {
            Path dir = settings.dataDir().resolve("debug");
            Files.createDirectories(dir);
            String name = originalPath.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String base = (dot > 0 ? name.substring(0, dot) : name) + "-crop.png";
            ImageIO.write(image, "png", dir.resolve(base).toFile());
        } catch (IOException ignored) {
            // el debug no debe romper el escaneo
        }
    }

    /** Para mostrar en logs/tests qué decisión tomó el modo auto. */
    public String describeDecision(BufferedImage source) {
        double aspect = (double) source.getWidth() / (double) source.getHeight();
        return "mode=" + settings.cropMode() + " size=" + source.getWidth() + "x" + source.getHeight()
                + " aspect=" + String.format(Locale.ROOT, "%.2f", aspect)
                + " likelyFull=" + isLikelyFullScreenshot(source);
    }
}
