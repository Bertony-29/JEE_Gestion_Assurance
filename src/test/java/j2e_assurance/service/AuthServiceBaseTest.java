package j2e_assurance.service;

import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.persistence.BaseDeTest;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Inscription, authentification et changement de mot de passe sur la base de test.
 * Les comptes créés ({@code test-p1-*}) sont supprimés à la fin. Ignoré sans base de test.
 */
class AuthServiceBaseTest extends BaseDeTest {

    private static final String MOT_DE_PASSE = "motdepasse-p1";

    private final AuthService auth = new AuthService();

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

    private Long inscrire(String email) {
        return auth.inscrire(email, MOT_DE_PASSE, "NomTestP1", "PrenomTestP1", "0612345678", "1 rue du Test");
    }

    @Test
    void inscriptionCreeUnClientActifAuMotDePasseHache() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        assertNotNull(id);

        Utilisateur utilisateur = auth.authentifier(email, MOT_DE_PASSE);
        assertEquals(id, utilisateur.getId());
        assertEquals("CLIENT", utilisateur.getRole().getLibelle());
        assertTrue(utilisateur.isActif());
        assertEquals(email, utilisateur.getEmail());
        assertNotEquals(MOT_DE_PASSE, utilisateur.getMotDePasseHash());
        assertTrue(utilisateur.getMotDePasseHash().startsWith("$2"), "haché BCrypt attendu");
    }

    @Test
    void emailDejaPrisEstRefuseMemeEnMajuscules() {
        String email = emailUnique();
        inscrire(email);
        assertThrows(EmailDejaUtiliseException.class, () -> inscrire(email));
        assertThrows(EmailDejaUtiliseException.class, () -> inscrire(email.toUpperCase()));
    }

    @Test
    void authentificationReussitSansTenirCompteDeLaCasseDeLEmail() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        assertEquals(id, auth.authentifier(email.toUpperCase(), MOT_DE_PASSE).getId());
    }

    @Test
    void motDePasseFauxEstRefuse() {
        String email = emailUnique();
        inscrire(email);
        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, "mauvais-mot-de-passe"));
    }

    @Test
    void emailInconnuEstRefuse() {
        assertThrows(AuthentificationException.class,
                () -> auth.authentifier("inconnu-" + emailUnique(), MOT_DE_PASSE));
    }

    @Test
    void compteDesactiveEstRefuseALAuthentification() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        Long adminId = new UtilisateurService().rechercher(null, "ADMIN").get(0).getId();
        new UtilisateurService().changerEtat(adminId, id, false);
        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, MOT_DE_PASSE));

        new UtilisateurService().changerEtat(adminId, id, true);
        assertTrue(auth.authentifier(email, MOT_DE_PASSE).isActif());
    }

    @Test
    void leRoleReluEnBaseSuitLEtatEtLeChangementDeRole() {
        Long id = inscrire(emailUnique());
        Long adminId = new UtilisateurService().rechercher(null, "ADMIN").get(0).getId();
        assertEquals(Optional.of("CLIENT"), auth.roleSiActif(id));

        EntityManager em = JPAUtil.getEntityManager();
        Long roleAgent;
        try {
            roleAgent = em.createQuery("select r.id from Role r where r.libelle = 'AGENT'", Long.class)
                    .getSingleResult();
        } finally {
            em.close();
        }
        new UtilisateurService().changerRole(adminId, id, roleAgent);
        assertEquals(Optional.of("AGENT"), auth.roleSiActif(id));

        new UtilisateurService().changerEtat(adminId, id, false);
        assertEquals(Optional.empty(), auth.roleSiActif(id));
        assertEquals(Optional.empty(), auth.roleSiActif(-1L));
    }

    @Test
    void modifierMotDePasseAvecLeBonAncienPermetLaNouvelleConnexion() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        auth.modifierMotDePasse(id, MOT_DE_PASSE, "nouveau-mdp-p1");

        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, MOT_DE_PASSE));
        assertEquals(id, auth.authentifier(email, "nouveau-mdp-p1").getId());
    }

    @Test
    void modifierMotDePasseAvecUnAncienFauxLeveUneRegleMetier() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        assertThrows(RegleMetierException.class, () -> auth.modifierMotDePasse(id, "faux-ancien-mdp", "nouveau-mdp-p1"));
        assertEquals(id, auth.authentifier(email, MOT_DE_PASSE).getId());
    }

    @Test
    void unMotDePasseDePlusDe72OctetsEstSimplementFaux() throws AuthentificationException {
        String email = emailUnique();
        Long id = inscrire(email);
        String tropLong = "é".repeat(37);
        assertThrows(RegleMetierException.class, () -> auth.modifierMotDePasse(id, tropLong, "nouveau-mdp-p1"));
        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, tropLong));
        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, "a".repeat(200)));
        assertEquals(id, auth.authentifier(email, MOT_DE_PASSE).getId());
    }
}
