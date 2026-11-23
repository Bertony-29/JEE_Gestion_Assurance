package j2e_assurance.service.utilisateur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.service.AuthService;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Recherche, consultation, modification et garde-fous des comptes sur la base de test locale, avec de vraies
 * transactions validées (pas de {@code @Transactional} sur la classe). Les comptes créés ({@code test-p1-*}) sont
 * supprimés après chaque test ; les comptes de démonstration ne sont jamais modifiés durablement. Ignoré sans base
 * de test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class UtilisateurServiceBaseTest {

    @Autowired
    private AuthService auth;

    @Autowired
    private UtilisateurService service;

    @Autowired
    private RoleService roles;

    @Autowired
    private PlatformTransactionManager gestionnaire;

    @PersistenceContext
    private EntityManager em;

    private TransactionTemplate transaction;

    @BeforeEach
    void preparer() {
        transaction = new TransactionTemplate(gestionnaire);
    }

    @AfterEach
    void supprimerLesComptesDeTest() {
        transaction.executeWithoutResult(statut ->
                em.createQuery("delete from Utilisateur u where u.email like 'test-p1-%'").executeUpdate());
    }

    private static String emailUnique() {
        return "test-p1-" + System.nanoTime() + "@exemple.fr";
    }

    private Long inscrire(String email, String nom) {
        return auth.inscrire(email, "motdepasse-p1", nom, "PrenomTestP1", "0612345678", "1 rue du Test");
    }

    private Long roleId(String libelle) {
        for (Role role : roles.lister()) {
            if (role.getLibelle().equals(libelle)) {
                return role.getId();
            }
        }
        throw new IllegalStateException("Rôle absent : " + libelle);
    }

    private static FormulaireUtilisateur saisie(String nom, String email) {
        Map<String, String> parametres = new HashMap<>();
        parametres.put("nom", nom);
        parametres.put("prenom", "PrenomTestP1");
        parametres.put("email", email);
        parametres.put("telephone", "0612345678");
        parametres.put("adresse", "2 rue du Test");
        Map<String, String> erreurs = new HashMap<>();
        FormulaireUtilisateur saisie = FormulaireUtilisateur.lire(parametres::get, false, erreurs);
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        return saisie;
    }

    @Test
    void rechercherParTexteEtParRole() {
        String nom = "ZzNomTestP1" + System.nanoTime();
        String email = emailUnique();
        Long id = inscrire(email, nom);

        List<Utilisateur> parNom = service.rechercher(nom.toLowerCase(), null);
        assertEquals(1, parNom.size());
        assertEquals(id, parNom.get(0).getId());
        assertEquals(1, service.rechercher(email.toUpperCase(), null).size());

        assertEquals(1, service.rechercher(nom, "CLIENT").size());
        assertTrue(service.rechercher(nom, "AGENT").isEmpty());

        List<Utilisateur> admins = service.rechercher(null, "ADMIN");
        assertTrue(admins.size() >= 1);
        assertTrue(admins.stream().allMatch(u -> "ADMIN".equals(u.getRole().getLibelle())));
    }

    @Test
    void rechercherNeTraitePasLesJokersDeLikeCommeDesJokers() {
        assertTrue(service.rechercher("%", null).isEmpty());
        assertTrue(service.rechercher("_", null).isEmpty());
    }

    @Test
    void trouverClientRendNullPourUnAgentEtLUtilisateurPourUnClient() {
        Long agentId = service.rechercher(null, "AGENT").get(0).getId();
        assertNull(service.trouverClient(agentId));
        assertNull(service.trouverClient(null));
        assertNull(service.trouverClient(Long.MAX_VALUE));

        Long clientId = inscrire(emailUnique(), "NomTestP1");
        assertNotNull(service.trouverClient(clientId));
    }

    @Test
    void modifierInformationsAvecLEmailDUnAutreCompteEstRefuse() {
        String emailA = emailUnique();
        Long idA = inscrire(emailA, "NomTestP1");
        String emailB = emailUnique();
        inscrire(emailB, "NomTestP1");

        assertThrows(EmailDejaUtiliseException.class,
                () -> service.modifierInformations(idA, saisie("NomModifie", emailB)));
        assertEquals("NomTestP1", service.trouver(idA).getNom());
    }

    @Test
    void modifierInformationsGardeSonPropreEmailEtChangeLesAutresChamps() {
        String email = emailUnique();
        Long id = inscrire(email, "NomTestP1");

        Utilisateur modifie = service.modifierInformations(id, saisie("NomModifie", email));
        assertEquals("NomModifie", modifie.getNom());
        assertEquals(email, modifie.getEmail());
        assertEquals("CLIENT", modifie.getRole().getLibelle());
        assertEquals("NomModifie", service.trouver(id).getNom());
    }

    @Test
    void telephoneEtAdresseVidesSontRangesNullALInscriptionEtALaModification() {
        String email = emailUnique();
        Long id = auth.inscrire(email, "motdepasse-p1", "NomTestP1", "PrenomTestP1", "", null);
        assertNull(service.trouver(id).getNumero());
        assertNull(service.trouver(id).getAdresse());

        service.modifierInformations(id, saisie("NomTestP1", email));
        assertEquals("0612345678", service.trouver(id).getNumero());
        assertEquals("2 rue du Test", service.trouver(id).getAdresse());

        Map<String, String> parametres = new HashMap<>();
        parametres.put("nom", "NomTestP1");
        parametres.put("prenom", "PrenomTestP1");
        parametres.put("email", email);
        parametres.put("telephone", "  ");
        parametres.put("adresse", "");
        Map<String, String> erreurs = new HashMap<>();
        service.modifierInformations(id, FormulaireUtilisateur.lire(parametres::get, false, erreurs));
        assertTrue(erreurs.isEmpty(), erreurs.toString());
        assertNull(service.trouver(id).getNumero());
        assertNull(service.trouver(id).getAdresse());
    }

    @Test
    void changerEtatDuDernierAdminActifEstRefuse() {
        // L'administrateur de démonstration reste actif : le seul compte désactivé est celui créé ici.
        Long adminDemoId = service.rechercher(null, "ADMIN").get(0).getId();
        Long adminTestId = auth.creer(emailUnique(), "motdepasse-p1", "NomAdminTestP1", "PrenomTestP1",
                null, null, roleId("ADMIN"));

        try {
            service.changerEtat(adminDemoId, adminTestId, false);
            assertTrue(service.trouver(adminDemoId).isActif());

            // Il ne reste qu'un administrateur actif (celui de démonstration) : le désactiver est refusé.
            assertThrows(RegleMetierException.class, () -> service.changerEtat(adminTestId, adminDemoId, false));
            assertTrue(service.trouver(adminDemoId).isActif());

            // Retirer son rôle est refusé aussi.
            assertThrows(RegleMetierException.class,
                    () -> service.changerRole(adminTestId, adminDemoId, roleId("AGENT")));
            assertEquals("ADMIN", service.trouver(adminDemoId).getRole().getLibelle());
        } finally {
            service.changerEtat(adminDemoId, adminTestId, true);
        }
    }

    @Test
    void leGardeFouDuDernierAdminAttendLeVerrouDuRoleAdmin() throws Exception {
        Long adminDemoId = service.rechercher(null, "ADMIN").get(0).getId();
        Long adminTestId = auth.creer(emailUnique(), "motdepasse-p1", "NomAdminTestP1", "PrenomTestP1",
                null, null, roleId("ADMIN"));
        CompletableFuture<Void> desactivation = null;
        try {
            // Une autre transaction tient le rôle ADMIN : le garde-fou doit l'attendre avant de compter. La
            // transaction de ce test est annulée en sortant du rappel, ce qui libère le verrou.
            desactivation = transaction.execute(statut -> {
                em.createNativeQuery("SELECT id FROM roles WHERE libelle = 'ADMIN' FOR UPDATE").getResultList();
                CompletableFuture<Void> enAttente = CompletableFuture.runAsync(
                        () -> service.changerEtat(adminDemoId, adminTestId, false));
                pause();
                assertFalse(enAttente.isDone(), "La vérification n'a pas attendu le verrou.");
                statut.setRollbackOnly();
                return enAttente;
            });
            desactivation.get(10, TimeUnit.SECONDS);
            assertFalse(service.trouver(adminTestId).isActif());
        } finally {
            if (desactivation != null) {
                desactivation.handle((r, e) -> null).get(10, TimeUnit.SECONDS);
            }
            service.changerEtat(adminDemoId, adminTestId, true);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void desactiverSoiMemeEstRefuseParLeService() {
        Long adminTestId = auth.creer(emailUnique(), "motdepasse-p1", "NomAdminTestP1", "PrenomTestP1",
                null, null, roleId("ADMIN"));
        assertThrows(RegleMetierException.class, () -> service.changerEtat(adminTestId, adminTestId, false));
        assertTrue(service.trouver(adminTestId).isActif());
    }

    @Test
    void changerLeRoleDUnClientFonctionne() {
        Long adminDemoId = service.rechercher(null, "ADMIN").get(0).getId();
        Long clientId = inscrire(emailUnique(), "NomTestP1");

        service.changerRole(adminDemoId, clientId, roleId("AGENT"));
        assertEquals("AGENT", service.trouver(clientId).getRole().getLibelle());
    }
}
