package j2e_assurance.repository.sinistre;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.CommentaireSinistre;
import j2e_assurance.model.sinistre.PieceJustificative;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Requêtes des trois dépôts du module sinistres ({@link SinistreRepository}, {@link PieceJustificativeRepository},
 * {@link CommentaireSinistreRepository}) sur les sinistres de démonstration (SIN-DEMO-001 à 008). Lecture seule.
 * Ignoré sans base de test (voir {@link BaseLocale}).
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@BaseLocale
class SinistreRepositoryTest {

    @Autowired
    private SinistreRepository sinistres;

    @Autowired
    private PieceJustificativeRepository pieces;

    @Autowired
    private CommentaireSinistreRepository commentaires;

    @Autowired
    private EntityManager em;

    private Sinistre premierSinistreDemo() {
        return sinistres.trouverParNumero("SIN-DEMO-001");
    }

    @Test
    void trouverParNumeroEtDetail() {
        Sinistre demo = premierSinistreDemo();
        assertNotNull(demo);
        assertNull(sinistres.trouverParNumero("SIN-INCONNU"));
        em.clear();

        Sinistre detail = sinistres.trouverDetail(demo.getId());

        assertEquals("SIN-DEMO-001", detail.getNumero());
        assertTrue(em.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(detail, "contrat"));
        assertNotNull(detail.getContrat().getClient().getNom());
        assertNull(sinistres.trouverDetail(-1L));
    }

    @Test
    void lesListesSontTrieesDuPlusRecentAuPlusAncien() {
        Sinistre demo = premierSinistreDemo();
        Long clientId = demo.getContrat().getClient().getId();

        List<Sinistre> duClient = sinistres.trouverParClient(clientId);
        assertTrue(duClient.stream().anyMatch(s -> s.getId().equals(demo.getId())));
        assertTrue(duClient.stream().allMatch(s -> s.getContrat().getClient().getId().equals(clientId)));
        for (int i = 1; i < duClient.size(); i++) {
            assertFalse(duClient.get(i).getDateDeclaration().isAfter(duClient.get(i - 1).getDateDeclaration()));
        }
        assertTrue(sinistres.trouverParStatut(demo.getStatut()).stream()
                .allMatch(s -> s.getStatut() == demo.getStatut()));
        assertTrue(sinistres.trouverParContrat(demo.getContrat().getId()).stream()
                .anyMatch(s -> s.getId().equals(demo.getId())));
    }

    @Test
    void rechercherCombineLesCriteresFacultatifs() {
        Sinistre demo = premierSinistreDemo();
        Contrat contrat = demo.getContrat();

        assertTrue(sinistres.rechercher(null, null, null, null).size() >= 8);
        assertEquals(List.of(demo.getId()), sinistres.rechercher(null, null, null, "sin-demo-001").stream()
                .map(Sinistre::getId).toList());
        assertTrue(sinistres.rechercher(contrat.getClient().getId(), demo.getStatut(), contrat.getId(),
                contrat.getClient().getNom().toUpperCase()).stream().anyMatch(s -> s.getId().equals(demo.getId())));
        assertTrue(sinistres.rechercher(null, null, null,
                contrat.getClient().getPrenom() + " " + contrat.getClient().getNom()).stream()
                .anyMatch(s -> s.getId().equals(demo.getId())));
        assertTrue(sinistres.rechercher(null, null, null, "zzz%_").isEmpty(),
                "les jokers saisis sont neutralisés");
        assertTrue(sinistres.rechercher(null, StatutSinistre.DECLARE, null, null).stream()
                .allMatch(s -> s.getStatut() == StatutSinistre.DECLARE));
    }

    @Test
    void lesContratsDuClientEtLeContratAvecSonClient() {
        Contrat contrat = premierSinistreDemo().getContrat();
        Long clientId = contrat.getClient().getId();

        List<Contrat> actifs = sinistres.contratsActifsDuClient(clientId);
        assertTrue(actifs.stream().allMatch(c -> c.getStatut() == StatutContrat.ACTIF
                && c.getClient().getId().equals(clientId)));
        for (int i = 1; i < actifs.size(); i++) {
            assertTrue(actifs.get(i - 1).getNumero().compareTo(actifs.get(i).getNumero()) <= 0);
        }
        em.clear();
        Contrat charge = sinistres.trouverContrat(contrat.getId());
        assertEquals(contrat.getNumero(), charge.getNumero());
        assertTrue(em.getEntityManagerFactory().getPersistenceUnitUtil().isLoaded(charge, "client"));
        assertNull(sinistres.trouverContrat(-1L));
    }

    @Test
    void lesPiecesEtLesCommentairesSontRetrouvesParSinistre() {
        for (Sinistre sinistre : sinistres.findAll()) {
            Long id = sinistre.getId();
            Number enBase = (Number) em.createNativeQuery(
                            "SELECT COUNT(*) FROM pieces_justificatives WHERE sinistre_id = :id")
                    .setParameter("id", id).getSingleResult();
            List<PieceJustificative> lues = pieces.trouverParSinistre(id);
            assertEquals(enBase.longValue(), lues.size());
            assertEquals(enBase.longValue(), pieces.compterParSinistre(id));
            for (PieceJustificative piece : lues) {
                assertEquals(id, pieces.trouverAvecProprietaire(piece.getId()).getSinistre().getId());
            }
            Number commentairesEnBase = (Number) em.createNativeQuery(
                            "SELECT COUNT(*) FROM commentaires_sinistres WHERE sinistre_id = :id")
                    .setParameter("id", id).getSingleResult();
            List<CommentaireSinistre> commentairesLus = commentaires.trouverParSinistre(id);
            assertEquals(commentairesEnBase.longValue(), commentairesLus.size());
            assertTrue(commentairesLus.stream().allMatch(c -> c.getAuteur().getNom() != null));
        }
        assertNull(pieces.trouverAvecProprietaire(-1L));
    }

    @Test
    void lesInterventionsDesAgentsExcluentLeClientDuSinistre() {
        List<Long> ids = sinistres.findAll().stream().map(Sinistre::getId).toList();

        List<Object[]> interventions = commentaires.interventionsAgents(ids);

        for (Object[] ligne : interventions) {
            assertEquals(3, ligne.length);
            assertTrue(ids.contains((Long) ligne[0]));
        }
        Number attendu = (Number) em.createNativeQuery(
                        "SELECT COUNT(*) FROM commentaires_sinistres c JOIN sinistres s ON s.id = c.sinistre_id"
                                + " JOIN contrats k ON k.id = s.contrat_id WHERE c.auteur_id <> k.client_id")
                .getSingleResult();
        assertEquals(attendu.longValue(), interventions.size());
    }
}
