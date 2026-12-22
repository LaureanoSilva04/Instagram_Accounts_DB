package com.lau.igaccounts.capture;

import com.lau.igaccounts.config.Settings;
import com.lau.igaccounts.ocr.FollowersEndDetector;
import com.lau.igaccounts.ocr.OcrService;
import com.lau.igaccounts.ocr.ScreenshotCropper;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Automatiza capturas de Instagram en un dispositivo Android conectado por ADB. */
public final class AdbCaptureService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern SIZE = Pattern.compile("(\\d+)x(\\d+)");
    private static final int CMD_TIMEOUT_SECONDS = 20;

    private final Settings settings;
    private final OcrService ocr;
    private final ScreenshotCropper cropper;

    public AdbCaptureService(Settings settings, OcrService ocr) {
        this.settings = settings;
        this.ocr = ocr;
        this.cropper = new ScreenshotCropper(settings);
    }

    public Path captureLoop(int maxCaptures) throws Exception {
        checkAdbAvailable();
        String device = resolveDevice();
        int[] size = readScreenSize(device);
        int width = size[0];
        int height = size[1];

        int x = clamp((int) Math.round(width * settings.adbSwipeX()), 1, width - 2);
        int startY = clamp((int) Math.round(height * settings.adbSwipeStartY()), 1, height - 2);
        int endY = clamp((int) Math.round(height * settings.adbSwipeEndY()), 1, height - 2);

        Path outDir = settings.capturesDir().resolve("auto_" + STAMP.format(LocalDateTime.now()));
        Files.createDirectories(outDir);

        System.out.println("Dispositivo: " + device + " (" + width + "x" + height + ")");
        System.out.println("Guardando en: " + outDir.toAbsolutePath());
        System.out.println("Swipe: x=" + x + " y=" + startY + " -> " + endY + " (" + settings.adbSwipeDurationMs() + "ms)");
        System.out.println("Máx. capturas: " + maxCaptures + ", fin tras " + settings.adbEndAfterSameScreens() + " pantallas iguales.");

        long previousSignature = Long.MIN_VALUE;
        int sameCount = 0;

        for (int i = 1; i <= maxCaptures; i++) {
            BufferedImage screenshot = readScreenshot(device);
            FollowersEndDetector.Detection end = ocr.detectEnd(screenshot);
            BufferedImage toSave = ocr.trimAt(screenshot, end);
            if (toSave == null) {
                System.out.println("Final de seguidores detectado: '" + end.matchedText()
                        + "'. La captura no contenía seguidores, se descarta.");
                break;
            }

            Path file = outDir.resolve(String.format("captura_%04d.png", i));
            ImageIO.write(toSave, "png", file.toFile());

            long signature = signature(cropper.cropByRatios(toSave));
            if (signature == previousSignature) {
                sameCount++;
            } else {
                sameCount = 0;
                previousSignature = signature;
            }
            System.out.println("Captura " + i + " guardada"
                    + (end.detected() ? " (recortada antes de '" + end.matchedText() + "')" : "")
                    + (sameCount > 0 ? " (igual a la anterior x" + sameCount + ")" : ""));

            if (end.detected()) {
                System.out.println("Se detectó el final de la lista: '" + end.matchedText()
                        + "'. Se detiene la captura sin deslizar más.");
                break;
            }
            if (sameCount >= settings.adbEndAfterSameScreens() - 1) {
                System.out.println("Se detectó el final de la lista (pantalla repetida).");
                break;
            }
            if (i == maxCaptures) {
                System.out.println("Se alcanzó el máximo de capturas.");
                break;
            }

            swipe(device, x, startY, x, endY, settings.adbSwipeDurationMs());
            Thread.sleep(settings.adbDelayMs());
        }

        return outDir;
    }

    public void checkAdbAvailable() throws IOException {
        try {
            CommandResult r = run(List.of(settings.adbPath(), "version"), false);
            if (r.exitCode != 0) {
                throw new IOException("adb no respondió correctamente: " + r.stderr);
            }
        } catch (IOException e) {
            throw new IOException("No se encontró adb ('" + settings.adbPath() + "'). Instala android-tools-adb y verifica que esté en el PATH.", e);
        }
    }

    public String resolveDevice() throws IOException {
        CommandResult r = run(adbBaseArgs("devices", "-l"), false);
        if (r.exitCode != 0) {
            throw new IOException("No se pudo listar dispositivos adb: " + r.stderr);
        }
        List<String> devices = new ArrayList<>();
        for (String line : r.stdout.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("List of devices")) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            if (parts.length >= 2 && "device".equals(parts[1])) {
                devices.add(parts[0]);
            } else if (parts.length >= 2 && parts[1].endsWith("unauthorized")) {
                throw new IOException("El dispositivo " + parts[0] + " no autorizó la depuración USB. Acepta la huella RSA en el celular.");
            }
        }
        if (devices.isEmpty()) {
            throw new IOException("No hay dispositivos adb conectados. Conecta el celular por USB y activa la depuración USB.");
        }
        if (!settings.adbDevice().isEmpty()) {
            if (devices.contains(settings.adbDevice())) {
                return settings.adbDevice();
            }
            throw new IOException("El dispositivo configurado '" + settings.adbDevice() + "' no está conectado. Disponibles: " + devices);
        }
        if (devices.size() > 1) {
            System.out.println("Hay varios dispositivos; se usará el primero: " + devices.get(0) + ". Puedes fijar adb.device en config.properties.");
        }
        return devices.get(0);
    }

    public int[] readScreenSize(String device) throws IOException {
        CommandResult r = run(adbDeviceArgs(device, "shell", "wm", "size"), false);
        if (r.exitCode != 0) {
            throw new IOException("No se pudo leer el tamaño de pantalla: " + r.stderr);
        }
        Matcher m = SIZE.matcher(r.stdout);
        int width = -1;
        int height = -1;
        while (m.find()) { // usa el último match (override size si existe)
            width = Integer.parseInt(m.group(1));
            height = Integer.parseInt(m.group(2));
        }
        if (width <= 0 || height <= 0) {
            throw new IOException("No se pudo interpretar el tamaño de pantalla: " + r.stdout.strip());
        }
        return new int[]{width, height};
    }

    private BufferedImage readScreenshot(String device) throws IOException {
        CommandResult r = run(adbDeviceArgs(device, "exec-out", "screencap", "-p"), true);
        if (r.exitCode != 0) {
            throw new IOException("Falló la captura adb: " + r.stderr);
        }
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(r.bytes));
        if (image == null) {
            throw new IOException("adb devolvió una captura inválida (" + r.bytes.length + " bytes)");
        }
        return image;
    }

    private void swipe(String device, int x1, int y1, int x2, int y2, int durationMs) throws IOException {
        CommandResult r = run(adbDeviceArgs(device, "shell", "input", "swipe",
                Integer.toString(x1), Integer.toString(y1), Integer.toString(x2), Integer.toString(y2),
                Integer.toString(durationMs)), false);
        if (r.exitCode != 0) {
            throw new IOException("Falló el swipe adb: " + r.stderr);
        }
    }

    private List<String> adbBaseArgs(String... tail) {
        List<String> cmd = new ArrayList<>();
        cmd.add(settings.adbPath());
        cmd.addAll(List.of(tail));
        return cmd;
    }

    private List<String> adbDeviceArgs(String device, String... tail) {
        List<String> cmd = new ArrayList<>();
        cmd.add(settings.adbPath());
        cmd.add("-s");
        cmd.add(device);
        cmd.addAll(List.of(tail));
        return cmd;
    }

    private static CommandResult run(List<String> command, boolean binaryStdout) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false);
        Process process = pb.start();

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        Thread errThread = new Thread(() -> copy(process.getErrorStream(), stderr));
        errThread.setDaemon(true);
        errThread.start();

        copy(process.getInputStream(), stdout);
        boolean finished;
        try {
            finished = process.waitFor(CMD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new IOException("Comando interrumpido: " + command, e);
        }
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("Timeout ejecutando: " + command);
        }
        try {
            errThread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        String err = stderr.toString(java.nio.charset.StandardCharsets.UTF_8).strip();
        String outText = binaryStdout ? "" : stdout.toString(java.nio.charset.StandardCharsets.UTF_8);
        return new CommandResult(process.exitValue(), outText, err, stdout.toByteArray());
    }

    private static void copy(InputStream in, ByteArrayOutputStream out) {
        try (in) {
            in.transferTo(out);
        } catch (IOException ignored) {
            // el proceso ya reportará el fallo por exit code/timeout
        }
    }

    /** Firma simple (aHash) sobre una versión reducida para detectar pantalla repetida. */
    static long signature(BufferedImage image) {
        if (image == null) {
            return Long.MIN_VALUE;
        }
        BufferedImage small = new BufferedImage(9, 8, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = small.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, 9, 8, null);
        } finally {
            g.dispose();
        }
        long hash = 0L;
        int bit = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int left = small.getRGB(x, y) & 0xFF;
                int right = small.getRGB(x + 1, y) & 0xFF;
                if (left > right) {
                    hash |= (1L << bit);
                }
                bit++;
            }
        }
        return hash;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record CommandResult(int exitCode, String stdout, String stderr, byte[] bytes) {
    }
}
