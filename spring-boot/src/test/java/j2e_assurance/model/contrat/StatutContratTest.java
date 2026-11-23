package j2e_assurance.model.contrat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests des transitions de {@link StatutContrat}. */
class StatutContratTest {

    private static Set<StatutContrat> autorisees(StatutContrat origine) {
        Set<StatutContrat> resultat = EnumSet.noneOf(StatutContrat.class);
        for (StatutContrat destination : StatutContrat.values()) {
            if (origine.peutPasserA(destination)) {
                resultat.add(destination);
            }
        }
        return resultat;
    }

    @Test
    void enAttenteVaSeulementVersActifOuResilie() {
        assertEquals(EnumSet.of(StatutContrat.ACTIF, StatutContrat.RESILIE), autorisees(StatutContrat.EN_ATTENTE));
    }

    @Test
    void actifVaVersSuspenduResilieOuExpire() {
        assertEquals(EnumSet.of(StatutContrat.SUSPENDU, StatutContrat.RESILIE, StatutContrat.EXPIRE),
                autorisees(StatutContrat.ACTIF));
    }

    @Test
    void suspenduVaVersActifOuResilie() {
        assertEquals(EnumSet.of(StatutContrat.ACTIF, StatutContrat.RESILIE), autorisees(StatutContrat.SUSPENDU));
    }

    @Test
    void resilieEtExpireSontTerminaux() {
        assertTrue(StatutContrat.RESILIE.estTerminal());
        assertTrue(StatutContrat.EXPIRE.estTerminal());
        assertTrue(autorisees(StatutContrat.RESILIE).isEmpty());
        assertTrue(autorisees(StatutContrat.EXPIRE).isEmpty());
    }

    @Test
    void lesAutresEtatsNeSontPasTerminaux() {
        assertFalse(StatutContrat.EN_ATTENTE.estTerminal());
        assertFalse(StatutContrat.ACTIF.estTerminal());
        assertFalse(StatutContrat.SUSPENDU.estTerminal());
    }

    @Test
    void enAttenteNePeutPasSauterVersLesAutresEtats() {
        assertFalse(StatutContrat.EN_ATTENTE.peutPasserA(StatutContrat.SUSPENDU));
        assertFalse(StatutContrat.EN_ATTENTE.peutPasserA(StatutContrat.EXPIRE));
    }

    @Test
    void enAttentePeutEtreResilie() {
        assertTrue(StatutContrat.EN_ATTENTE.peutPasserA(StatutContrat.RESILIE));
    }

    @Test
    void suspenduNePeutPasExpirerNiRevenirEnAttente() {
        assertFalse(StatutContrat.SUSPENDU.peutPasserA(StatutContrat.EXPIRE));
        assertFalse(StatutContrat.SUSPENDU.peutPasserA(StatutContrat.EN_ATTENTE));
    }

    @Test
    void aucunRetourVersEnAttente() {
        for (StatutContrat origine : StatutContrat.values()) {
            assertFalse(origine.peutPasserA(StatutContrat.EN_ATTENTE), origine + " vers EN_ATTENTE");
        }
    }

    @ParameterizedTest
    @EnumSource(StatutContrat.class)
    void memeEtatRefuse(StatutContrat statut) {
        assertFalse(statut.peutPasserA(statut));
    }

    @ParameterizedTest
    @EnumSource(StatutContrat.class)
    void destinationNulleRefusee(StatutContrat statut) {
        assertFalse(statut.peutPasserA(null));
    }

    @Test
    void libellesAffiches() {
        assertEquals("En attente", StatutContrat.EN_ATTENTE.getLibelle());
        assertEquals("Actif", StatutContrat.ACTIF.getLibelle());
        assertEquals("Suspendu", StatutContrat.SUSPENDU.getLibelle());
        assertEquals("Expiré", StatutContrat.EXPIRE.getLibelle());
        assertEquals("Résilié", StatutContrat.RESILIE.getLibelle());
    }
}
