package j2e_assurance.model.contrat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StatutContratTest {
    @Test
    void autoriseLesTransitionsDuCycleDeVie() {
        assertTrue(StatutContrat.EN_ATTENTE.peutPasserA(StatutContrat.ACTIF));
        assertTrue(StatutContrat.ACTIF.peutPasserA(StatutContrat.SUSPENDU));
        assertTrue(StatutContrat.SUSPENDU.peutPasserA(StatutContrat.ACTIF));
        assertTrue(StatutContrat.ACTIF.peutPasserA(StatutContrat.EXPIRE));
    }

    @Test
    void interditLesTransitionsDepuisUnEtatTerminal() {
        assertFalse(StatutContrat.EXPIRE.peutPasserA(StatutContrat.ACTIF));
        assertFalse(StatutContrat.RESILIE.peutPasserA(StatutContrat.ACTIF));
    }

    @Test
    void interditUneTransitionVersLeMemeEtatOuNull() {
        assertFalse(StatutContrat.ACTIF.peutPasserA(StatutContrat.ACTIF));
        assertFalse(StatutContrat.ACTIF.peutPasserA(null));
    }
}
