package com.lau.igaccounts.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UsernameParserTest {

    private final UsernameParser parser = new UsernameParser(3, 30);

    @Test
    void extraeUsuariosYDescartaRuido() {
        String ocr = """
                @Lau.92  Laura Gomez
                Follow
                sugeridos
                juan_perez  Seguir
                12345
                user.name_7
                """;

        List<Account> accounts = parser.parse(ocr);

        assertEquals(List.of(new Account("lau.92"), new Account("juan_perez"),
                new Account("user.name_7")), accounts);
    }

    @Test
    void tomaSoloElPrimerUsuarioDeCadaLinea() {
        assertEquals(new Account("lau"), parser.parseLine("lau Maria Seguir"));
    }

    @Test
    void ignoraNumerosYPalabrasDeLaInterfaz() {
        assertNull(parser.parseLine("123456"));
        assertNull(parser.parseLine("Seguir"));
        assertNull(parser.parseLine("   "));
    }

    @Test
    void conservaGuionBajoFinal() {
        assertEquals(new Account("lau_"), parser.parseLine("@lau_"));
    }
}
