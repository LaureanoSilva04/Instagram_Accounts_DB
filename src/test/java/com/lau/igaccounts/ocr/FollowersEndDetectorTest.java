package com.lau.igaccounts.ocr;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FollowersEndDetectorTest {

    @Test
    void detectaMarcadoresDeFin() {
        assertTrue(FollowersEndDetector.isEndRow("suggested for you", 90));
        assertTrue(FollowersEndDetector.isEndRow("suggestions", 90));
        assertTrue(FollowersEndDetector.isEndRow("sugeridos para ti", 90));
        assertTrue(FollowersEndDetector.isEndRow("sugerencias", 90));
    }

    @Test
    void ignoraPestanasYUsuarios() {
        assertFalse(FollowersEndDetector.isEndRow("for you", 95));
        assertFalse(FollowersEndDetector.isEndRow("para ti", 95));
        assertFalse(FollowersEndDetector.isEndRow("suggested user", 95));
        assertFalse(FollowersEndDetector.isEndRow("seguidores", 95));
        assertFalse(FollowersEndDetector.isEndRow("lau.92", 95));
    }

    @Test
    void normalizaAcentosPuntuacionYConfusionesOcr() {
        assertEquals("sugeridos para ti", FollowersEndDetector.normalize("¡Sugeridos para tí!"));
        assertEquals("suggested for you", FollowersEndDetector.normalize("Suggested for y0u"));
        assertEquals("suggested user", FollowersEndDetector.normalize("suggested_user"));
    }

    @Test
    void marcadorDeUnaPalabraNecesitaMasConfianza() {
        assertFalse(FollowersEndDetector.isEndRow("suggested", 60));
        assertTrue(FollowersEndDetector.isEndRow("suggested", 90));
    }
}
