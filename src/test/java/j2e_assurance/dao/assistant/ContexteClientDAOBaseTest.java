package j2e_assurance.dao.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.GarantieInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture du contexte d'un client sur la base de test (données de démonstration jouées, clients Sophie
 * et Lucas). Les tests ne font que lire. Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class ContexteClientDAOBaseTest extends BaseDeTest {

    private static final String EMAIL_SOPHIE = "sophie.martin@assurance-local.test";
    private static final String EMAIL_LUCAS = "lucas.bernard@assurance-local.test";

    private static Long sophieId;
    private static Long lucasId;

    private final ContexteClientDAO dao = new ContexteClientDAO();

    @BeforeAll
    static void lireLesIdentifiantsDesDeuxClients() {
        sophieId = identifiant(EMAIL_SOPHIE);
        lucasId = identifiant(EMAIL_LUCAS);
    }

    @Test
    void lesDeuxClientsDeDemonstrationExistent() {
        assertNotNull(sophieId);
        assertNotNull(lucasId);
        assertFalse(sophieId.equals(lucasId));
    }

    @Test
    void leContexteDeSophieNeContientQueSesContratsSinistresEtEcheances() {
        ContexteClient contexte = dao.charger(sophieId);

        assertNotNull(contexte);
        assertEquals(sophieId, contexte.getClientId());
        assertEquals("Sophie", contexte.getPrenom());
        assertEquals("Martin", contexte.getNom());

        Set<String> contratsDeSophie = numerosDeContrats(sophieId);
        Set<String> contratsDeLucas = numerosDeContrats(lucasId);
        assertFalse(contratsDeSophie.isEmpty());

        assertEquals(contratsDeSophie, numerosContrats(contexte));
        assertTrue(Collections.disjoint(contratsDeLucas, numerosContrats(contexte)));
        assertEquals(numerosDeSinistres(sophieId), numerosSinistres(contexte));
        assertTrue(Collections.disjoint(numerosDeSinistres(lucasId), numerosSinistres(contexte)));
        assertTrue(contratsDeSophie.containsAll(numerosContratsDesEcheances(contexte.getProchainesEcheances())));
        assertTrue(contratsDeSophie.containsAll(numerosContratsDesEcheances(contexte.getRetards())));
        assertTrue(contratsDeSophie.containsAll(numerosContratsDesSinistres(contexte)));
    }

    @Test
    void leContexteDeLucasNeContientQueSesDonnees() {
        ContexteClient contexte = dao.charger(lucasId);

        assertNotNull(contexte);
        assertEquals("Lucas", contexte.getPrenom());

        Set<String> contratsDeLucas = numerosDeContrats(lucasId);
        Set<String> contratsDeSophie = numerosDeContrats(sophieId);
        assertFalse(contratsDeLucas.isEmpty());

        assertEquals(contratsDeLucas, numerosContrats(contexte));
        assertTrue(Collections.disjoint(contratsDeSophie, numerosContrats(contexte)));
        assertEquals(numerosDeSinistres(lucasId), numerosSinistres(contexte));
        assertTrue(Collections.disjoint(numerosDeSinistres(sophieId), numerosSinistres(contexte)));
        assertTrue(contratsDeLucas.containsAll(numerosContratsDesEcheances(contexte.getProchainesEcheances())));
        assertTrue(contratsDeLucas.containsAll(numerosContratsDesEcheances(contexte.getRetards())));
    }

    @Test
    void lesContratsDeDemonstrationSontAttribuesAuBonClient() {
        Set<String> sophie = numerosContrats(dao.charger(sophieId));
        Set<String> lucas = numerosContrats(dao.charger(lucasId));

        assertTrue(sophie.contains("CTR-DEMO-001"));
        assertTrue(sophie.contains("CTR-DEMO-002"));
        assertFalse(sophie.contains("CTR-DEMO-003"));
        assertTrue(lucas.contains("CTR-DEMO-003"));
        assertTrue(lucas.contains("CTR-DEMO-008"));
        assertFalse(lucas.contains("CTR-DEMO-001"));
    }

    @Test
    void lesGarantiesDesContratsSontPresentes() {
        for (Long clientId : List.of(sophieId, lucasId)) {
            ContexteClient contexte = dao.charger(clientId);
            assertFalse(contexte.getContrats().isEmpty());
            for (ContratInfo contrat : contexte.getContrats()) {
                assertEquals(nombreDeGaranties(contrat.getNumero()), contrat.getGaranties().size(),
                        contrat.getNumero());
                if (contrat.isActif()) {
                    assertFalse(contrat.getGaranties().isEmpty(), contrat.getNumero());
                }
                for (GarantieInfo garantie : contrat.getGaranties()) {
                    assertNotNull(garantie.getNom());
                    assertNotNull(garantie.getDescription());
                }
            }
        }
    }

    @Test
    void leTypeEtLeStatutDesContratsSontRenseignes() {
        ContexteClient contexte = dao.charger(sophieId);

        ContratInfo auto = contexte.getContrats().stream()
                .filter(c -> c.getNumero().equals("CTR-DEMO-001")).findFirst().orElseThrow();
        assertTrue(auto.getTypeAssurance().startsWith("Auto"));
        assertTrue(auto.isActif());
        assertNotNull(auto.getDateDebut());
        assertNotNull(auto.getDateFin());
        assertNotNull(auto.getPrime());
        assertEquals(contexte.getContrats().stream().filter(ContratInfo::isActif).count(),
                contexte.getContratsActifs().size());
    }

    @Test
    void leDernierSinistreEstLePlusRecemmentDeclare() {
        for (Long clientId : List.of(sophieId, lucasId)) {
            ContexteClient contexte = dao.charger(clientId);
            SinistreInfo dernier = contexte.getDernierSinistre();

            assertNotNull(dernier, "client " + clientId);
            assertEquals(numeroDuDernierSinistreDeclare(clientId), dernier.getNumero());
            assertEquals(contexte.getSinistres().get(0).getNumero(), dernier.getNumero());
            for (SinistreInfo autre : contexte.getSinistres()) {
                assertFalse(autre.getDateDeclaration().isAfter(dernier.getDateDeclaration()));
            }
        }
        assertEquals("SIN-DEMO-001", dao.charger(sophieId).getDernierSinistre().getNumero());
        assertEquals("SIN-DEMO-002", dao.charger(lucasId).getDernierSinistre().getNumero());
    }

    @Test
    void unIdentifiantInexistantDonneNull() {
        assertNull(dao.charger(-1L));
        assertNull(dao.charger(Long.MAX_VALUE, LocalDate.now()));
    }

    @Test
    void lesEcheancesAVenirSontFuturesTrieesEtBornees() {
        LocalDate aujourdhui = LocalDate.now();
        ContexteClient contexte = dao.charger(sophieId, aujourdhui);

        List<EcheanceInfo> prochaines = contexte.getProchainesEcheances();
        assertFalse(prochaines.isEmpty());
        assertTrue(prochaines.size() <= ContexteClientDAO.NB_ECHEANCES);
        for (int i = 0; i < prochaines.size(); i++) {
            assertFalse(prochaines.get(i).getDateEcheance().isBefore(aujourdhui));
            if (i > 0) {
                assertFalse(prochaines.get(i).getDateEcheance().isBefore(prochaines.get(i - 1).getDateEcheance()));
            }
        }
        List<EcheanceInfo> retards = contexte.getRetards();
        for (int i = 1; i < retards.size(); i++) {
            assertFalse(retards.get(i).getDateEcheance().isBefore(retards.get(i - 1).getDateEcheance()));
        }
    }

    @Test
    void avecUneDateLointaineLesEcheancesEnAttentePassentDansLesRetards() {
        LocalDate dansDeuxAns = LocalDate.now().plusYears(2);

        for (Long clientId : List.of(sophieId, lucasId)) {
            ContexteClient aujourdhui = dao.charger(clientId);
            ContexteClient loin = dao.charger(clientId, dansDeuxAns);

            assertTrue(loin.getProchainesEcheances().isEmpty());
            long dues = nombrePaiementsDus(clientId);
            assertEquals(dues, loin.getRetards().size(), "client " + clientId);
            assertTrue(loin.getRetards().size() > aujourdhui.getRetards().size(), "client " + clientId);
        }
    }

    @Test
    void leCatalogueEstNonVideEtTrieParNom() {
        ContexteClient contexte = dao.charger(sophieId);

        List<String> noms = contexte.getCatalogue().stream().map(GarantieInfo::getNom).toList();
        assertFalse(noms.isEmpty());
        assertEquals(nomsDuCatalogueEnBase(), noms);
        assertEquals(noms, dao.charger(lucasId).getCatalogue().stream().map(GarantieInfo::getNom).toList());
    }

    private static Long identifiant(String email) {
        try (EntityManager em = nouvelEntityManager()) {
            return em.createQuery("SELECT u.id FROM Utilisateur u WHERE u.email = :email", Long.class)
                    .setParameter("email", email)
                    .getSingleResult();
        }
    }

    private static Set<String> numerosDeContrats(Long clientId) {
        try (EntityManager em = nouvelEntityManager()) {
            return Set.copyOf(em.createQuery("SELECT c.numero FROM Contrat c WHERE c.client.id = :id", String.class)
                    .setParameter("id", clientId).getResultList());
        }
    }

    private static Set<String> numerosDeSinistres(Long clientId) {
        try (EntityManager em = nouvelEntityManager()) {
            return Set.copyOf(em.createQuery("SELECT s.numero FROM Sinistre s WHERE s.contrat.client.id = :id",
                    String.class).setParameter("id", clientId).getResultList());
        }
    }

    private static String numeroDuDernierSinistreDeclare(Long clientId) {
        try (EntityManager em = nouvelEntityManager()) {
            return em.createQuery("SELECT s.numero FROM Sinistre s WHERE s.contrat.client.id = :id "
                            + "ORDER BY s.dateDeclaration DESC, s.id DESC", String.class)
                    .setParameter("id", clientId)
                    .setMaxResults(1)
                    .getSingleResult();
        }
    }

    private static long nombreDeGaranties(String numeroContrat) {
        try (EntityManager em = nouvelEntityManager()) {
            return em.createQuery("SELECT COUNT(g) FROM Contrat c JOIN c.garanties g WHERE c.numero = :numero",
                    Long.class).setParameter("numero", numeroContrat).getSingleResult();
        }
    }

    private static long nombrePaiementsDus(Long clientId) {
        try (EntityManager em = nouvelEntityManager()) {
            return em.createQuery("SELECT COUNT(p) FROM Paiement p WHERE p.contrat.client.id = :id "
                            + "AND p.statut IN (:attente, :retard)", Long.class)
                    .setParameter("id", clientId)
                    .setParameter("attente", StatutPaiement.EN_ATTENTE)
                    .setParameter("retard", StatutPaiement.EN_RETARD)
                    .getSingleResult();
        }
    }

    private static List<String> nomsDuCatalogueEnBase() {
        try (EntityManager em = nouvelEntityManager()) {
            return em.createQuery("SELECT g.nom FROM Garantie g ORDER BY g.nom", String.class).getResultList();
        }
    }

    private static Set<String> numerosContrats(ContexteClient contexte) {
        return contexte.getContrats().stream().map(ContratInfo::getNumero).collect(Collectors.toSet());
    }

    private static Set<String> numerosSinistres(ContexteClient contexte) {
        return contexte.getSinistres().stream().map(SinistreInfo::getNumero).collect(Collectors.toSet());
    }

    private static Set<String> numerosContratsDesSinistres(ContexteClient contexte) {
        return contexte.getSinistres().stream().map(SinistreInfo::getNumeroContrat).collect(Collectors.toSet());
    }

    private static Set<String> numerosContratsDesEcheances(List<EcheanceInfo> echeances) {
        return echeances.stream().map(EcheanceInfo::getNumeroContrat).collect(Collectors.toSet());
    }
}
