package j2e_assurance.service.assistant;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceGroqTest {

    @Test
    void transmetLaQuestionNettoyeeEtLesDonneesDuClientPuisRetourneLaReponse() {
        AtomicReference<String> texteRecu = new AtomicReference<>();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            texteRecu.set(entree);
            return "  Une réponse utile.  ";
        });

        String reponse = service.repondre("  Que couvre mon contrat ?  ", ContexteExemple.complet());

        assertTrue(texteRecu.get().contains("Que couvre mon contrat ?"));
        assertFalse(texteRecu.get().contains("  Que couvre"));
        assertTrue(texteRecu.get().contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(texteRecu.get().contains(ContexteExemple.SINISTRE_RECENT));
        assertTrue(texteRecu.get().contains("En analyse"));
        assertEquals("Une réponse utile.", reponse);
        assertEquals("modele-test", service.getModele());
    }

    @Test
    void placeLesDonneesDuClientAvantLaQuestion() {
        AtomicReference<String> texteRecu = new AtomicReference<>();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            texteRecu.set(entree);
            return "Réponse.";
        });

        service.repondre("Où en est mon dernier sinistre ?", ContexteExemple.complet());

        String texte = texteRecu.get();
        assertTrue(texte.indexOf(ContexteExemple.CONTRAT_AUTO) < texte.indexOf("Où en est mon dernier sinistre ?"));
    }

    @Test
    void accepteUnContexteAbsent() {
        AtomicReference<String> texteRecu = new AtomicReference<>();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            texteRecu.set(entree);
            return "Réponse.";
        });

        assertEquals("Réponse.", service.repondre("Bonjour", null));
        assertTrue(texteRecu.get().contains("Aucune donnée disponible."));
        assertTrue(texteRecu.get().contains("Bonjour"));
    }

    @Test
    void refuseUneQuestionVideSansAppelerLeClient() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            nombreAppels.incrementAndGet();
            return "ne doit pas être appelée";
        });

        assertThrows(IllegalArgumentException.class, () -> service.repondre("  ", ContexteExemple.complet()));
        assertThrows(IllegalArgumentException.class, () -> service.repondre(null, ContexteExemple.complet()));
        assertEquals(0, nombreAppels.get());
    }

    @Test
    void transformeUneReponseVideEnErreurDeService() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            nombreAppels.incrementAndGet();
            return "  ";
        });

        IllegalStateException erreur = assertThrows(
                IllegalStateException.class,
                () -> service.repondre("Bonjour", ContexteExemple.complet())
        );

        assertTrue(erreur.getMessage().contains("Impossible"));
        assertEquals(2, nombreAppels.get());
    }

    @Test
    void retenteUneFoisQuandLaPremiereReponseEstVide() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree ->
                nombreAppels.incrementAndGet() == 1 ? "  " : "Réponse disponible."
        );

        String reponse = service.repondre("Bonjour", ContexteExemple.complet());

        assertEquals("Réponse disponible.", reponse);
        assertEquals(2, nombreAppels.get());
    }

    @Test
    void transformeUneErreurDeLaPasserelleEnErreurDeService() {
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            throw new IllegalArgumentException("panne simulée");
        });

        assertThrows(IllegalStateException.class, () -> service.repondre("Bonjour", ContexteExemple.complet()));
    }

    @Test
    void nettoieLesMarqueursMarkdownResiduel() {
        String reponse = AssistantServiceGroq.nettoyerReponse(
                "### Franchise\nUne **franchise** reste à votre charge."
        );

        assertEquals("Franchise\nUne franchise reste à votre charge.", reponse);
    }

    @Test
    void decrireUnContexteAbsentNeLevePasException() {
        String texte = assertDoesNotThrow(() -> ContexteTexte.decrire(null));

        assertTrue(texte.contains("Aucune donnée"));
    }

    @Test
    void decrireUnContexteVideNeLevePasException() {
        String texte = assertDoesNotThrow(() -> ContexteTexte.decrire(ContexteExemple.vide()));

        assertTrue(texte.contains("Contrats (0)"));
    }

    @Test
    void decrireLeContexteReprendLesDonneesDuClient() {
        String texte = ContexteTexte.decrire(ContexteExemple.complet());

        assertTrue(texte.contains("Sophie"));
        assertTrue(texte.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(texte.contains(ContexteExemple.CONTRAT_EXPIRE));
        assertTrue(texte.contains("Responsabilité civile (Dommages causés aux tiers)"));
        assertTrue(texte.contains(ContexteExemple.SINISTRE_RECENT));
        assertTrue(texte.contains("2027-01-15"));
        assertTrue(texte.contains("Catalogue des garanties"));
        assertTrue(texte.contains("PDF, JPEG ou PNG"));
    }
}
