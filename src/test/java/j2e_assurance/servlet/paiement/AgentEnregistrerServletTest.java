package j2e_assurance.servlet.paiement;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Règle de la date de paiement saisie par l'agent (sans base).
 */
class AgentEnregistrerServletTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);

    @Test
    void uneDateFutureEstRefusee() {
        assertTrue(AgentEnregistrerServlet.erreurDatePaiement(AUJOURDHUI.plusDays(1), DEBUT, AUJOURDHUI)
                .contains("futur"));
        assertTrue(AgentEnregistrerServlet.erreurDatePaiement(LocalDate.parse("+10000000-01-01"), DEBUT, AUJOURDHUI)
                .contains("futur"));
    }

    @Test
    void uneDateAvantLeDebutDuContratEstRefusee() {
        assertTrue(AgentEnregistrerServlet.erreurDatePaiement(DEBUT.minusDays(1), DEBUT, AUJOURDHUI)
                .contains("début du contrat (01/01/2026)"));
        assertTrue(AgentEnregistrerServlet.erreurDatePaiement(LocalDate.parse("-10000-01-01"), DEBUT, AUJOURDHUI)
                .contains("début du contrat"));
    }

    @Test
    void uneDateEntreLeDebutEtAujourdhuiEstAcceptee() {
        assertNull(AgentEnregistrerServlet.erreurDatePaiement(DEBUT, DEBUT, AUJOURDHUI));
        assertNull(AgentEnregistrerServlet.erreurDatePaiement(AUJOURDHUI, DEBUT, AUJOURDHUI));
    }
}
