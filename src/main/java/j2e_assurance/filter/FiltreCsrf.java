package j2e_assurance.filter;

import j2e_assurance.util.SessionUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionIdListener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Protection commune contre la falsification de requête (CSRF) : un autre site ne doit pas pouvoir faire
 * envoyer à notre application un formulaire au nom d'un utilisateur connecté.
 * <ul>
 *   <li>chaque session reçoit un jeton aléatoire (32 octets de {@link SecureRandom}), rangé sous
 *       l'attribut {@value #ATTRIBUT_SESSION} et créé à la première page demandée ;</li>
 *   <li>chaque formulaire {@code method="post"} recopie ce jeton dans le champ caché {@value #PARAMETRE}
 *       (fragment {@code /WEB-INF/jspf/csrf.jspf}) ; un appel JavaScript peut aussi l'envoyer par
 *       l'en-tête {@value #ENTETE} ;</li>
 *   <li>toute requête qui modifie (POST, PUT, DELETE...) sans jeton, ou avec un jeton différent de celui
 *       de la session, reçoit l'erreur 403 ; GET, HEAD et OPTIONS passent sans contrôle ;</li>
 *   <li>exception : un envoi sur {@code /connexion}, {@code /inscription} ou {@code /deconnexion} au jeton
 *       manquant ou faux (page restée ouverte après la fin de la session) est renvoyé (303) vers son
 *       formulaire avec le message « Votre session a expiré, veuillez recommencer », sans exécuter
 *       l'action.</li>
 * </ul>
 * Un site tiers ne peut pas lire nos pages, il ne connaît donc pas le jeton. Le filtre est déclaré dans
 * {@code web.xml} après {@link FiltreAcces}, qui pose l'encodage UTF-8 et renvoie d'abord vers
 * {@code /connexion} un visiteur non connecté. Il écoute aussi le changement d'identifiant de session
 * ({@code SessionUtil.connecter}) pour donner un jeton neuf à chaque connexion.
 */
public class FiltreCsrf extends HttpFilter implements HttpSessionIdListener {
    private static final long serialVersionUID = 1L;

    /** Attribut de session qui contient le jeton. */
    public static final String ATTRIBUT_SESSION = "jetonCsrf";

    /** Nom du champ caché des formulaires. */
    public static final String PARAMETRE = "_csrf";

    /** En-tête accepté pour les appels JavaScript. */
    public static final String ENTETE = "X-CSRF-Token";

    /** Méthodes qui ne modifient rien : pas de contrôle. */
    private static final Set<String> METHODES_SURES = Set.of("GET", "HEAD", "OPTIONS");

    /** Taille du jeton avant encodage, en octets. */
    private static final int TAILLE_JETON = 32;

    private static final SecureRandom ALEATOIRE = new SecureRandom();

    /** Message affiché quand un formulaire public est envoyé avec un jeton périmé. */
    static final String MESSAGE_SESSION_EXPIREE = "Votre session a expiré, veuillez recommencer.";

    /** Envois publics au jeton périmé : adresse visée, formulaire à recommencer. */
    private static final Map<String, String> FORMULAIRES_PUBLICS = Map.of(
            "/connexion", "/connexion",
            "/inscription", "/inscription",
            "/deconnexion", "/connexion");

    /**
     * Rend le jeton de la session, en le créant s'il n'existe pas encore.
     *
     * @param session session de l'utilisateur (connecté ou non)
     * @return le jeton, encodé en Base64 adapté aux adresses (43 caractères)
     */
    public static String jeton(HttpSession session) {
        synchronized (session) {
            Object existant = session.getAttribute(ATTRIBUT_SESSION);
            if (existant instanceof String valeur) {
                return valeur;
            }
            String valeur = nouveauJeton();
            session.setAttribute(ATTRIBUT_SESSION, valeur);
            return valeur;
        }
    }

    /**
     * Remplace le jeton de la session par un jeton neuf (appelé quand l'identifiant de session change).
     *
     * @param session session concernée
     */
    public static void renouveler(HttpSession session) {
        synchronized (session) {
            session.setAttribute(ATTRIBUT_SESSION, nouveauJeton());
        }
    }

    /**
     * Compare le jeton reçu à celui de la session, en temps constant ({@link MessageDigest#isEqual}).
     *
     * @param session session de la requête, ou {@code null} s'il n'y en a pas
     * @param fourni  jeton reçu, ou {@code null}
     * @return vrai seulement si la session a un jeton et que le jeton reçu lui est identique
     */
    public static boolean jetonValide(HttpSession session, String fourni) {
        if (session == null || fourni == null) {
            return false;
        }
        Object attendu = session.getAttribute(ATTRIBUT_SESSION);
        if (!(attendu instanceof String valeur)) {
            return false;
        }
        return MessageDigest.isEqual(valeur.getBytes(StandardCharsets.UTF_8),
                fourni.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Indique si une méthode HTTP est soumise au contrôle du jeton.
     *
     * @param methode méthode HTTP ({@code GET}, {@code POST}...)
     * @return vrai pour toute méthode autre que GET, HEAD et OPTIONS
     */
    public static boolean controleExige(String methode) {
        return methode == null || !METHODES_SURES.contains(methode.toUpperCase(Locale.ROOT));
    }

    /**
     * Jeton envoyé par le client : l'en-tête {@value #ENTETE} s'il est présent, sinon le champ
     * {@value #PARAMETRE} (corps du formulaire, y compris {@code multipart/form-data} quand la servlet
     * visée porte {@code @MultipartConfig}, ou adresse).
     *
     * @param req requête reçue
     * @return le jeton reçu, ou {@code null}
     */
    static String jetonFourni(HttpServletRequest req) {
        String entete = req.getHeader(ENTETE);
        if (entete != null && !entete.isEmpty()) {
            return entete;
        }
        return req.getParameter(PARAMETRE);
    }

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (!controleExige(req.getMethod())) {
            if (!estRessourceStatique(req.getServletPath())) {
                jeton(req.getSession());
            }
            chain.doFilter(req, resp);
            return;
        }
        if (!jetonValide(req.getSession(false), jetonFourni(req))) {
            String formulaire = formulaireARecommencer(req.getServletPath());
            if (formulaire != null) {
                SessionUtil.flash(req, SessionUtil.ERREUR, MESSAGE_SESSION_EXPIREE);
                resp.setStatus(HttpServletResponse.SC_SEE_OTHER);
                resp.setHeader("Location", req.getContextPath() + formulaire);
                return;
            }
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(req, resp);
    }

    /**
     * Formulaire vers lequel renvoyer un envoi public au jeton manquant ou faux. Sur {@code /connexion},
     * {@code /inscription} et {@code /deconnexion}, un tel envoi vient presque toujours d'une page restée
     * ouverte au-delà de la durée de la session : un 403 serait trompeur, l'action n'est pas exécutée et
     * le visiteur recommence. Les autres adresses gardent le 403.
     *
     * @param chemin adresse visée, sans le chemin de contexte
     * @return {@code /connexion} ou {@code /inscription}, ou {@code null} pour un refus 403
     */
    static String formulaireARecommencer(String chemin) {
        return chemin == null ? null : FORMULAIRES_PUBLICS.get(chemin);
    }

    /**
     * Nouvelle connexion ({@code changeSessionId}) : le jeton connu avant la connexion n'est plus valable.
     *
     * @param event    session dont l'identifiant vient de changer
     * @param ancienId identifiant précédent
     */
    @Override
    public void sessionIdChanged(HttpSessionEvent event, String ancienId) {
        renouveler(event.getSession());
    }

    private static boolean estRessourceStatique(String chemin) {
        return chemin != null && (chemin.equals("/assets") || chemin.startsWith("/assets/"));
    }

    private static String nouveauJeton() {
        byte[] octets = new byte[TAILLE_JETON];
        ALEATOIRE.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }
}
