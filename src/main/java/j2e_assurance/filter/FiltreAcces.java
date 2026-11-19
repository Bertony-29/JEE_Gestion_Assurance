package j2e_assurance.filter;

import j2e_assurance.persistence.BaseIndisponibleException;
import j2e_assurance.util.SessionUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Filtre commun appliqué à toutes les adresses de l'application.
 * <ul>
 *   <li>pose l'encodage UTF-8 des paramètres de requête ;</li>
 *   <li>applique la table des droits (section 6 du contrat commun) : adresse publique, ou utilisateur
 *       connecté exigé (sinon redirection vers {@code /connexion}), ou rôle exigé (sinon erreur 403) ;</li>
 *   <li>traduit une {@link BaseIndisponibleException} (directe ou en cause) en erreur 503.</li>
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
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        if (chemin.isEmpty()) {
            chemin = "/";
        }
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
        try {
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
     * Cherche une {@link BaseIndisponibleException} dans une erreur et ses causes successives.
     *
     * @param erreur erreur levée par la chaîne
     * @return l'exception trouvée, ou {@code null}
     */
    static BaseIndisponibleException trouverBaseIndisponible(Throwable erreur) {
        Throwable courante = erreur;
        int profondeur = 0;
        while (courante != null && profondeur < 20) {
            if (courante instanceof BaseIndisponibleException indisponible) {
                return indisponible;
            }
            Throwable suivante = courante instanceof ServletException servlet && servlet.getRootCause() != null
                    ? servlet.getRootCause() : courante.getCause();
            courante = suivante == courante ? null : suivante;
            profondeur++;
        }
        return null;
    }

    private static boolean correspond(String chemin, String prefixe) {
        return chemin.equals(prefixe) || chemin.startsWith(prefixe + "/");
    }
}
