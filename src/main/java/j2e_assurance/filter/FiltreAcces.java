package j2e_assurance.filter;

import j2e_assurance.persistence.BaseIndisponibleException;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Filtre commun appliqué à toutes les adresses de l'application.
 * <ul>
 *   <li>pose l'encodage UTF-8 des paramètres de requête ;</li>
 *   <li>refuse (400) une adresse contenant {@code ;} ou {@code ..}, et décide sur le chemin résolu par
 *       Tomcat ({@code getServletPath()} et {@code getPathInfo()}) ;</li>
 *   <li>relit en base l'état et le rôle de l'utilisateur connecté à chaque requête : compte désactivé,
 *       session fermée ; rôle changé, session mise à jour avant le contrôle des droits ;</li>
 *   <li>applique la table des droits (section 6 du contrat commun) : adresse publique, ou utilisateur
 *       connecté exigé (sinon redirection vers {@code /connexion}), ou rôle exigé (sinon erreur 403) ;</li>
 *   <li>traduit en erreur 503 une {@link BaseIndisponibleException} (directe ou en cause), ainsi qu'une
 *       connexion à la base perdue en cours de route (base tombée après le démarrage).</li>
 * </ul>
 * Chaque servlet garde en plus son propre contrôle {@code SessionUtil.exiger(...)}.
 */
@WebFilter(filterName = "FiltreAcces", urlPatterns = "/*")
public class FiltreAcces extends HttpFilter {
    private static final long serialVersionUID = 1L;

    /** Adresses publiques exactes. */
    private static final Set<String> PUBLIQUES = Set.of("/", "/index.jsp", "/connexion", "/inscription",
            "/deconnexion");

    /** Préfixes publics (ressources statiques). */
    private static final List<String> PREFIXES_PUBLICS = List.of("/assets");

    private static final Set<String> TOUT_CONNECTE = Set.of();
    private static final Set<String> ADMIN = Set.of(SessionUtil.ADMIN);
    private static final Set<String> AGENT = Set.of(SessionUtil.AGENT);
    private static final Set<String> CLIENT = Set.of(SessionUtil.CLIENT);
    private static final Set<String> AGENT_ADMIN = Set.of(SessionUtil.AGENT, SessionUtil.ADMIN);
    private static final Set<String> ROLES_CONNUS = Set.of(SessionUtil.CLIENT, SessionUtil.AGENT, SessionUtil.ADMIN);

    /** Classe des codes SQL d'erreur de connexion (norme SQL : 08001, 08006...). */
    private static final String CLASSE_ERREUR_CONNEXION = "08";

    /** Relecture en base du rôle d'un utilisateur s'il est actif. */
    private final transient Function<Long, Optional<String>> lectureRole;

    /** Crée le filtre, qui relit le rôle par {@link AuthService#roleSiActif(Long)}. */
    public FiltreAcces() {
        this(id -> new AuthService().roleSiActif(id));
    }

    /**
     * Crée le filtre avec une autre relecture du rôle (tests : base qui tombe en cours de route).
     *
     * @param lectureRole relecture du rôle d'un utilisateur actif
     */
    FiltreAcces(Function<Long, Optional<String>> lectureRole) {
        this.lectureRole = lectureRole;
    }

    /**
     * Indique si une adresse est accessible sans être connecté.
     *
     * @param chemin adresse sans le chemin de contexte (ex. {@code /connexion})
     * @return vrai si l'adresse est publique
     */
    public static boolean estPublique(String chemin) {
        if (PUBLIQUES.contains(chemin)) {
            return true;
        }
        for (String prefixe : PREFIXES_PUBLICS) {
            if (correspond(chemin, prefixe)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Rôles autorisés sur une adresse non publique (table de la section 6 du contrat commun).
     * Sur {@code /contrats/*} et {@code /sinistres/*}, l'agent écrit et l'administrateur consulte :
     * une requête POST n'y est permise qu'à l'agent. Une adresse absente de la table exige
     * seulement d'être connecté.
     *
     * @param methode méthode HTTP ({@code GET}, {@code POST}...)
     * @param chemin  adresse sans le chemin de contexte (ex. {@code /admin/utilisateurs})
     * @return les rôles autorisés ; un ensemble vide signifie « tout utilisateur connecté »
     */
    public static Set<String> rolesAutorises(String methode, String chemin) {
        if (correspond(chemin, "/admin")) {
            return ADMIN;
        }
        if (correspond(chemin, "/agent")) {
            return AGENT;
        }
        if (correspond(chemin, "/espace-client")) {
            return CLIENT;
        }
        if (correspond(chemin, "/contrats") || correspond(chemin, "/sinistres")) {
            return "GET".equalsIgnoreCase(methode) || "HEAD".equalsIgnoreCase(methode) ? AGENT_ADMIN : AGENT;
        }
        if (correspond(chemin, "/garanties") || correspond(chemin, "/paiements")
                || correspond(chemin, "/statistiques")) {
            return AGENT_ADMIN;
        }
        return TOUT_CONNECTE;
    }

    /**
     * Décision du filtre pour une requête, sans effet de bord (testable sans conteneur).
     *
     * @param methode méthode HTTP
     * @param chemin  adresse sans le chemin de contexte
     * @param role    rôle de session, ou {@code null} si personne n'est connecté
     * @param connecte vrai si un utilisateur est connecté
     * @return {@link Decision#AUTORISE}, {@link Decision#CONNEXION} ou {@link Decision#INTERDIT}
     */
    public static Decision decider(String methode, String chemin, String role, boolean connecte) {
        if (estPublique(chemin)) {
            return Decision.AUTORISE;
        }
        if (!connecte) {
            return Decision.CONNEXION;
        }
        Set<String> roles = rolesAutorises(methode, chemin);
        return roles.isEmpty() || roles.contains(role) ? Decision.AUTORISE : Decision.INTERDIT;
    }

    /** Issue du contrôle d'accès. */
    public enum Decision {
        /** La requête continue. */
        AUTORISE,
        /** Personne n'est connecté : redirection vers {@code /connexion}. */
        CONNEXION,
        /** Rôle non autorisé : erreur 403. */
        INTERDIT
    }

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (req.getCharacterEncoding() == null) {
            req.setCharacterEncoding("UTF-8");
        }
        if (adresseSuspecte(req.getRequestURI())) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        String chemin = cheminResolu(req.getServletPath(), req.getPathInfo());
        try {
            rafraichirSession(req, chemin);
            Decision decision = decider(req.getMethod(), chemin, SessionUtil.role(req),
                    SessionUtil.utilisateurId(req) != null);
            if (decision == Decision.CONNEXION) {
                resp.sendRedirect(req.getContextPath() + "/connexion");
                return;
            }
            if (decision == Decision.INTERDIT) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            chain.doFilter(req, resp);
        } catch (IOException | ServletException | RuntimeException e) {
            BaseIndisponibleException indisponible = trouverBaseIndisponible(e);
            if (indisponible == null) {
                throw e;
            }
            getServletContext().log("Base de données indisponible pour " + chemin + " : "
                    + indisponible.getMessage());
            if (!resp.isCommitted()) {
                resp.reset();
                resp.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            }
        }
    }

    /**
     * Chemin de la requête tel que Tomcat l'a résolu (décodé, normalisé, sans paramètres {@code ;...}).
     *
     * @param servletPath chemin de la servlet ({@code getServletPath()})
     * @param pathInfo    suite du chemin ({@code getPathInfo()}), ou {@code null}
     * @return l'adresse sans le chemin de contexte, {@code /} si elle est vide
     */
    static String cheminResolu(String servletPath, String pathInfo) {
        String chemin = (servletPath == null ? "" : servletPath) + (pathInfo == null ? "" : pathInfo);
        return chemin.isEmpty() ? "/" : chemin;
    }

    /**
     * Indique si l'adresse brute contient un paramètre de chemin ({@code ;}) ou une remontée
     * ({@code ..}, même encodée) : aucune adresse de l'application n'en a besoin, elle est refusée.
     *
     * @param uriBrute adresse brute ({@code getRequestURI()})
     * @return vrai si l'adresse doit être refusée
     */
    static boolean adresseSuspecte(String uriBrute) {
        String uri = uriBrute.toLowerCase(Locale.ROOT).replace("%2e", ".");
        return uri.contains(";") || uri.contains("..");
    }

    /**
     * Rôle à garder en session d'après la base.
     *
     * @param roleBase rôle relu en base, vide si le compte est introuvable ou désactivé
     * @return le rôle, ou {@code null} si la session doit être fermée (compte inactif, introuvable,
     *         ou rôle hors {@code CLIENT}, {@code AGENT}, {@code ADMIN}, refusé aussi à la connexion)
     */
    static String roleAJour(Optional<String> roleBase) {
        return roleBase.filter(ROLES_CONNUS::contains).orElse(null);
    }

    /**
     * Relit en base l'état et le rôle de l'utilisateur connecté (sauf ressources statiques). Compte
     * inactif ou introuvable : session invalidée, la requête continue comme anonyme (donc renvoi vers
     * {@code /connexion} sur une adresse protégée). Rôle changé : la session prend le nouveau rôle.
     */
    private void rafraichirSession(HttpServletRequest req, String chemin) {
        Long utilisateurId = SessionUtil.utilisateurId(req);
        if (utilisateurId == null || correspond(chemin, "/assets")) {
            return;
        }
        String role = roleAJour(lectureRole.apply(utilisateurId));
        HttpSession session = req.getSession(false);
        if (role == null) {
            session.invalidate();
        } else if (!role.equals(SessionUtil.role(req))) {
            session.setAttribute(SessionUtil.ROLE, role);
        }
    }

    /**
     * Cherche une {@link BaseIndisponibleException} dans une erreur et ses causes successives. Une connexion
     * perdue en cours de route (base tombée après le démarrage) ne lève pas cette exception mais une erreur
     * SQL de connexion, enveloppée par Hibernate : elle est traduite en {@link BaseIndisponibleException}.
     *
     * @param erreur erreur levée par la chaîne
     * @return l'exception trouvée (ou construite pour une connexion perdue), ou {@code null}
     */
    static BaseIndisponibleException trouverBaseIndisponible(Throwable erreur) {
        Throwable courante = erreur;
        int profondeur = 0;
        while (courante != null && profondeur < 20) {
            if (courante instanceof BaseIndisponibleException indisponible) {
                return indisponible;
            }
            if (connexionPerdue(courante)) {
                return new BaseIndisponibleException("La connexion à la base de données a été perdue.", courante);
            }
            Throwable suivante = courante instanceof ServletException servlet && servlet.getRootCause() != null
                    ? servlet.getRootCause() : courante.getCause();
            courante = suivante == courante ? null : suivante;
            profondeur++;
        }
        return null;
    }

    /**
     * Indique si une erreur est une perte de connexion à la base : délai d'attente du réservoir de connexions
     * dépassé ({@link SQLTransientConnectionException}) ou code SQL de la classe {@code 08}.
     *
     * @param erreur erreur à examiner (une seule, sans ses causes)
     * @return vrai si la base n'est plus joignable
     */
    static boolean connexionPerdue(Throwable erreur) {
        if (erreur instanceof SQLTransientConnectionException) {
            return true;
        }
        return erreur instanceof SQLException sql && sql.getSQLState() != null
                && sql.getSQLState().startsWith(CLASSE_ERREUR_CONNEXION);
    }

    private static boolean correspond(String chemin, String prefixe) {
        return chemin.equals(prefixe) || chemin.startsWith(prefixe + "/");
    }
}
