package j2e_assurance.service.assistant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class QuestionAssistantTest {

    @Test
    void refuseUneQuestionNulle() {
        assertNotNull(QuestionAssistant.erreur(QuestionAssistant.nettoyer(null)));
        assertNotNull(QuestionAssistant.erreur(null));
    }

    @Test
    void refuseUneQuestionVide() {
        assertNotNull(QuestionAssistant.erreur(""));
    }

    @Test
    void refuseUneQuestionFaiteSeulementDEspaces() {
        assertNotNull(QuestionAssistant.erreur(QuestionAssistant.nettoyer("     ")));
    }

    @Test
    void accepteUneQuestionDe500Caracteres() {
        assertNull(QuestionAssistant.erreur("a".repeat(QuestionAssistant.LONGUEUR_MAX)));
        assertEquals(500, QuestionAssistant.LONGUEUR_MAX);
    }

    @Test
    void refuseUneQuestionDe501Caracteres() {
        assertNotNull(QuestionAssistant.erreur("a".repeat(QuestionAssistant.LONGUEUR_MAX + 1)));
    }

    @Test
    void accepteUneQuestionOrdinaire() {
        assertNull(QuestionAssistant.erreur("Quels sont mes contrats actifs ?"));
    }

    @Test
    void nettoyerRetireLesEspacesDeDebutEtDeFin() {
        assertEquals("Bonjour", QuestionAssistant.nettoyer("  Bonjour \t"));
        assertEquals("", QuestionAssistant.nettoyer(null));
    }

    @Test
    void lesEspacesDeBordNeComptentPasDansLaLongueur() {
        String saisie = "  " + "a".repeat(QuestionAssistant.LONGUEUR_MAX) + "  ";

        assertNull(QuestionAssistant.erreur(QuestionAssistant.nettoyer(saisie)));
    }
}
