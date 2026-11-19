package j2e_assurance.service.assistant;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceFactoryTest {

    @Test
    void utiliseLeModeSimuleQuandLaCleEstAbsente() {
        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner(
                Map.of(),
                (cle, modele) -> (question, contexte) -> "reponse"
        );

        assertInstanceOf(AssistantServiceSimule.class, selection.service());
        assertFalse(selection.iaActive());
        assertNull(selection.modele());
    }

    @Test
    void utiliseLeModeleParDefautQuandSeuleLaCleEstPresente() {
        AtomicReference<String> cleRecue = new AtomicReference<>();
        AtomicReference<String> modeleRecu = new AtomicReference<>();

        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner(
                Map.of("GROQ_API_KEY", "  cle-test  "),
                (cle, modele) -> {
                    cleRecue.set(cle);
                    modeleRecu.set(modele);
                    return (question, contexte) -> "reponse";
                }
        );

        assertTrue(selection.iaActive());
        assertEquals("cle-test", cleRecue.get());
        assertEquals(AssistantServiceFactory.MODELE_PAR_DEFAUT, modeleRecu.get());
    }

    @Test
    void respecteLeModeleConfigure() {
        Map<String, String> environnement = new HashMap<>();
        environnement.put("GROQ_API_KEY", "cle-test");
        environnement.put("GROQ_MODEL", "  modele-personnalise  ");

        AssistantServiceFactory.Selection selection = AssistantServiceFactory.selectionner(
                environnement,
                (cle, modele) -> (question, contexte) -> modele
        );

        assertTrue(selection.iaActive());
        assertEquals("modele-personnalise", selection.modele());
        assertEquals("modele-personnalise", selection.service().repondre("test", null));
    }
}
