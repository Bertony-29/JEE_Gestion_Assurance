package j2e_assurance.servlet.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.service.typeassurance.CalculPrime;
import j2e_assurance.service.typeassurance.FormulaireTypeAssurance;
import j2e_assurance.service.typeassurance.RegistreCalculsPrime;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gestion des types d'assurance par l'administrateur (sujet 2.3) : liste, détail avec la prime
 * indicative, création, modification avec les garanties disponibles, activation, suppression.
 * GET : {@code /admin/types-assurance}, {@code /detail?id=}, {@code /nouveau}, {@code /modifier?id=}.
 * POST : {@code /nouveau}, {@code /modifier}, {@code /activer}, {@code /supprimer}.
 */
@WebServlet("/admin/types-assurance/*")
public class TypesAssuranceServlet extends HttpServlet {

    private static final String RACINE = "/admin/types-assurance";
    private static final String VUES = "/WEB-INF/views/typeassurance/";

    private final TypeAssuranceService service = new TypeAssuranceService();

    /** Affiche la liste, le détail ou le formulaire selon l'adresse. */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.ADMIN)) {
            return;
        }
        String action = action(req);
        switch (action) {
            case "/" -> afficherListe(req, resp);
            case "/detail" -> afficherDetail(req, resp);
            case "/nouveau" -> afficherFormulaire(req, resp, null,
                    new FormulaireTypeAssurance(null, null, null, null, null), new LinkedHashMap<>());
            case "/modifier" -> {
                TypeAssurance type = typeDemande(req, resp);
                if (type != null) {
                    afficherFormulaire(req, resp, type.getId(), FormulaireTypeAssurance.depuis(type),
                            new LinkedHashMap<>());
                }
            }
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /** Traite les formulaires de création, modification, activation et suppression. */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.ADMIN)) {
            return;
        }
        switch (action(req)) {
            case "/nouveau" -> enregistrer(req, resp, null);
            case "/modifier" -> {
                TypeAssurance type = typeDemande(req, resp);
                if (type != null) {
                    enregistrer(req, resp, type.getId());
                }
            }
            case "/activer" -> activer(req, resp);
            case "/supprimer" -> supprimer(req, resp);
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void afficherListe(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setAttribute("types", service.listerTypes());
        vue(req, resp, "liste.jsp", "Types d'assurance");
    }

    private void afficherDetail(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        TypeAssurance type = typeDemande(req, resp);
        if (type == null) {
            return;
        }
        CalculPrime calcul = RegistreCalculsPrime.pour(type);
        List<Garantie> garanties = type.getGaranties().stream()
                .sorted(Comparator.comparing(Garantie::getNom))
                .toList();
        req.setAttribute("type", type);
        req.setAttribute("garanties", garanties);
        req.setAttribute("primeIndicative", calcul.calculer(type));
        req.setAttribute("explicationPrime", calcul.explication());
        req.setAttribute("calculPropre", RegistreCalculsPrime.estConnu(type.getCode()));
        vue(req, resp, "detail.jsp", type.getNom());
    }

    private void afficherFormulaire(HttpServletRequest req, HttpServletResponse resp, Long typeId,
                                    FormulaireTypeAssurance formulaire, Map<String, String> erreurs)
            throws ServletException, IOException {
        req.setAttribute("typeId", typeId);
        req.setAttribute("formulaire", formulaire);
        req.setAttribute("erreurs", erreurs);
        req.setAttribute("garanties", service.listerGaranties());
        vue(req, resp, "formulaire.jsp", typeId == null ? "Nouveau type d'assurance" : "Modifier le type d'assurance");
    }

    private void enregistrer(HttpServletRequest req, HttpServletResponse resp, Long id)
            throws ServletException, IOException {
        FormulaireTypeAssurance formulaire = new FormulaireTypeAssurance(req.getParameter("nom"),
                req.getParameter("description"), req.getParameter("prixBase"), req.getParameter("code"),
                req.getParameterValues("garanties"));
        Map<String, String> erreurs = formulaire.valider();
        Long enregistre = erreurs.isEmpty() ? service.enregistrerType(id, formulaire, erreurs) : null;
        if (enregistre == null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            afficherFormulaire(req, resp, id, formulaire, erreurs);
            return;
        }
        SessionUtil.flash(req, SessionUtil.SUCCES, id == null ? "Type d'assurance créé." : "Type d'assurance modifié.");
        resp.sendRedirect(req.getContextPath() + RACINE + "/detail?id=" + enregistre);
    }

    private void activer(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(req.getParameter("id"));
        String actif = req.getParameter("actif");
        if (!"true".equals(actif) && !"false".equals(actif)) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Paramètre actif attendu : true ou false.");
            return;
        }
        if (id == null || !service.changerActivation(id, Boolean.parseBoolean(actif))) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        SessionUtil.flash(req, SessionUtil.SUCCES,
                "true".equals(actif) ? "Type d'assurance activé." : "Type d'assurance désactivé.");
        resp.sendRedirect(req.getContextPath() + RACINE + "/detail?id=" + id);
    }

    private void supprimer(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(req.getParameter("id"));
        TypeAssuranceService.Suppression issue = id == null
                ? TypeAssuranceService.Suppression.INTROUVABLE : service.supprimerType(id);
        switch (issue) {
            case INTROUVABLE -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            case UTILISEE -> {
                SessionUtil.flash(req, SessionUtil.ERREUR, "Ce type d'assurance est utilisé par au moins un contrat :"
                        + " suppression impossible. Vous pouvez le désactiver.");
                resp.sendRedirect(req.getContextPath() + RACINE + "/detail?id=" + id);
            }
            case SUPPRIMEE -> {
                SessionUtil.flash(req, SessionUtil.SUCCES, "Type d'assurance supprimé.");
                resp.sendRedirect(req.getContextPath() + RACINE);
            }
        }
    }

    /** Type désigné par le paramètre id ; répond 404 et renvoie null s'il est invalide ou inconnu. */
    private TypeAssurance typeDemande(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = ValidationUtil.identifiantOuNull(req.getParameter("id"));
        TypeAssurance type = id == null ? null : service.trouverType(id);
        if (type == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
        return type;
    }

    private static String action(HttpServletRequest req) {
        String chemin = req.getPathInfo();
        return chemin == null || chemin.isEmpty() ? "/" : chemin;
    }

    private static void vue(HttpServletRequest req, HttpServletResponse resp, String vue, String titre)
            throws ServletException, IOException {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", "types-assurance");
        req.getRequestDispatcher(VUES + vue).forward(req, resp);
    }
}
