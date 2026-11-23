package j2e_assurance.support;

import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.UtilisateurConnecte;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Sessions d'utilisateurs connectés pour les tests MockMvc, rangées comme le fait l'application (contexte de sécurité
 * et jeton anti-falsification dans la session HTTP). Le dépôt des utilisateurs (simulé) doit rendre le rôle du compte
 * pour {@code roleSiActif(id)}, sinon le filtre de relecture ferme la session.
 *
 * <pre>
 * mvc.perform(post("/profil").param("_csrf", SessionDeTest.JETON).session(SessionDeTest.session(2L, "AGENT")))
 * </pre>
 */
public final class SessionDeTest {

    /** Jeton anti-falsification rangé dans chaque session de test. */
    public static final String JETON = "jeton-de-test-0123456789-abcdefghijklmnopq";

    private SessionDeTest() {
    }

    /**
     * Session d'un utilisateur connecté.
     *
     * @param id   identifiant de l'utilisateur
     * @param role rôle ({@code ADMIN}, {@code AGENT} ou {@code CLIENT})
     * @return la session, avec le jeton {@link #JETON}
     */
    public static MockHttpSession session(long id, String role) {
        MockHttpSession session = new MockHttpSession();
        UtilisateurConnecte moi = new UtilisateurConnecte(id, role, "Prénom", "Nom");
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(
                UsernamePasswordAuthenticationToken.authenticated(moi, null, moi.autorites())));
        session.setAttribute(JetonCsrfRepository.ATTRIBUT_SESSION, JETON);
        return session;
    }
}
