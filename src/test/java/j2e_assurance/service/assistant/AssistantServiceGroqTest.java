package j2e_assurance.service.assistant;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceGroqTest {

    @Test
    void transmetUneQuestionNettoyeeEtRetourneLaReponse() {
        AtomicReference<String> questionRecue = new AtomicReference<>();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", question -> {
            questionRecue.set(question);
            return "  Une réponse utile.  ";
        });

        String reponse = service.repondre("  Que couvre mon contrat ?  ");

        assertEquals("Que couvre mon contrat ?", questionRecue.get());
        assertEquals("Une réponse utile.", reponse);
        assertEquals("modele-test", service.getModele());
    }

    @Test
    void refuseUneQuestionVideSansAppelerLeClient() {
        AssistantServiceGroq service = new AssistantServiceGroq(
                "modele-test",
                question -> "ne doit pas être appelée"
        );

        assertThrows(IllegalArgumentException.class, () -> service.repondre("  "));
    }

    @Test
    void transformeUneReponseVideEnErreurDeService() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", question -> {
            nombreAppels.incrementAndGet();
            return "  ";
        });

        IllegalStateException erreur = assertThrows(
                IllegalStateException.class,
                () -> service.repondre("Bonjour")
        );

        assertTrue(erreur.getMessage().contains("Impossible"));
        assertEquals(2, nombreAppels.get());
    }

    @Test
    void retenteUneFoisQuandLaPremiereReponseEstVide() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", question ->
                nombreAppels.incrementAndGet() == 1 ? "  " : "Réponse disponible."
        );

        String reponse = service.repondre("Bonjour");

        assertEquals("Réponse disponible.", reponse);
        assertEquals(2, nombreAppels.get());
    }

    @Test
    void nettoieLesMarqueursMarkdownResiduel() {
        String reponse = AssistantServiceGroq.nettoyerReponse(
                "### Franchise\nUne **franchise** reste à votre charge."
        );

        assertEquals("Franchise\nUne franchise reste à votre charge.", reponse);
    }
}
