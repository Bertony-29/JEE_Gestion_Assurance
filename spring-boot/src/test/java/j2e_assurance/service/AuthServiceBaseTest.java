package j2e_assurance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.RoleRepository;
import j2e_assurance.service.utilisateur.UtilisateurService;
import j2e_assurance.support.BaseLocale;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Inscription, authentification et changement de mot de passe sur la base de test locale, avec de vraies
 * transactions validées (pas de {@code @Transactional} sur la classe). Les comptes créés ({@code test-p1-*}) sont
 * supprimés après chaque test. Ignoré sans base de test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class AuthServiceBaseTest {

    private static final String MOT_DE_PASSE = "motdepasse-p1";

    @Autowired
    private AuthService auth;

    @Autowired
    private UtilisateurService utilisateurs;

    @Autowired
    private RoleRepository roles;

    @Autowired
    private PlatformTransactionManager gestionnaire;

    @PersistenceContext
    private EntityManager em;

    @AfterEach
    void supprimerLesComptesDeTest() {
        new TransactionTemplate(gestionnaire).executeWithoutResult(statut ->
                em.createQuery("delete from Utilisateur u where u.email like 'test-p1-%'").executeUpdate());
    }

    private static String emailUnique() {
        return "test-p1-" + System.nanoTime() + "@exemple.fr";
    }

    private Long inscrire(String email) {
        return auth.inscrire(email, MOT_DE_PASSE, "NomTestP1", "PrenomTestP1", "0612345678", "1 rue du Test");
    }

    private Long adminId() {
        return utilisateurs.rechercher(null, "ADMIN").get(0).getId();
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
        utilisateurs.changerEtat(adminId(), id, false);
        assertThrows(AuthentificationException.class, () -> auth.authentifier(email, MOT_DE_PASSE));

        utilisateurs.changerEtat(adminId(), id, true);
        assertTrue(auth.authentifier(email, MOT_DE_PASSE).isActif());
    }

    @Test
    void leRoleReluEnBaseSuitLEtatEtLeChangementDeRole() {
        Long id = inscrire(emailUnique());
        assertEquals(Optional.of("CLIENT"), auth.roleSiActif(id));

        Long roleAgent = roles.trouverParLibelle("AGENT").orElseThrow().getId();
        utilisateurs.changerRole(adminId(), id, roleAgent);
        assertEquals(Optional.of("AGENT"), auth.roleSiActif(id));

        utilisateurs.changerEtat(adminId(), id, false);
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
        assertThrows(RegleMetierException.class,
                () -> auth.modifierMotDePasse(id, "faux-ancien-mdp", "nouveau-mdp-p1"));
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
