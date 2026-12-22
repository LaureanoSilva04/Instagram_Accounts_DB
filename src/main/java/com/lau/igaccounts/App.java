package com.lau.igaccounts;

import com.lau.igaccounts.capture.AdbCaptureService;
import com.lau.igaccounts.cli.Menu;
import com.lau.igaccounts.compare.AccountComparator;
import com.lau.igaccounts.config.Settings;
import com.lau.igaccounts.domain.UsernameParser;
import com.lau.igaccounts.ocr.OcrService;
import com.lau.igaccounts.storage.AccountRepository;

public final class App {

    public static void main(String[] args) {
        Settings settings = Settings.load();
        UsernameParser parser = new UsernameParser(settings.minLength(), settings.maxLength());
        OcrService ocr = new OcrService(settings, parser);
        AccountRepository repository = new AccountRepository();
        AdbCaptureService capture = new AdbCaptureService(settings, ocr);

        new Menu(settings, ocr, repository, new AccountComparator(), capture).run();
    }
}
