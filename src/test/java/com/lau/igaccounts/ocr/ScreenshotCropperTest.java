package com.lau.igaccounts.ocr;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenshotCropperTest {

    @Test
    void detectaCapturaCompletaTipoInstagram() {
        BufferedImage full = new BufferedImage(1080, 2340, BufferedImage.TYPE_INT_RGB);
        assertTrue(ScreenshotCropper.isLikelyFullScreenshot(full));
    }

    @Test
    void noRecortaImagenesYaRecortadas() {
        BufferedImage cropped = new BufferedImage(464, 1904, BufferedImage.TYPE_INT_RGB);
        assertFalse(ScreenshotCropper.isLikelyFullScreenshot(cropped));
    }

    @Test
    void reconocePalabrasAncla() {
        assertTrue(ScreenshotCropper.isHeaderWord("seguidores"));
        assertTrue(ScreenshotCropper.isHeaderWord("following"));
        assertTrue(ScreenshotCropper.isActionButton("message"));
        assertTrue(ScreenshotCropper.isActionButton("seguir"));
        assertFalse(ScreenshotCropper.isActionButton("lau.92"));
    }
}
