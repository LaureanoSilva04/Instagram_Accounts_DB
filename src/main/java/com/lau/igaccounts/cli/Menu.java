package com.lau.igaccounts.cli;

import com.lau.igaccounts.capture.AdbCaptureService;
import com.lau.igaccounts.compare.AccountComparator;
import com.lau.igaccounts.compare.DiffResult;
import com.lau.igaccounts.config.Settings;
import com.lau.igaccounts.domain.Account;
import com.lau.igaccounts.domain.UsernameParser;
import com.lau.igaccounts.ocr.OcrCandidate;
import com.lau.igaccounts.ocr.OcrService;
import com.lau.igaccounts.storage.AccountRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Menú de terminal: escanear, guardar y comparar. */
public final class Menu {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Settings settings;
    private final OcrService ocr;
    private final UsernameParser parser;
    private final AccountRepository repository;
    private final AccountComparator comparator;
    private final AdbCaptureService capture;
    private final Scanner in = new Scanner(System.in);
    private final TreeSet<Account> pending = new TreeSet<>();

    public Menu(Settings settings, OcrService ocr, AccountRepository repository,
                AccountComparator comparator, AdbCaptureService capture) {
        this.settings = settings;
        this.ocr = ocr;
        this.repository = repository;
        this.comparator = comparator;
        this.capture = capture;
        this.parser = new UsernameParser(settings.minLength(), settings.maxLength());
    }

    public void run() {
        System.out.println("Instagram Accounts DB");
        System.out.println("Capturas: " + settings.capturesDir() + " | Datos: " + settings.dataDir());
        while (true) {
            printOptions();
            String option;
            try {
                option = in.nextLine().strip();
            } catch (NoSuchElementException e) {
                System.out.println("\nEntrada cerrada. Hasta luego.");
                return;
            }
            try {
                switch (option) {
                    case "1" -> scan();
                    case "2" -> save();
                    case "3" -> compare();
                    case "4" -> captureFromAdb();
                    case "0" -> {
                        System.out.println("Hasta luego.");
                        return;
                    }
                    default -> System.out.println("Opción no válida.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void printOptions() {
        System.out.println("\n--- Menú (pendientes: " + pending.size() + ") ---");
        System.out.println("1. Escanear capturas");
        System.out.println("2. Guardar en archivo");
        System.out.println("3. Comparar archivos");
        System.out.println("4. Capturar desde Android (ADB)");
        System.out.println("0. Salir");
        System.out.print("Opción: ");
    }

    private void scan() {
        scanDir(settings.capturesDir());
    }

    private void scanDir(Path dir) {
        List<OcrCandidate> found = ocr.scanAll(dir);
        if (found.isEmpty()) {
            System.out.println("No se detectaron usuarios. Comprueba las capturas en " + dir.toAbsolutePath());
            return;
        }

        Map<Account, OcrCandidate> best = new TreeMap<>();
        for (OcrCandidate candidate : found) {
            best.merge(candidate.account(), candidate,
                    (a, b) -> a.confidence() >= b.confidence() ? a : b);
        }

        List<Map.Entry<Account, OcrCandidate>> entries = new ArrayList<>(best.entrySet());
        System.out.println("\nUsuarios detectados:");
        for (int i = 0; i < entries.size(); i++) {
            OcrCandidate c = entries.get(i).getValue();
            System.out.printf("%2d. %-32s conf %.0f%%  [%s]%n",
                    i + 1, c.account(), c.confidence(), c.source());
        }

        System.out.println("\nNúmeros separados por coma, A = todos, N = ninguno, +usuario = añadir uno:");
        System.out.print("Selección: ");
        String answer = in.nextLine().strip();

        List<Account> selected = new ArrayList<>();
        if (answer.equalsIgnoreCase("A")) {
            selected.addAll(best.keySet());
        } else if (!answer.equalsIgnoreCase("N") && !answer.isEmpty()) {
            if (answer.startsWith("+")) {
                Account manual = parser.parseLine(answer.substring(1));
                if (manual == null) {
                    System.out.println("Usuario no válido.");
                    return;
                }
                selected.add(manual);
            } else {
                for (String part : answer.split(",")) {
                    try {
                        int index = Integer.parseInt(part.strip());
                        if (index >= 1 && index <= entries.size()) {
                            selected.add(entries.get(index - 1).getKey());
                        } else {
                            System.out.println("Número fuera de rango: " + part.strip());
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Valor no numérico: " + part.strip());
                    }
                }
            }
        }
        pending.addAll(selected);
        System.out.println("Añadidos " + selected.size() + ". Pendientes: " + pending.size());
    }

    private void captureFromAdb() throws Exception {
        System.out.println("Antes de seguir:");
        System.out.println(" - Conecta el celular por USB y acepta la depuración.");
        System.out.println(" - Abre Instagram en la lista de seguidores, arriba del todo.");
        System.out.println(" - No toques el teléfono durante la captura.");
        System.out.print("¿Cuántas capturas tomar? (Enter = " + settings.adbMaxCaptures()
                + ", 0 = cancelar): ");
        String answer = in.nextLine().strip();
        if (answer.equals("0")) {
            return;
        }
        int max = settings.adbMaxCaptures();
        if (!answer.isEmpty()) {
            try {
                max = Integer.parseInt(answer);
            } catch (NumberFormatException e) {
                System.out.println("Número no válido.");
                return;
            }
            if (max < 1 || max > 100000) {
                System.out.println("Cantidad fuera de rango.");
                return;
            }
        }
        Path dir = capture.captureLoop(max);
        System.out.println("Capturas listas en: " + dir);
        System.out.print("¿Escanear esa carpeta ahora? (s/n): ");
        if (in.nextLine().strip().equalsIgnoreCase("s")) {
            scanDir(dir);
        } else {
            System.out.println("Puedes moverlas a " + settings.capturesDir() + " o escanear luego.");
        }
    }

    private void save() throws IOException {
        if (pending.isEmpty()) {
            System.out.println("No hay usuarios pendientes. Escanea primero.");
            return;
        }
        System.out.print("Guardar " + pending.size() + " cuentas (reemplaza el archivo actual)? (s/n): ");
        if (!in.nextLine().strip().equalsIgnoreCase("s")) {
            return;
        }
        String stamp = STAMP.format(LocalDateTime.now());
        Path snapshot = repository.saveSnapshot(settings.dataDir(), pending, stamp);
        Path current = repository.write(settings.dataDir().resolve(AccountRepository.CURRENT_FILE), pending);
        pending.clear();
        System.out.println("Snapshot: " + snapshot);
        System.out.println("Actual:   " + current);
    }

    private void compare() throws IOException {
        Path previous;
        Path current;

        System.out.print("Comparar (1) último snapshot con el actual, (2) dos archivos [1]: ");
        String mode = in.nextLine().strip();
        if (mode.equals("2")) {
            System.out.print("Archivo anterior: ");
            previous = Path.of(unquote(in.nextLine().strip()));
            System.out.print("Archivo actual:   ");
            current = Path.of(unquote(in.nextLine().strip()));
        } else {
            current = settings.dataDir().resolve(AccountRepository.CURRENT_FILE);
            List<Path> snapshots = repository.listSnapshots(settings.dataDir());
            if (snapshots.isEmpty()) {
                System.out.println("No hay snapshots en " + settings.dataDir());
                return;
            }
            previous = snapshots.get(snapshots.size() - 1);
            if (snapshots.size() >= 2) {
                previous = snapshots.get(snapshots.size() - 2);
            }
        }

        if (!Files.exists(previous) || !Files.exists(current)) {
            System.out.println("Falta alguno de los archivos:\n  " + previous + "\n  " + current);
            return;
        }

        Set<Account> before = repository.read(previous);
        Set<Account> after = repository.read(current);
        DiffResult diff = comparator.compare(before, after);

        System.out.println("\nAnterior: " + previous);
        System.out.println("Actual:   " + current);
        System.out.println(diff.render());

        System.out.print("¿Guardar informe? (s/n): ");
        if (in.nextLine().strip().equalsIgnoreCase("s")) {
            Path report = settings.dataDir().resolve("diff_" + STAMP.format(LocalDateTime.now()) + ".txt");
            Files.writeString(report, diff.render(), StandardCharsets.UTF_8);
            System.out.println("Informe: " + report);
        }
    }

    private static String unquote(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
