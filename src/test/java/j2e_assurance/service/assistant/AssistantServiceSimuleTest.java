package j2e_assurance.service.assistant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceSimuleTest {
    private final AssistantService service = new AssistantServiceSimule();

    @Test
    void repondAuxQuestionsSurLesGarantiesSansTenirCompteDesAccents() {
        String reponse = service.repondre("Quelles sont les garanties couvertes ?");

        assertTrue(reponse.toLowerCase().contains("garanties"));
    }

    @Test
    void repondAuxQuestionsSurLesEcheances() {
        String reponse = service.repondre("Quelle est ma prochaine échéance ?");

        assertTrue(reponse.toLowerCase().contains("paiement"));
    }

    @Test
    void fournitUneReponseGeneriquePourUneQuestionInconnue() {
        String reponse = service.repondre("Bonjour");

        assertTrue(reponse.contains("contrats"));
    }
}
