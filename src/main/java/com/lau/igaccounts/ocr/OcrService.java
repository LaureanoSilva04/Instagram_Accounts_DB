package com.lau.igaccounts.ocr;

import com.lau.igaccounts.config.Settings;
import com.lau.igaccounts.domain.Account;
import com.lau.igaccounts.domain.UsernameParser;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.Word;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Servicio de OCR. Reconoce palabras, las agrupa por filas y aplica el parser. */
public final class OcrService {

    private static final List<String> EXTENSIONS = List.of(".png", ".jpg", ".jpeg", ".bmp", ".gif");

    private final Tesseract tesseract;
    private final UsernameParser parser;
    private final ScreenshotCropper cropper;

    public OcrService(Settings settings, UsernameParser parser) {
        this.parser = parser;
        this.cropper = new ScreenshotCropper(settings);
        this.tesseract = new Tesseract();
        this.tesseract.setLanguage(settings.language());
        String dataPath = settings.dataPath().isEmpty()
                ? findTessdata(settings.language())
                : settings.dataPath();
        if (!dataPath.isEmpty()) {
            this.tesseract.setDatapath(dataPath);
        }
        this.tesseract.setPageSegMode(ITessAPI.TessPageSegMode.PSM_SPARSE_TEXT);
        this.tesseract.setVariable("user_defined_dpi", "70");
    }

    public List<OcrCandidate> scan(Path image) throws IOException, TesseractException {
        BufferedImage original = ImageIO.read(image.toFile());
        if (original == null) {
            throw new IOException("Formato de imagen no soportado: " + image);
        }
        BufferedImage cropped = cropper.crop(original, image, tesseract);
        BufferedImage prepared = ImagePreprocessor.prepare(cropped);
        List<Word> words = tesseract.getWords(prepared, ITessAPI.TessPageIteratorLevel.RIL_WORD);

        List<Word> sorted = words.stream()
                .filter(w -> w.getText() != null && !w.getText().isBlank())
                .sorted(Comparator.comparingInt((Word w) -> w.getBoundingBox().y)
                        .thenComparingInt(w -> w.getBoundingBox().x))
                .toList();

        List<OcrCandidate> candidates = new ArrayList<>();
        for (List<Word> row : groupByRow(sorted)) {
            String text = row.stream()
                    .map(w -> w.getText().strip())
                    .reduce((a, b) -> a + " " + b)
                    .orElse("");
            Account account = parser.parseLine(text);
            if (account != null) {
                candidates.add(new OcrCandidate(account, row.get(0).getConfidence(),
                        image.getFileName().toString()));
            }
        }
        return candidates;
    }

    /** Escanea todas las imágenes de una carpeta. Si una falla, avisa y sigue. */
    public List<OcrCandidate> scanAll(Path dir) {
        List<OcrCandidate> all = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            System.out.println("La carpeta de capturas no existe: " + dir);
            return all;
        }
        List<Path> images;
        try (Stream<Path> stream = Files.list(dir)) {
            images = stream
                    .filter(Files::isRegularFile)
                    .filter(OcrService::isImage)
                    .sorted()
                    .toList();
        } catch (IOException e) {
            System.out.println("No se pudo listar " + dir + ": " + e.getMessage());
            return all;
        }

        for (Path image : images) {
            try {
                System.out.println("Escaneando: " + image.getFileName());
                all.addAll(scan(image));
            } catch (IOException | TesseractException e) {
                System.out.println("No se pudo escanear " + image.getFileName() + ": " + e.getMessage());
            }
        }
        return all;
    }

    /** Busca el tessdata del sistema cuando el usuario no configuró una ruta. */
    private static String findTessdata(String language) {
        String trainedData = language + ".traineddata";
        List<Path> candidates = List.of(
                Path.of("tessdata"),
                Path.of("/usr/share/tesseract-ocr/5/tessdata"),
                Path.of("/usr/share/tesseract-ocr/4.00/tessdata"),
                Path.of("/usr/share/tessdata"),
                Path.of("/usr/local/share/tessdata")
        );
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate.resolve(trainedData))) {
                return candidate.toString();
            }
        }
        return "";
    }

    private static boolean isImage(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    /** Agrupa palabras cuya coordenada Y está cerca, con tolerancia según su altura. */
    private static List<List<Word>> groupByRow(List<Word> sorted) {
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
}
