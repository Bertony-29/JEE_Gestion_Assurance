package j2e_assurance.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.Serializable;
import java.util.Arrays;

/**
 * Lecture et écriture de la session HTTP, commune à tous les modules.
 *
 * La servlet {@code /connexion} range quatre attributs dans la session : {@code utilisateurId}
 * ({@code Long}), {@code role} ({@code String} : CLIENT, AGENT ou ADMIN), {@code prenom} et {@code nom}.
 * L'identifiant de l'utilisateur vient toujours de la session, jamais d'un paramètre de requête.
 * Cette classe gère aussi le message « flash », affiché une seule fois après une redirection.
 */
public final class SessionUtil {

    /** Clé de session : identifiant de l'utilisateur connecté ({@code Long}). */
    public static final String UTILISATEUR_ID = "utilisateurId";

    /** Clé de session : rôle de l'utilisateur connecté ({@code String}). */
    public static final String ROLE = "role";

    /** Clé de session : prénom de l'utilisateur connecté. */
    public static final String PRENOM = "prenom";

    /** Clé de session : nom de l'utilisateur connecté. */
    public static final String NOM = "nom";

    /** Clé de session du message flash (un objet {@link Flash}). */
    public static final String FLASH = "flash";

    /** Rôle client. */
    public static final String CLIENT = "CLIENT";

    /** Rôle agent. */
    public static final String AGENT = "AGENT";

    /** Rôle administrateur. */
    public static final String ADMIN = "ADMIN";

    /** Type de message flash : opération réussie. */
    public static final String SUCCES = "succes";

    /** Type de message flash : opération refusée ou en échec. */
    public static final String ERREUR = "erreur";

    private SessionUtil() {
    }

    /**
     * Identifiant de l'utilisateur connecté, lu dans la session.
     *
     * @param req requête en cours
     * @return l'identifiant, ou {@code null} si personne n'est connecté
     */
    public static Long utilisateurId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (Long) session.getAttribute(UTILISATEUR_ID);
    }

    /**
     * Rôle de l'utilisateur connecté, lu dans la session.
     *
     * @param req requête en cours
     * @return CLIENT, AGENT ou ADMIN, ou {@code null} si personne n'est connecté
     */
    public static String role(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (String) session.getAttribute(ROLE);
    }

    /**
     * Ouvre la session de l'utilisateur authentifié : change l'identifiant de session
     * (protection contre la fixation de session) puis pose les quatre clés.
     *
     * @param req           requête de connexion
     * @param utilisateurId identifiant de l'utilisateur
     * @param role          CLIENT, AGENT ou ADMIN
     * @param prenom        prénom affiché dans l'en-tête
     * @param nom           nom de l'utilisateur
     */
    public static void connecter(HttpServletRequest req, Long utilisateurId, String role,
                                 String prenom, String nom) {
        HttpSession session = req.getSession();
        req.changeSessionId();
        session.setAttribute(UTILISATEUR_ID, utilisateurId);
        session.setAttribute(ROLE, role);
        session.setAttribute(PRENOM, prenom);
        session.setAttribute(NOM, nom);
    }

    /**
     * Adresse d'accueil d'un rôle, sans le chemin de contexte.
     *
     * @param role CLIENT, AGENT ou ADMIN
     * @return {@code /admin}, {@code /agent}, {@code /espace-client}, ou {@code /connexion} pour un rôle inconnu
     */
    public static String accueil(String role) {
        if (ADMIN.equals(role)) {
            return "/admin";
        }
        if (AGENT.equals(role)) {
            return "/agent";
        }
        if (CLIENT.equals(role)) {
            return "/espace-client";
        }
        return "/connexion";
    }

    /**
     * Contrôle d'accès en tête de servlet. Personne de connecté : redirection vers {@code /connexion}.
     * Connecté avec un rôle absent de {@code roles} : erreur 403. La servlet s'arrête alors :
     * {@code if (!SessionUtil.exiger(req, resp, "AGENT", "ADMIN")) return;}
     *
     * @param req   requête en cours
     * @param resp  réponse, utilisée pour la redirection ou l'erreur
     * @param roles rôles acceptés ; aucun rôle donné = tout utilisateur connecté
     * @return {@code true} si l'accès est autorisé, {@code false} si la réponse a déjà été envoyée
     * @throws IOException si la redirection ou l'erreur ne peut pas être envoyée
     */
    public static boolean exiger(HttpServletRequest req, HttpServletResponse resp, String... roles)
            throws IOException {
        if (utilisateurId(req) == null) {
            resp.sendRedirect(req.getContextPath() + "/connexion");
            return false;
        }
        boolean autorise = roles.length == 0 || Arrays.asList(roles).contains(role(req));
        if (!autorise) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
        return autorise;
    }

    /**
     * Range un message à afficher après la prochaine redirection. L'en-tête commun
     * ({@code header.jspf}) l'affiche puis le retire de la session.
     *
     * @param req     requête en cours
     * @param type    {@link #SUCCES} ou {@link #ERREUR}
     * @param message texte du message
     */
    public static void flash(HttpServletRequest req, String type, String message) {
        req.getSession().setAttribute(FLASH, new Flash(type, message));
    }

    /**
     * Lit le message flash et le retire de la session (il ne s'affiche qu'une fois).
     * Inutile si la page inclut {@code header.jspf}, qui le fait déjà.
     *
     * @param req requête en cours
     * @return le message, ou {@code null} s'il n'y en a pas
     */
    public static Flash prendreFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object valeur = session.getAttribute(FLASH);
        session.removeAttribute(FLASH);
        return valeur instanceof Flash flash ? flash : null;
    }

    /**
     * Message flash : un type ({@link #SUCCES} ou {@link #ERREUR}) et un texte.
     */
    public static final class Flash implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String type;
        private final String message;

        /**
         * Crée un message flash.
         *
         * @param type    {@link #SUCCES} ou {@link #ERREUR}
         * @param message texte du message
         */
        public Flash(String type, String message) {
            this.type = type;
            this.message = message;
        }

        /**
         * Type du message.
         *
         * @return {@link #SUCCES} ou {@link #ERREUR}
         */
        public String getType() {
            return type;
        }

        /**
         * Texte du message.
         *
         * @return le texte
         */
        public String getMessage() {
            return message;
        }

        /**
         * Indique si le message signale une erreur (utile pour la classe CSS de la JSP).
         *
         * @return vrai si le type est {@link #ERREUR}
         */
        public boolean isErreur() {
            return ERREUR.equals(type);
        }
    }
}
