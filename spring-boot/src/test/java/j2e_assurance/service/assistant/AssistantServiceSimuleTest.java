package j2e_assurance.service.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceSimuleTest {

    private final AssistantService service = new AssistantServiceSimule();
    private final ContexteClient complet = ContexteExemple.complet();

    @Test
    void contratsActifsListeLesNumerosActifsEtPasLExpire() {
        String reponse = service.repondre("Quels sont mes contrats actifs ?", complet);

        assertTrue(reponse.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(reponse.contains(ContexteExemple.CONTRAT_HABITATION));
        assertFalse(reponse.contains(ContexteExemple.CONTRAT_EXPIRE));
        assertTrue(reponse.contains("2 contrat(s) actif(s)"));
    }

    @Test
    void garantiesAutomobileDonneLeContratAutoEtSesDeuxGarantiesSeulement() {
        String reponse = service.repondre("Quelles garanties possède mon assurance automobile ?", complet);

        assertTrue(reponse.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(reponse.contains("Responsabilité civile"));
        assertTrue(reponse.contains("Dommages causés aux tiers"));
        assertTrue(reponse.contains("Bris de glace"));
        assertTrue(reponse.contains("Remplacement du pare-brise"));
        assertFalse(reponse.contains(ContexteExemple.CONTRAT_HABITATION));
        assertFalse(reponse.contains("Incendie"));
    }

    @Test
    void garantiesSansPrecisionReprennentLesContratsActifs() {
        String reponse = service.repondre("Quelles sont mes garanties ?", complet);

        assertTrue(reponse.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(reponse.contains(ContexteExemple.CONTRAT_HABITATION));
        assertTrue(reponse.contains("Incendie"));
        assertFalse(reponse.contains(ContexteExemple.CONTRAT_EXPIRE));
    }

    @Test
    void declarerUnSinistreIndiqueLaRubriqueEtLesContratsActifs() {
        String reponse = service.repondre("Comment déclarer un sinistre ?", complet);

        assertTrue(reponse.contains("Mes sinistres"));
        assertTrue(reponse.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(reponse.contains(ContexteExemple.CONTRAT_HABITATION));
        assertFalse(reponse.contains(ContexteExemple.CONTRAT_EXPIRE));
    }

    @Test
    void documentsIndiqueLesFormatsLesLimitesEtLeDernierSinistre() {
        String reponse = service.repondre("Quels documents dois-je fournir pour mon sinistre ?", complet);

        assertTrue(reponse.contains("PDF"));
        assertTrue(reponse.contains("JPEG"));
        assertTrue(reponse.contains("PNG"));
        assertTrue(reponse.contains("5 pièces"));
        assertTrue(reponse.contains("5 Mo"));
        assertTrue(reponse.contains(ContexteExemple.SINISTRE_RECENT));
        assertFalse(reponse.contains(ContexteExemple.SINISTRE_ANCIEN));
    }

    @Test
    void differenceEntreDeuxGarantiesNommeesDonneLesDeuxDescriptions() {
        String reponse = service.repondre(
                "Quelle est la différence entre la garantie Incendie et la garantie Bris de glace ?", complet);

        assertTrue(reponse.contains("Dégâts causés par le feu"));
        assertTrue(reponse.contains("Remplacement du pare-brise"));
        assertFalse(reponse.contains("Dommages causés aux tiers"));
    }

    @Test
    void differenceEntreDeuxGarantiesSansNomCompareDeuxGaranties() {
        String reponse = service.repondre("Quelle est la différence entre deux garanties ?", complet);

        assertTrue(reponse.contains("Différence entre"));
        assertTrue(reponse.contains("Bris de glace"));
        assertTrue(reponse.contains("Responsabilité civile"));
        assertTrue(reponse.contains("Remplacement du pare-brise"));
        assertTrue(reponse.contains("Dommages causés aux tiers"));
    }

    @Test
    void dernierSinistreDonneLeNumeroEtLeLibelleDuStatutDuPlusRecent() {
        String reponse = service.repondre("Où en est mon dernier sinistre ?", complet);

        assertTrue(reponse.contains(ContexteExemple.SINISTRE_RECENT));
        assertTrue(reponse.contains("En analyse"));
        assertTrue(reponse.contains("Collision"));
        assertFalse(reponse.contains(ContexteExemple.SINISTRE_ANCIEN));
    }

    @Test
    void echeancesDonneLaProchaineEtSignaleLesRetards() {
        String reponse = service.repondre("Quelle est ma prochaine échéance ?", complet);

        assertTrue(reponse.contains("15/01/2027"));
        assertTrue(reponse.contains("40,00"));
        assertTrue(reponse.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(reponse.contains("1 paiement(s) en retard"));
        assertTrue(reponse.contains("19,17"));
    }

    @Test
    void laQuestionSansAccentsOuEnMajusculesEstReconnue() {
        String sansAccent = service.repondre("Ou en est mon dernier sinistre ?", complet);
        String majuscules = service.repondre("QUELS SONT MES CONTRATS ACTIFS ?", complet);
        String echeance = service.repondre("QUELLE EST MA PROCHAINE ÉCHÉANCE ?", complet);

        assertTrue(sansAccent.contains(ContexteExemple.SINISTRE_RECENT));
        assertTrue(majuscules.contains(ContexteExemple.CONTRAT_AUTO));
        assertTrue(echeance.contains("15/01/2027"));
    }

    @Test
    void uneQuestionInconnueOuAbsenteDonneLaReponseGenerique() {
        assertTrue(service.repondre("Bonjour", complet).contains("contrats"));
        assertTrue(assertDoesNotThrow(() -> service.repondre(null, complet)).contains("contrats"));
    }

    @Test
    void unClientSansContratNiSinistreRecoitDesReponsesSansException() {
        ContexteClient vide = ContexteExemple.vide();

        for (String question : List.of("Quels sont mes contrats actifs ?", "Quelles sont mes garanties ?",
                "Comment déclarer un sinistre ?", "Où en est mon dernier sinistre ?",
                "Quelle est ma prochaine échéance ?")) {
            String reponse = assertDoesNotThrow(() -> service.repondre(question, vide), question);
            assertTrue(reponse.toLowerCase(Locale.FRENCH).contains("aucun"), question + " : " + reponse);
        }
    }

    @Test
    void unClientSansContratAutoEtUneQuestionAutomobileEstInformeDeLAbsence() {
        String reponse = service.repondre("Quelles garanties possède mon assurance automobile ?",
                ContexteExemple.vide());

        assertTrue(reponse.contains("pas de contrat d'assurance automobile"));
    }

    @Test
    void unClientSansSinistreRecoitLesDocumentsSansNumeroDeSinistre() {
        String reponse = assertDoesNotThrow(() -> service.repondre(
                "Quels documents dois-je fournir pour mon sinistre ?", ContexteExemple.vide()));

        assertTrue(reponse.contains("PDF"));
        assertFalse(reponse.contains("SIN-"));
    }

    @Test
    void unCatalogueVideNeLevePasException() {
        String reponse = assertDoesNotThrow(() -> service.repondre(
                "Quelle est la différence entre deux garanties ?", ContexteExemple.vide()));

        assertTrue(reponse.contains("Citez deux garanties"));
    }
}
