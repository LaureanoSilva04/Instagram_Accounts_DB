package com.lau.igaccounts.ocr;

import com.lau.igaccounts.config.Settings;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.Word;

import java.awt.image.BufferedImage;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Detecta el título que marca el final de la lista de seguidores
 * ("Suggested for you" / "Sugeridos para ti") para no capturar ni escanear
 * las cuentas recomendadas que aparecen debajo.
 */
public final class FollowersEndDetector {

    private static final Set<String> END_MARKERS = Set.of(
            "suggested for you", "suggest for you", "suggestions", "suggestions for you",
            "sugeridos para ti", "sugerido para ti", "sugerida para ti", "sugerencias"
    );

    /** Confianza mínima para aceptar un marcador de una sola palabra. */
    private static final float SINGLE_WORD_CONFIDENCE = 85f;

    private final Settings settings;

    public FollowersEndDetector(Settings settings) {
        this.settings = settings;
    }

    /** Busca el marcador usando el mismo Tesseract del servicio de OCR. */
    public Detection detect(BufferedImage image, Tesseract tesseract) {
        if (!settings.endDetect() || image == null || tesseract == null) {
            return Detection.none();
        }

        List<Word> words;
        try {
            words = tesseract.getWords(image, ITessAPI.TessPageIteratorLevel.RIL_WORD);
        } catch (RuntimeException e) {
            return Detection.none(); // el escaneo normal avisará si el OCR falla
        }

        for (List<Word> row : OcrRows.groupByRow(OcrRows.sortWords(words))) {
            String text = OcrRows.text(row);
            String normalized = normalize(text);
            float confidence = maxConfidence(row);
            if (normalized.isEmpty() || confidence < settings.endMinConfidence()) {
                continue;
            }
            if (isEndRow(normalized, confidence)) {
                int y = row.get(0).getBoundingBox().y;
                return new Detection(true, y, text, confidence);
            }
        }
        return Detection.none();
    }

    /** Normaliza para comparar sin acentos, puntuación ni confusión OCR común. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String value = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        value = value.replace('0', 'o').replace('1', 'l').replace('5', 's');
        return value.replaceAll("[^a-z]+", " ").strip().replaceAll("\\s+", " ");
    }

    /**
     * Verdaderos marcadores de final. No se frenan con la pestaña "For you",
     * ni con usuarios como "suggested_user" (se normaliza a "suggested user").
     */
    static boolean isEndRow(String normalizedText, float confidence) {
        if (END_MARKERS.contains(normalizedText)) {
            return true;
        }
        boolean singleWordFallback = normalizedText.equals("suggested")
                || normalizedText.equals("sugerido")
                || normalizedText.equals("sugeridos");
        return singleWordFallback && confidence >= SINGLE_WORD_CONFIDENCE;
    }

    private static float maxConfidence(List<Word> row) {
        float max = 0f;
        for (Word word : row) {
            max = Math.max(max, word.getConfidence());
        }
        return max;
    }

    /** Resultado de la búsqueda. {@code markerY} es la Y del título en la imagen original. */
    public record Detection(boolean detected, int markerY, String matchedText, float confidence) {
        public static Detection none() {
            return new Detection(false, -1, "", 0f);
        }
    }
}
