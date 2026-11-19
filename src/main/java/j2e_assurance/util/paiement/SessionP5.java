package j2e_assurance.util.paiement;

import j2e_assurance.dao.UtilisateurDAO;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Arrays;

/**
 * Lecture de la session HTTP pour le module P5 (paiements et statistiques).
 *
 * La connexion de P1 ({@code /connexion}) range deux attributs dans la session :
 * {@code utilisateurId} (un {@code Long}) et {@code role} (un {@code String} : CLIENT, AGENT ou ADMIN).
 * Cette classe ne lit que ces deux clés. Elle gère aussi le message « flash », affiché une seule
 * fois après une redirection (POST puis redirection puis GET).
 */
public final class SessionP5 {

    /** Clé de session posée par P1 : identifiant de l'utilisateur connecté. */
    public static final String ATTRIBUT_UTILISATEUR_ID = "utilisateurId";

    /** Clé de session posée par P1 : libellé du rôle de l'utilisateur connecté. */
    public static final String ATTRIBUT_ROLE = "role";

    /** Clé de session du message flash de P5. */
    public static final String ATTRIBUT_FLASH = "flash";

    private SessionP5() {
    }

    /**
     * Identifiant de l'utilisateur connecté, lu dans la session.
     *
     * @param req requête en cours
     * @return l'identifiant, ou {@code null} si personne n'est connecté
     */
    public static Long utilisateurId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        return (Long) session.getAttribute(ATTRIBUT_UTILISATEUR_ID);
    }

    /**
     * Rôle de l'utilisateur connecté, lu dans la session.
     *
     * @param req requête en cours
     * @return CLIENT, AGENT ou ADMIN, ou {@code null} si personne n'est connecté
     */
    public static String role(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        return (String) session.getAttribute(ATTRIBUT_ROLE);
    }

    /**
     * Contrôle d'accès en tête de servlet. Personne de connecté : redirection vers {@code /connexion}.
     * Connecté avec un rôle qui n'est pas dans {@code roles} : erreur 403. La servlet doit alors
     * s'arrêter : {@code if (!SessionP5.exiger(req, resp, "AGENT", "ADMIN")) return;}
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
        String role = role(req);
        boolean autorise = roles.length == 0 || Arrays.asList(roles).contains(role);
        if (!autorise) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
        return autorise;
    }

    /**
     * Range un message à afficher après la prochaine redirection.
     *
     * @param req     requête en cours
     * @param message texte du message
     */
    public static void flash(HttpServletRequest req, String message) {
        req.getSession().setAttribute(ATTRIBUT_FLASH, message);
    }

    /**
     * Lit le message flash et le retire de la session (il ne s'affiche qu'une fois).
     *
     * @param req requête en cours
     * @return le message, ou {@code null} s'il n'y en a pas
     */
    public static String prendreFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        String message = (String) session.getAttribute(ATTRIBUT_FLASH);
        session.removeAttribute(ATTRIBUT_FLASH);
        return message;
    }

    /**
     * Pose les attributs attendus par le layout commun de P6 ({@code header.jspf}) :
     * {@code pageTitle}, {@code activePage}, {@code roleUtilisateur} (rôle de session) et
     * {@code prenomClient} (prénom de l'utilisateur chargé par son identifiant de session).
     * Pose aussi {@code flash}, le message à afficher une fois, retiré de la session.
     *
     * @param req        requête en cours (utilisateur déjà contrôlé par {@link #exiger})
     * @param titre      titre de l'onglet du navigateur
     * @param pageActive entrée de menu à surligner : {@code paiements} ou {@code statistiques}
     */
    public static void poserLayout(HttpServletRequest req, String titre, String pageActive) {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", pageActive);
        req.setAttribute("roleUtilisateur", role(req));
        req.setAttribute("prenomClient", prenom(utilisateurId(req)));
        req.setAttribute(ATTRIBUT_FLASH, prendreFlash(req));
    }

    /** Prénom de l'utilisateur, lu en base avec le DAO de P1 ; {@code null} s'il n'existe pas. */
    private static String prenom(Long utilisateurId) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            Utilisateur utilisateur = new UtilisateurDAO(em).trouver(utilisateurId);
            return utilisateur == null ? null : utilisateur.getPrenom();
        } finally {
            em.close();
        }
    }
}
