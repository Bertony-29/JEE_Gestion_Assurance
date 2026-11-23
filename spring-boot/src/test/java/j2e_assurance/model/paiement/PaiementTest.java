package j2e_assurance.model.paiement;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de la machine à états de {@link Paiement} et {@link StatutPaiement}, sans base.
 */
class PaiementTest {

    private static final LocalDate ECHEANCE = LocalDate.of(2026, 3, 10);

    private Paiement nouveau() {
        return new Paiement(new BigDecimal("45.08"), ECHEANCE, null);
    }

    private Paiement enRetard() {
        Paiement p = nouveau();
        p.marquerEnRetardSi(ECHEANCE.plusDays(1));
        return p;
    }

    @Test
    void transitionsAutorisees() {
        assertTrue(StatutPaiement.EN_ATTENTE.peutPasserA(StatutPaiement.PAYE));
        assertTrue(StatutPaiement.EN_ATTENTE.peutPasserA(StatutPaiement.EN_RETARD));
        assertTrue(StatutPaiement.EN_ATTENTE.peutPasserA(StatutPaiement.ANNULE));
        assertTrue(StatutPaiement.EN_RETARD.peutPasserA(StatutPaiement.PAYE));
        assertTrue(StatutPaiement.EN_RETARD.peutPasserA(StatutPaiement.ANNULE));
    }

    @Test
    void transitionsInterdites() {
        assertFalse(StatutPaiement.EN_ATTENTE.peutPasserA(StatutPaiement.EN_ATTENTE));
        assertFalse(StatutPaiement.EN_RETARD.peutPasserA(StatutPaiement.EN_ATTENTE));
        assertFalse(StatutPaiement.EN_RETARD.peutPasserA(StatutPaiement.EN_RETARD));
        for (StatutPaiement cible : StatutPaiement.values()) {
            assertFalse(StatutPaiement.PAYE.peutPasserA(cible), "PAYE est terminal");
            assertFalse(StatutPaiement.ANNULE.peutPasserA(cible), "ANNULE est terminal");
        }
    }

    @Test
    void nouveauPaiementEstEnAttente() {
        Paiement p = nouveau();
        assertEquals(StatutPaiement.EN_ATTENTE, p.getStatut());
        assertNull(p.getMode());
        assertNull(p.getDatePaiement());
        assertTrue(p.getStatut().estDu());
    }

    @Test
    void payerEnregistreModeEtDate() {
        Paiement p = nouveau();
        LocalDate le = ECHEANCE.plusDays(2);
        p.payer(ModePaiement.CB, le);
        assertEquals(StatutPaiement.PAYE, p.getStatut());
        assertEquals(ModePaiement.CB, p.getMode());
        assertEquals(le, p.getDatePaiement());
        assertFalse(p.getStatut().estDu());
    }

    @Test
    void payerUnPaiementEnRetard() {
        Paiement p = enRetard();
        p.payer(ModePaiement.VIREMENT, ECHEANCE.plusDays(20));
        assertEquals(StatutPaiement.PAYE, p.getStatut());
    }

    @Test
    void payerExigeModeEtDate() {
        Paiement p = nouveau();
        assertThrows(IllegalArgumentException.class, () -> p.payer(null, ECHEANCE));
        assertThrows(IllegalArgumentException.class, () -> p.payer(ModePaiement.CB, null));
        assertEquals(StatutPaiement.EN_ATTENTE, p.getStatut(), "un refus ne change pas le statut");
    }

    @Test
    void payerDeuxFoisEstRefuse() {
        Paiement p = nouveau();
        p.payer(ModePaiement.CB, ECHEANCE);
        assertThrows(IllegalStateException.class, () -> p.payer(ModePaiement.CHEQUE, ECHEANCE));
        assertEquals(ModePaiement.CB, p.getMode());
    }

    @Test
    void annulerPuisPayerEstRefuse() {
        Paiement p = nouveau();
        p.annuler();
        assertEquals(StatutPaiement.ANNULE, p.getStatut());
        assertThrows(IllegalStateException.class, () -> p.payer(ModePaiement.CB, ECHEANCE));
        assertThrows(IllegalStateException.class, p::annuler);
    }

    @Test
    void annulerUnPaiementEnRetard() {
        Paiement p = enRetard();
        p.annuler();
        assertEquals(StatutPaiement.ANNULE, p.getStatut());
    }

    @Test
    void annulerUnPaiementPayeEstRefuse() {
        Paiement p = nouveau();
        p.payer(ModePaiement.CB, ECHEANCE);
        assertThrows(IllegalStateException.class, p::annuler);
        assertEquals(StatutPaiement.PAYE, p.getStatut());
    }

    @Test
    void marquerEnRetardSiEcheanceDepassee() {
        Paiement p = nouveau();
        assertTrue(p.marquerEnRetardSi(ECHEANCE.plusDays(1)));
        assertEquals(StatutPaiement.EN_RETARD, p.getStatut());
        assertFalse(p.marquerEnRetardSi(ECHEANCE.plusDays(2)), "déjà en retard : rien ne change");
    }

    @Test
    void pasDeRetardLeJourMemeNiAvant() {
        Paiement p = nouveau();
        assertFalse(p.marquerEnRetardSi(ECHEANCE));
        assertFalse(p.marquerEnRetardSi(ECHEANCE.minusDays(5)));
        assertEquals(StatutPaiement.EN_ATTENTE, p.getStatut());
    }

    @Test
    void pasDeRetardPourUnPaiementPayeOuAnnule() {
        Paiement paye = nouveau();
        paye.payer(ModePaiement.CB, ECHEANCE);
        assertFalse(paye.marquerEnRetardSi(ECHEANCE.plusDays(30)));
        assertEquals(StatutPaiement.PAYE, paye.getStatut());

        Paiement annule = nouveau();
        annule.annuler();
        assertFalse(annule.marquerEnRetardSi(ECHEANCE.plusDays(30)));
        assertEquals(StatutPaiement.ANNULE, annule.getStatut());
    }
}
