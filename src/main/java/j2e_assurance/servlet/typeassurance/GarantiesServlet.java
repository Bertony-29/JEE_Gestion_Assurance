package j2e_assurance.servlet.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.service.typeassurance.FormulaireGarantie;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gestion des garanties par l'agent et l'administrateur (sujet 2.4) : liste, création,
 * modification, suppression refusée si un type d'assurance ou un contrat l'utilise.
 * GET : {@code /garanties}, {@code /nouveau}, {@code /modifier?id=}.
 * POST : {@code /nouveau}, {@code /modifier}, {@code /supprimer}.
 */
@WebServlet("/garanties/*")
public class GarantiesServlet extends HttpServlet {

    private static final String RACINE = "/garanties";
    private static final String VUES = "/WEB-INF/views/garantie/";

    private final TypeAssuranceService service = new TypeAssuranceService();

    /** Affiche la liste ou le formulaire selon l'adresse. */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        switch (action(req)) {
            case "/" -> {
                req.setAttribute("garanties", service.listerGaranties());
                vue(req, resp, "liste.jsp", "Garanties");
            }
            case "/nouveau" -> afficherFormulaire(req, resp, null, new FormulaireGarantie(null, null),
                    new LinkedHashMap<>());
            case "/modifier" -> {
                Garantie garantie = garantieDemandee(req, resp);
                if (garantie != null) {
                    afficherFormulaire(req, resp, garantie.getId(), FormulaireGarantie.depuis(garantie),
                            new LinkedHashMap<>());
                }
            }
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /** Traite les formulaires de création, modification et suppression. */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        switch (action(req)) {
            case "/nouveau" -> enregistrer(req, resp, null);
            case "/modifier" -> {
                Garantie garantie = garantieDemandee(req, resp);
                if (garantie != null) {
                    enregistrer(req, resp, garantie.getId());
                }
            }
            case "/supprimer" -> supprimer(req, resp);
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void afficherFormulaire(HttpServletRequest req, HttpServletResponse resp, Long garantieId,
                                    FormulaireGarantie formulaire, Map<String, String> erreurs)
            throws ServletException, IOException {
        req.setAttribute("garantieId", garantieId);
        req.setAttribute("formulaire", formulaire);
        req.setAttribute("erreurs", erreurs);
        vue(req, resp, "formulaire.jsp", garantieId == null ? "Nouvelle garantie" : "Modifier la garantie");
    }

    private void enregistrer(HttpServletRequest req, HttpServletResponse resp, Long id)
            throws ServletException, IOException {
        FormulaireGarantie formulaire = new FormulaireGarantie(req.getParameter("nom"), req.getParameter("description"));
        Map<String, String> erreurs = formulaire.valider();
        Long enregistree = erreurs.isEmpty() ? service.enregistrerGarantie(id, formulaire, erreurs) : null;
        if (enregistree == null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            afficherFormulaire(req, resp, id, formulaire, erreurs);
            return;
        }
        SessionUtil.flash(req, SessionUtil.SUCCES, id == null ? "Garantie créée." : "Garantie modifiée.");
        resp.sendRedirect(req.getContextPath() + RACINE);
    }

    private void supprimer(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(req.getParameter("id"));
        TypeAssuranceService.Suppression issue = id == null
                ? TypeAssuranceService.Suppression.INTROUVABLE : service.supprimerGarantie(id);
        switch (issue) {
            case INTROUVABLE -> {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            case UTILISEE -> SessionUtil.flash(req, SessionUtil.ERREUR, "Cette garantie est proposée par un type"
                    + " d'assurance ou couverte par un contrat : suppression impossible.");
            case SUPPRIMEE -> SessionUtil.flash(req, SessionUtil.SUCCES, "Garantie supprimée.");
        }
        resp.sendRedirect(req.getContextPath() + RACINE);
    }

    /** Garantie désignée par le paramètre id ; répond 404 et renvoie null si elle est invalide ou inconnue. */
    private Garantie garantieDemandee(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(req.getParameter("id"));
        Garantie garantie = id == null ? null : service.trouverGarantie(id);
        if (garantie == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
        return garantie;
    }

    private static String action(HttpServletRequest req) {
        String chemin = req.getPathInfo();
        return chemin == null || chemin.isEmpty() ? "/" : chemin;
    }

    private static void vue(HttpServletRequest req, HttpServletResponse resp, String vue, String titre)
            throws ServletException, IOException {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", "garanties");
        req.getRequestDispatcher(VUES + vue).forward(req, resp);
    }
}
