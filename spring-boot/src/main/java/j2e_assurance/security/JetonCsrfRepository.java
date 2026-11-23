package j2e_assurance.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.stereotype.Component;

/**
 * Dépôt du jeton anti-falsification (CSRF), au format de la version J2EE.
 *
 * <p>Le jeton fait 43 caractères (32 octets aléatoires en Base64 pour adresse, sans remplissage), reste le même pendant
 * toute la session (attribut {@code jetonCsrf}) et change à la connexion. Il est lu dans le paramètre {@code _csrf}
 * ou dans l'en-tête {@code X-CSRF-Token}. Le jeton par défaut de Spring Security (masqué, différent à chaque page)
 * ne conviendrait pas aux parcours de test, qui le relisent une fois par session.</p>
 */
@Component
public class JetonCsrfRepository implements CsrfTokenRepository {

    /** Attribut de session qui porte le jeton. */
    public static final String ATTRIBUT_SESSION = "jetonCsrf";
    /** Nom du champ de formulaire. */
    public static final String PARAMETRE = "_csrf";
    /** Nom de l'en-tête HTTP. */
    public static final String ENTETE = "X-CSRF-Token";

    private static final int TAILLE_JETON = 32;
    private static final SecureRandom ALEATOIRE = new SecureRandom();

    @Override
    public CsrfToken generateToken(HttpServletRequest request) {
        byte[] octets = new byte[TAILLE_JETON];
        ALEATOIRE.nextBytes(octets);
        return jeton(Base64.getUrlEncoder().withoutPadding().encodeToString(octets));
    }

    @Override
    public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
        if (token == null) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute(ATTRIBUT_SESSION);
            }
            return;
        }
        request.getSession().setAttribute(ATTRIBUT_SESSION, token.getToken());
    }

    @Override
    public CsrfToken loadToken(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return session.getAttribute(ATTRIBUT_SESSION) instanceof String valeur ? jeton(valeur) : null;
    }

    /**
     * Remplace le jeton de la session par un jeton neuf (à la connexion : un jeton lu avant ne sert plus).
     *
     * @param request  requête en cours
     * @param response réponse en cours
     */
    public void renouveler(HttpServletRequest request, HttpServletResponse response) {
        saveToken(generateToken(request), request, response);
    }

    private static CsrfToken jeton(String valeur) {
        return new DefaultCsrfToken(ENTETE, PARAMETRE, valeur);
    }
}
