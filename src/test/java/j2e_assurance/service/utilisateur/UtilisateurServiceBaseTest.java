package j2e_assurance.service.utilisateur;

import j2e_assurance.dto.utilisateur.FormulaireUtilisateur;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.persistence.BaseDeTest;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Recherche, consultation, modification et garde-fous des comptes sur la base de test.
 * Les comptes créés ({@code test-p1-*}) sont supprimés à la fin ; les comptes de démonstration ne sont
 * jamais modifiés. Ignoré sans base de test.
 */
class UtilisateurServiceBaseTest extends BaseDeTest {

    private final AuthService auth = new AuthService();
    private final UtilisateurService service = new UtilisateurService();

    @AfterAll
    static void supprimerLesComptesDeTest() {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            em.createQuery("delete from Utilisateur u where u.email like 'test-p1-%'").executeUpdate();
            transaction.commit();
        } finally {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            em.close();
        }
    }

    private static String emailUnique() {
        return "test-p1-" + System.nanoTime() + "@exemple.fr";
    }

    private Long inscrire(String email, String nom) {
        return auth.inscrire(email, "motdepasse-p1", nom, "PrenomTestP1", "0612345678", "1 rue du Test");
    }

    private Long roleId(String libelle) {
        for (Role role : new RoleService().lister()) {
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
        EntityManager autre = JPAUtil.getEntityManager();
        CompletableFuture<Void> desactivation = null;
        try {
            // Une autre transaction tient le rôle ADMIN : le garde-fou doit l'attendre avant de compter.
            autre.getTransaction().begin();
            autre.createNativeQuery("SELECT id FROM roles WHERE libelle = 'ADMIN' FOR UPDATE").getResultList();
            desactivation = CompletableFuture.runAsync(() -> service.changerEtat(adminDemoId, adminTestId, false));
            Thread.sleep(1500);
            assertTrue(!desactivation.isDone(), "La vérification n'a pas attendu le verrou.");
            autre.getTransaction().rollback();
            desactivation.get(10, TimeUnit.SECONDS);
            assertTrue(!service.trouver(adminTestId).isActif());
        } finally {
            if (autre.getTransaction().isActive()) {
                autre.getTransaction().rollback();
            }
            autre.close();
            if (desactivation != null) {
                desactivation.handle((r, e) -> null).get(10, TimeUnit.SECONDS);
            }
            service.changerEtat(adminDemoId, adminTestId, true);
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
