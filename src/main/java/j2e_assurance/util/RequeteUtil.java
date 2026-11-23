package j2e_assurance.util;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Aides communes aux servlets : lecture de l'adresse demandée et affichage d'une vue avec le gabarit commun.
 */
public final class RequeteUtil {

    private RequeteUtil() {
    }

    /**
     * Découpe la partie de l'adresse qui suit celle de la servlet ({@code getPathInfo}) en segments, sans
     * segment vide : {@code /12/pieces/} donne {@code ["12", "pieces"]} ; une adresse vide ou {@code /} donne
     * un tableau vide.
     *
     * @param req requête en cours
     * @return les segments de l'adresse, dans l'ordre
     */
    public static String[] segments(HttpServletRequest req) {
        String chemin = req.getPathInfo();
        if (chemin == null) {
            return new String[0];
        }
        String propre = chemin.replaceAll("^/+|/+$", "");
        return propre.isEmpty() ? new String[0] : propre.split("/+");
    }

    /**
     * Partie de l'adresse qui suit celle de la servlet, sous une forme simple pour un {@code switch} :
     * {@code "/"} pour la racine, sinon {@code "/nouveau"}, {@code "/modifier"}...
     *
     * @param req requête en cours
     * @return l'action demandée, toujours précédée d'une barre oblique
     */
    public static String action(HttpServletRequest req) {
        return "/" + String.join("/", segments(req));
    }

    /**
     * Pose le titre de la page et l'entrée active du menu (lus par {@code header.jspf}), puis affiche la vue.
     *
     * @param req        requête en cours
     * @param resp       réponse en cours
     * @param vue        chemin de la JSP, par exemple {@code /WEB-INF/views/contrat/liste.jsp}
     * @param titre      titre de la page
     * @param pageActive entrée du menu à mettre en avant
     * @throws ServletException si la vue échoue
     * @throws IOException      si l'écriture de la réponse échoue
     */
    public static void afficher(HttpServletRequest req, HttpServletResponse resp, String vue, String titre,
                                String pageActive) throws ServletException, IOException {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", pageActive);
        req.getRequestDispatcher(vue).forward(req, resp);
    }
}
