package j2e_assurance.model.sinistre;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static j2e_assurance.model.sinistre.StatutSinistre.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Machine à états des sinistres et indemnisation, sans base de données.
 */
class StatutSinistreTest {

    /** Types de sinistre proposés au formulaire (même liste que {@code SinistreForm.TYPES}, copié avec le module des sinistres). */
    private static final List<String> TYPES_PROPOSES = List.of(
            "ACCIDENT", "VOL", "INCENDIE", "DEGATS_DES_EAUX", "BRIS_DE_GLACE", "AUTRE");

    private static Set<StatutSinistre> autorisees(StatutSinistre depart) {
        return switch (depart) {
            case DECLARE -> EnumSet.of(EN_ANALYSE);
            case EN_ANALYSE -> EnumSet.of(ACCEPTE, REFUSE);
            case ACCEPTE -> EnumSet.of(INDEMNISE);
            case REFUSE, INDEMNISE -> EnumSet.noneOf(StatutSinistre.class);
        };
    }

    @Test
    void toutesLesPairesDeTransitionsSontCorrectes() {
        for (StatutSinistre depart : values()) {
            for (StatutSinistre arrivee : values()) {
                boolean attendu = autorisees(depart).contains(arrivee);
                assertEquals(attendu, depart.peutPasserA(arrivee),
                        "transition " + depart + " -> " + arrivee);
            }
        }
    }

    @Test
    void lesStatutsTerminauxNeMenentNulPart() {
        for (StatutSinistre terminal : new StatutSinistre[]{REFUSE, INDEMNISE}) {
            for (StatutSinistre arrivee : values()) {
                assertFalse(terminal.peutPasserA(arrivee), terminal + " -> " + arrivee);
            }
        }
    }

    @Test
    void aucunStatutNePeutRepasserVersLuiMeme() {
        for (StatutSinistre statut : values()) {
            assertFalse(statut.peutPasserA(statut), statut.toString());
        }
    }

    @Test
    void changerStatutSuitLeCycleEtRefuseLesSauts() {
        Sinistre sinistre = new Sinistre();
        assertEquals(DECLARE, sinistre.getStatut());
        IllegalStateException saut = assertThrows(IllegalStateException.class,
                () -> sinistre.changerStatut(ACCEPTE));
        assertTrue(saut.getMessage().contains("DECLARE"));
        assertEquals(DECLARE, sinistre.getStatut(), "un refus ne change pas le statut");
        sinistre.changerStatut(EN_ANALYSE);
        sinistre.changerStatut(REFUSE);
        assertThrows(IllegalStateException.class, () -> sinistre.changerStatut(EN_ANALYSE));
    }

    private static Sinistre sinistreAccepte() {
        Sinistre sinistre = new Sinistre();
        sinistre.changerStatut(EN_ANALYSE);
        sinistre.changerStatut(ACCEPTE);
        return sinistre;
    }

    @Test
    void indemniserRefuseUnMontantNul() {
        Sinistre sinistre = sinistreAccepte();
        assertThrows(IllegalArgumentException.class, () -> sinistre.indemniser(null));
        assertThrows(IllegalArgumentException.class, () -> sinistre.indemniser(BigDecimal.ZERO));
        assertEquals(ACCEPTE, sinistre.getStatut());
        assertNull(sinistre.getMontantIndemnisation());
    }

    @Test
    void indemniserRefuseUnMontantNegatif() {
        Sinistre sinistre = sinistreAccepte();
        assertThrows(IllegalArgumentException.class, () -> sinistre.indemniser(new BigDecimal("-0.01")));
        assertEquals(ACCEPTE, sinistre.getStatut());
        assertNull(sinistre.getMontantIndemnisation());
    }

    @Test
    void indemniserRefuseUnStatutAutreQueAccepte() {
        for (StatutSinistre statut : new StatutSinistre[]{DECLARE, EN_ANALYSE, REFUSE}) {
            Sinistre sinistre = new Sinistre();
            if (statut != DECLARE) {
                sinistre.changerStatut(EN_ANALYSE);
            }
            if (statut == REFUSE) {
                sinistre.changerStatut(REFUSE);
            }
            assertThrows(IllegalStateException.class, () -> sinistre.indemniser(new BigDecimal("100")),
                    "statut " + statut);
            assertEquals(statut, sinistre.getStatut());
            assertNull(sinistre.getMontantIndemnisation());
        }
    }

    @Test
    void indemniserUnSinistreAccepteDonneIndemniseEtLeMontant() {
        Sinistre sinistre = sinistreAccepte();
        sinistre.indemniser(new BigDecimal("1500.00"));
        assertEquals(INDEMNISE, sinistre.getStatut());
        assertEquals(new BigDecimal("1500.00"), sinistre.getMontantIndemnisation());
    }

    @Test
    void unSinistreDejaIndemniseNePeutPasEtreIndemniseDeNouveau() {
        Sinistre sinistre = sinistreAccepte();
        sinistre.indemniser(new BigDecimal("10"));
        assertThrows(IllegalStateException.class, () -> sinistre.indemniser(new BigDecimal("20")));
        assertEquals(new BigDecimal("10"), sinistre.getMontantIndemnisation());
    }

    @Test
    void chaqueStatutAUnLibelleFrancais() {
        assertEquals("Déclaré", DECLARE.getLibelle());
        assertEquals("En analyse", EN_ANALYSE.getLibelle());
        assertEquals("Accepté", ACCEPTE.getLibelle());
        assertEquals("Refusé", REFUSE.getLibelle());
        assertEquals("Indemnisé", INDEMNISE.getLibelle());
    }

    @Test
    void chaqueTypeProposeAUnLibelleFrancais() {
        for (String code : TYPES_PROPOSES) {
            String libelle = Sinistre.libelleType(code);
            assertNotNull(libelle, code);
            assertNotEquals(code, libelle, "code brut affiché pour " + code);
        }
        assertEquals("Dégâts des eaux", Sinistre.libelleType("DEGATS_DES_EAUX"));
        assertEquals("Bris de glace", Sinistre.libelleType("BRIS_DE_GLACE"));
    }

    @Test
    void unTypeInconnuGardeSonCodeEtNullResteNull() {
        assertEquals("GRELE", Sinistre.libelleType("GRELE"));
        assertNull(Sinistre.libelleType(null));
    }
}
