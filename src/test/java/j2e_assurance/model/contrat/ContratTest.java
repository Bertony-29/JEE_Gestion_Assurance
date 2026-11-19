package j2e_assurance.model.contrat;

import j2e_assurance.model.utilisateur.Utilisateur;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ContratTest {
    @Test
    void creeUnContratEnAttenteAvecDesDonneesNormalisees() {
        Contrat contrat = nouveauContrat("  auto-2026-001  ");
        assertEquals("AUTO-2026-001", contrat.getNumero());
        assertEquals(StatutContrat.EN_ATTENTE, contrat.getStatut());
    }

    @Test
    void refuseUnePeriodeOuUnePrimeInvalide() {
        LocalDate debut = LocalDate.of(2026, 12, 1);
        assertThrows(IllegalArgumentException.class, () -> new Contrat(
                "AUTO-1", debut, debut, new BigDecimal("100"), new Utilisateur(), 1L));
        assertThrows(IllegalArgumentException.class, () -> new Contrat(
                "AUTO-1", debut, debut.plusYears(1), BigDecimal.ZERO,
                new Utilisateur(), 1L));
    }

    @Test
    void refuseUnTypeAssuranceInvalide() {
        assertThrows(IllegalArgumentException.class, () -> new Contrat(
                "AUTO-1", LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1),
                new BigDecimal("100"), new Utilisateur(), 0L));
    }

    @Test
    void appliqueLeCycleActivationSuspensionReactivationResiliation() {
        Contrat contrat = nouveauContrat("AUTO-2026-002");
        contrat.activer();
        contrat.suspendre();
        contrat.activer();
        contrat.resilier();
        assertEquals(StatutContrat.RESILIE, contrat.getStatut());
        assertThrows(IllegalStateException.class, contrat::activer);
    }

    @Test
    void empecheDeModifierLesConditionsApresActivation() {
        Contrat contrat = nouveauContrat("AUTO-2026-003");
        contrat.activer();
        assertThrows(IllegalStateException.class,
                () -> contrat.modifierPrime(new BigDecimal("900")));
    }

    @Test
    void renouvelleSansEcraserLeContratPrecedent() {
        Contrat ancien = nouveauContrat("AUTO-2026-004");
        ancien.activer();
        Contrat nouveau = ancien.renouveler("AUTO-2027-004",
                LocalDate.of(2027, 12, 2), LocalDate.of(2028, 12, 1),
                new BigDecimal("750.00"));
        assertEquals(StatutContrat.EN_ATTENTE, nouveau.getStatut());
        assertSame(ancien, nouveau.getContratPrecedent());
        assertSame(ancien.getClient(), nouveau.getClient());
        assertEquals(ancien.getTypeAssuranceId(), nouveau.getTypeAssuranceId());
        assertEquals(StatutContrat.ACTIF, ancien.getStatut());
    }

    @Test
    void refuseUnRenouvellementQuiChevaucheLeContratPrecedent() {
        Contrat ancien = nouveauContrat("AUTO-2026-005");
        ancien.activer();
        assertThrows(IllegalArgumentException.class, () -> ancien.renouveler(
                "AUTO-2027-005", ancien.getDateFin(),
                ancien.getDateFin().plusYears(1), ancien.getPrime()));
    }

    private Contrat nouveauContrat(String numero) {
        return new Contrat(numero, LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 12, 1), new BigDecimal("700.00"),
                new Utilisateur(), 1L);
    }
}
