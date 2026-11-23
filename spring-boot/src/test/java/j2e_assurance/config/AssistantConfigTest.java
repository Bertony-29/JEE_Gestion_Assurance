package j2e_assurance.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.service.assistant.AssistantServiceFactory;
import j2e_assurance.service.assistant.AssistantServiceGroq;
import j2e_assurance.service.assistant.AssistantServiceSimule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Choix de l'assistant au démarrage, lu dans les propriétés {@code assurance.groq.*} (sans base ni serveur) :
 * assistant simulé sans clé, assistant distant avec clé, et la clé n'apparaît jamais dans le journal.
 */
@ExtendWith(OutputCaptureExtension.class)
class AssistantConfigTest {

    private static final String CLE = "cle-secrete-de-test-0123456789";

    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withUserConfiguration(Proprietes.class, AssistantConfig.class)
            .withPropertyValues("assurance.pieces.dossier=pieces-de-test", "assurance.retards.actif=false");

    @EnableConfigurationProperties(ProprietesAssurance.class)
    static class Proprietes {
    }

    @Test
    void sansCleLAssistantEstSimule(CapturedOutput sortie) {
        contexte.withPropertyValues("assurance.groq.cle=", "assurance.groq.modele=openai/gpt-oss-20b")
                .run(application -> {
                    AssistantServiceFactory.Selection selection = application.getBean(AssistantServiceFactory.Selection.class);
                    assertInstanceOf(AssistantServiceSimule.class, selection.service());
                    assertFalse(selection.iaActive());
                    assertNull(selection.modele());
                });
        assertTrue(sortie.getOut().contains("Assistant assurance initialisé en mode simulé."));
    }

    @Test
    void avecUneCleLAssistantEstDistantEtLaCleNEstJamaisJournalisee(CapturedOutput sortie) {
        contexte.withPropertyValues("assurance.groq.cle=" + CLE, "assurance.groq.modele=modele-de-test")
                .run(application -> {
                    AssistantServiceFactory.Selection selection = application.getBean(AssistantServiceFactory.Selection.class);
                    assertInstanceOf(AssistantServiceGroq.class, selection.service());
                    assertTrue(selection.iaActive());
                    assertEquals("modele-de-test", selection.modele());
                    ((AssistantServiceGroq) selection.service()).close();
                });
        assertTrue(sortie.getAll().contains("Assistant assurance initialisé en mode API (modele-de-test)."));
        assertFalse(sortie.getAll().contains(CLE), "la clé ne doit apparaître dans aucune ligne du journal");
    }

    /** {@code GROQ_MODEL} posée mais vide : démarrage normal sur le modèle par défaut, comme la version J2EE. */
    @Test
    void unModeleVideRetombeSurLeModeleParDefaut() {
        contexte.withPropertyValues("assurance.groq.cle=" + CLE, "assurance.groq.modele=")
                .run(application -> {
                    assertNull(application.getStartupFailure());
                    AssistantServiceFactory.Selection selection = application.getBean(AssistantServiceFactory.Selection.class);
                    assertTrue(selection.iaActive());
                    assertEquals("openai/gpt-oss-20b", selection.modele());
                    ((AssistantServiceGroq) selection.service()).close();
                });
    }
}
