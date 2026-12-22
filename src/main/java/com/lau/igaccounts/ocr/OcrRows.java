package com.lau.igaccounts.ocr;

import net.sourceforge.tess4j.Word;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Utilidades compartidas para trabajar con las palabras devueltas por Tesseract. */
public final class OcrRows {

    private OcrRows() {
    }

    /** Filtra palabras vacías y las ordena por fila (Y) y luego por columna (X). */
    public static List<Word> sortWords(List<Word> words) {
        if (words == null) {
            return List.of();
        }
        return words.stream()
                .filter(w -> w != null && w.getText() != null && !w.getText().isBlank()
                        && w.getBoundingBox() != null)
                .sorted(Comparator.comparingInt((Word w) -> w.getBoundingBox().y)
                        .thenComparingInt(w -> w.getBoundingBox().x))
                .toList();
    }

    /** Agrupa palabras cuya coordenada Y está cerca, con tolerancia según su altura. */
    public static List<List<Word>> groupByRow(List<Word> sorted) {
        List<List<Word>> rows = new ArrayList<>();
        if (sorted.isEmpty()) {
            return rows;
        }
        int totalHeight = sorted.stream().mapToInt(w -> w.getBoundingBox().height).sum();
        int tolerance = Math.max(8, totalHeight / sorted.size() / 2);

        int currentY = sorted.get(0).getBoundingBox().y;
        for (Word word : sorted) {
            int y = word.getBoundingBox().y;
            if (rows.isEmpty() || Math.abs(y - currentY) > tolerance) {
                rows.add(new ArrayList<>());
                currentY = y;
            }
            rows.get(rows.size() - 1).add(word);
        }
        return rows;
    }

    /** Texto de una fila, con las palabras separadas por un espacio. */
    public static String text(List<Word> row) {
        if (row == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Word word : row) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(word.getText().strip());
        }
        return sb.toString();
    }
}
