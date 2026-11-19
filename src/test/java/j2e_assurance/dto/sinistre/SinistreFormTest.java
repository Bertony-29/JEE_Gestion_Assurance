package j2e_assurance.dto.sinistre;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SinistreFormTest {

    private static final String DESCRIPTION = "Vol de mon véhicule cette nuit";

    private SinistreForm formulaireValide() {
        return new SinistreForm("1", LocalDate.now().minusDays(1).toString(),
                "VOL", DESCRIPTION, "1500,50");
    }

    @Test
    void accepteUneSaisieValide() {
        assertTrue(formulaireValide().valider().isEmpty());
    }

    @Test
    void accepteLaVirguleCommeSeparateurDecimal() {
        assertEquals(new BigDecimal("1500.50"), formulaireValide().getMontantEstimeValeur());
    }

    @Test
    void refuseUneDateDansLeFutur() {
        SinistreForm form = new SinistreForm("1", LocalDate.now().plusDays(1).toString(),
                "VOL", DESCRIPTION, "100");
        assertTrue(form.valider().containsKey("dateSinistre"));
    }

    @Test
    void refuseUneDateMalFormee() {
        SinistreForm form = new SinistreForm("1", "15/11/2026", "VOL", DESCRIPTION, "100");
        assertTrue(form.valider().containsKey("dateSinistre"));
    }

    @Test
    void refuseUnTypeInconnu() {
        SinistreForm form = new SinistreForm("1", LocalDate.now().toString(),
                "PIRATAGE", DESCRIPTION, "100");
        assertTrue(form.valider().containsKey("typeSinistre"));
    }

    @Test
    void refuseUneDescriptionTropCourte() {
        SinistreForm form = new SinistreForm("1", LocalDate.now().toString(),
                "VOL", "court", "100");
        assertTrue(form.valider().containsKey("description"));
    }

    @Test
    void refuseLesMontantsInvalides() {
        for (String montant : new String[]{"abc", "-5", "0", "10.123", ""}) {
            SinistreForm form = new SinistreForm("1", LocalDate.now().toString(),
                    "VOL", DESCRIPTION, montant);
            assertTrue(form.valider().containsKey("montantEstime"), "montant : " + montant);
        }
    }

    @Test
    void refuseUnContratInvalide() {
        for (String contrat : new String[]{"", "abc", "0", "-3"}) {
            SinistreForm form = new SinistreForm(contrat, LocalDate.now().toString(),
                    "VOL", DESCRIPTION, "100");
            assertTrue(form.valider().containsKey("contratId"), "contrat : " + contrat);
        }
    }

    @Test
    void signaleToutesLesErreursSiLesChampsSontNuls() {
        SinistreForm form = new SinistreForm(null, null, null, null, null);
        assertEquals(5, form.valider().size());
    }
}