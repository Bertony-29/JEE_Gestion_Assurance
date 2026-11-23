package j2e_assurance.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * Formats d'affichage : mêmes résultats que la balise {@code ga:date} et les {@code fmt:} de la version J2EE.
 */
class VueFormatTest {

    private final VueFormat vue = new VueFormat();

    @Test
    void datesDuModeleEtDuSqlNatif() {
        assertEquals("20/11/2026", vue.date(LocalDate.of(2026, 11, 20)));
        assertEquals("20/11/2026 à 14:05", vue.date(LocalDateTime.of(2026, 11, 20, 14, 5)));
        assertEquals("20/11/2026", vue.date(java.sql.Date.valueOf("2026-11-20")));
        assertEquals("20/11/2026 à 14:05", vue.date(Timestamp.valueOf("2026-11-20 14:05:00")));
        assertEquals("", vue.date(null));
        assertEquals("", vue.date("2026-11-20"));
    }

    @Test
    void dateIso() {
        assertEquals("05/01/2027", vue.dateIso("2027-01-05"));
        assertEquals("", vue.dateIso(""));
        assertEquals("", vue.dateIso(null));
        assertEquals("", vue.dateIso("05/01/2027"));
    }

    @Test
    void eurosAvecSeparateurDeMilliersFrancais() {
        assertEquals("1 234,50 €", vue.euros(new BigDecimal("1234.5")));
        assertEquals("0,00 €", vue.euros(BigDecimal.ZERO));
        assertEquals("", vue.euros(null));
    }

    @Test
    void decimales() {
        assertEquals("1 234,50", vue.decimal(new BigDecimal("1234.5"), 2));
        assertEquals("12,3", vue.decimal(12.34, 1));
        assertEquals("", vue.decimal(null, 2));
    }
}
