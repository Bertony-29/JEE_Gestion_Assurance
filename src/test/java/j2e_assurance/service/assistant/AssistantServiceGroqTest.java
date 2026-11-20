package j2e_assurance.service.assistant;

import com.openai.core.http.Headers;
import com.openai.errors.InternalServerException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.PermissionDeniedException;
import com.openai.errors.RateLimitException;
import com.openai.errors.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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

        AssistantIndisponibleException erreur = assertThrows(
                AssistantIndisponibleException.class,
                () -> service.repondre("Bonjour", ContexteExemple.complet())
        );

        assertEquals(AssistantIndisponibleException.MESSAGE_REPONSE_VIDE, erreur.getMessage());
        assertEquals(2, nombreAppels.get());
    }

    @Test
    void uneCleRefuseeDonneLeMessageCleInvalide() {
        assertEquals(AssistantIndisponibleException.MESSAGE_CLE_INVALIDE, messageDePanne(
                UnauthorizedException.builder().headers(Headers.builder().build()).build()));
        assertEquals(AssistantIndisponibleException.MESSAGE_CLE_INVALIDE, messageDePanne(
                PermissionDeniedException.builder().headers(Headers.builder().build()).build()));
    }

    @Test
    void unDebitDepasseDonneLeMessageQuota() {
        assertEquals(AssistantIndisponibleException.MESSAGE_QUOTA_DEPASSE, messageDePanne(
                RateLimitException.builder().headers(Headers.builder().build()).build()));
    }

    @Test
    void unServiceMuetDonneLeMessageSansReponse() {
        assertEquals(AssistantIndisponibleException.MESSAGE_SANS_REPONSE, messageDePanne(
                new OpenAIIoException("Request failed", new SocketTimeoutException("timeout"))));
        assertEquals(AssistantIndisponibleException.MESSAGE_SANS_REPONSE, messageDePanne(
                InternalServerException.builder().statusCode(503).headers(Headers.builder().build()).build()));
    }

    @Test
    void uneAutrePanneDonneLeMessageGeneriqueEtGardeLaCause() {
        IllegalArgumentException panne = new IllegalArgumentException("panne simulée");
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            throw panne;
        });

        AssistantIndisponibleException erreur = assertThrows(
                AssistantIndisponibleException.class,
                () -> service.repondre("Bonjour", ContexteExemple.complet())
        );

        assertEquals(AssistantIndisponibleException.MESSAGE_ERREUR, erreur.getMessage());
        assertSame(panne, erreur.getCause());
    }

    @Test
    void uneCleRefuseeNeRelancePasUnSecondAppel() {
        AtomicInteger nombreAppels = new AtomicInteger();
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            nombreAppels.incrementAndGet();
            throw UnauthorizedException.builder().headers(Headers.builder().build()).build();
        });

        assertThrows(AssistantIndisponibleException.class,
                () -> service.repondre("Bonjour", ContexteExemple.complet()));
        assertEquals(1, nombreAppels.get());
    }

    @Test
    void aucunMessageNeContientLaCle() {
        String cle = "gsk_cle_secrete_de_test";
        RuntimeException[] pannes = {
                new OpenAIIoException("Échec avec la clé " + cle),
                new IllegalStateException("Authorization: Bearer " + cle),
                UnauthorizedException.builder().headers(Headers.builder().put("Authorization", cle).build()).build()
        };
        for (RuntimeException panne : pannes) {
            AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
                throw panne;
            });
            AssistantIndisponibleException erreur = assertThrows(AssistantIndisponibleException.class,
                    () -> service.repondre("Bonjour", ContexteExemple.complet()));
            assertFalse(erreur.getMessage().contains(cle));
            assertFalse(erreur.toString().contains(cle));
        }
    }

    @Test
    void lAttenteTotaleResteSousVingtSecondes() {
        long attenteMaximale = AssistantServiceGroq.DELAI_PAR_APPEL.toMillis()
                * AssistantServiceGroq.NOMBRE_MAX_TENTATIVES_REPONSE_VIDE;
        assertTrue(attenteMaximale <= 20_000L);
    }

    private static String messageDePanne(RuntimeException panne) {
        AssistantServiceGroq service = new AssistantServiceGroq("modele-test", entree -> {
            throw panne;
        });
        return assertThrows(AssistantIndisponibleException.class,
                () -> service.repondre("Bonjour", ContexteExemple.complet())).getMessage();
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
