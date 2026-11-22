package j2e_assurance.servlet.sinistre;

import j2e_assurance.dto.sinistre.SinistreForm;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.service.sinistre.ControlePieces;
import j2e_assurance.service.sinistre.PieceRecue;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sinistres du client connecté, sous {@code /espace-client/sinistres} :
 * <ul>
 *   <li>{@code GET /} historique (filtre facultatif {@code statut}) ;</li>
 *   <li>{@code GET|POST /declarer} formulaire de déclaration avec pièces (champ {@code pieces}) ;</li>
 *   <li>{@code GET /{id}} suivi ; {@code POST /{id}/pieces} ajout de pièces ;</li>
 *   <li>{@code GET /pieces/{id}} téléchargement d'une de ses pièces.</li>
 * </ul>
 * Sinistre ou pièce d'un autre client : 404.
 */
@WebServlet("/espace-client/sinistres/*")
@MultipartConfig(fileSizeThreshold = 1024 * 1024,
        maxFileSize = PiecesHttp.TAILLE_FICHIER_CONTENEUR,
        maxRequestSize = PiecesHttp.TAILLE_REQUETE_CONTENEUR)
public class ClientSinistresServlet extends HttpServlet {

    static final String VUE_LISTE = "/WEB-INF/views/sinistre/client-liste.jsp";
    static final String VUE_DECLARER = "/WEB-INF/views/sinistre/client-declarer.jsp";
    static final String VUE_DETAIL = "/WEB-INF/views/sinistre/client-detail.jsp";

    private static final String MESSAGE_TAILLE =
            "L'envoi est trop volumineux : chaque pièce fait au plus 5 Mo.";

    private static final String MESSAGE_NON_MULTIPART =
            "Le formulaire doit être envoyé avec ses pièces (encodage multipart/form-data) : rien n'a été enregistré.";

    private final SinistreService service = new SinistreService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.CLIENT)) {
            return;
        }
        String[] segments = segments(req);
        Long clientId = SessionUtil.utilisateurId(req);
        try {
            if (segments.length == 0) {
                afficherListe(req, resp, clientId);
            } else if (segments.length == 1 && "declarer".equals(segments[0])) {
                afficherFormulaire(req, resp, clientId, new SinistreForm(null, null, null, null, null),
                        new LinkedHashMap<>());
            } else if (segments.length == 1) {
                afficherDetail(req, resp, clientId, PiecesHttp.identifiant(segments[0]), new LinkedHashMap<>());
            } else if (segments.length == 2 && "pieces".equals(segments[0])) {
                PiecesHttp.envoyer(resp, service.trouverPiece(clientId, exigerId(segments[1])),
                        service.getStockage());
            } else {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (RefusSinistreException exception) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.CLIENT)) {
            return;
        }
        String[] segments = segments(req);
        Long clientId = SessionUtil.utilisateurId(req);
        if (segments.length == 1 && "declarer".equals(segments[0])) {
            declarer(req, resp, clientId);
        } else if (segments.length == 2 && "pieces".equals(segments[1])
                && PiecesHttp.identifiant(segments[0]) != null) {
            ajouterPieces(req, resp, clientId, PiecesHttp.identifiant(segments[0]));
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void declarer(HttpServletRequest req, HttpServletResponse resp, Long clientId)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        List<PieceRecue> pieces = List.of();
        if (!PiecesHttp.estMultipart(req)) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            erreurs.put("pieces", MESSAGE_NON_MULTIPART);
        } else {
            try {
                pieces = PiecesHttp.lire(req);
            } catch (IllegalStateException exception) {
                erreurs.put("pieces", MESSAGE_TAILLE);
            }
        }
        SinistreForm form = lireFormulaire(req);
        erreurs.putAll(form.valider());
        if (!erreurs.containsKey("pieces")) {
            String erreurPieces = ControlePieces.verifierLot(pieces, 0);
            if (erreurPieces != null) {
                erreurs.put("pieces", erreurPieces);
            }
        }
        if (erreurs.isEmpty()) {
            try {
                Sinistre sinistre = service.declarer(clientId, form, pieces);
                SessionUtil.flash(req, SessionUtil.SUCCES,
                        "Sinistre " + sinistre.getNumero() + " déclaré.");
                resp.sendRedirect(req.getContextPath() + "/espace-client/sinistres/" + sinistre.getId());
                return;
            } catch (RefusSinistreException exception) {
                erreurs.put(exception.getChamp(), exception.getMessage());
            }
        }
        if (!pieces.isEmpty() && !erreurs.containsKey("pieces")) {
            erreurs.put("pieces", "Rien n'a été enregistré : choisissez à nouveau vos pièces.");
        }
        afficherFormulaire(req, resp, clientId, form, erreurs);
    }

    private void ajouterPieces(HttpServletRequest req, HttpServletResponse resp, Long clientId, Long sinistreId)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        try {
            if (!PiecesHttp.estMultipart(req)) {
                resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                erreurs.put("pieces", MESSAGE_NON_MULTIPART);
                afficherDetail(req, resp, clientId, sinistreId, erreurs);
                return;
            }
            List<PieceRecue> pieces = PiecesHttp.lire(req);
            service.ajouterPieces(clientId, sinistreId, pieces);
            SessionUtil.flash(req, SessionUtil.SUCCES, pieces.size() == 1
                    ? "Pièce ajoutée." : pieces.size() + " pièces ajoutées.");
            resp.sendRedirect(req.getContextPath() + "/espace-client/sinistres/" + sinistreId);
            return;
        } catch (IllegalStateException exception) {
            erreurs.put("pieces", MESSAGE_TAILLE);
        } catch (RefusSinistreException exception) {
            if (exception.estIntrouvable()) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            erreurs.put(exception.getChamp(), exception.getMessage());
        }
        try {
            afficherDetail(req, resp, clientId, sinistreId, erreurs);
        } catch (RefusSinistreException exception) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void afficherListe(HttpServletRequest req, HttpServletResponse resp, Long clientId)
            throws ServletException, IOException {
        StatutSinistre statut = lireStatut(req);
        req.setAttribute("sinistres", service.listerPourClient(clientId, statut));
        req.setAttribute("statuts", StatutSinistre.values());
        req.setAttribute("statutChoisi", statut == null ? "" : statut.name());
        poserLayout(req, "Mes sinistres");
        req.getRequestDispatcher(VUE_LISTE).forward(req, resp);
    }

    private void afficherFormulaire(HttpServletRequest req, HttpServletResponse resp, Long clientId,
                                    SinistreForm form, Map<String, String> erreurs)
            throws ServletException, IOException {
        req.setAttribute("contrats", service.contratsDeclarables(clientId));
        Map<String, String> types = new LinkedHashMap<>();
        for (String code : SinistreForm.TYPES) {
            types.put(code, Sinistre.libelleType(code));
        }
        req.setAttribute("types", types);
        req.setAttribute("form", form);
        req.setAttribute("erreurs", erreurs);
        req.setAttribute("maxPieces", ControlePieces.MAX_PIECES);
        req.setAttribute("aujourdhui", LocalDate.now().toString());
        poserLayout(req, "Déclarer un sinistre");
        req.getRequestDispatcher(VUE_DECLARER).forward(req, resp);
    }

    private void afficherDetail(HttpServletRequest req, HttpServletResponse resp, Long clientId,
                                Long sinistreId, Map<String, String> erreurs)
            throws ServletException, IOException {
        Sinistre sinistre = service.trouverPourClient(clientId, exigerId(sinistreId));
        req.setAttribute("sinistre", sinistre);
        req.setAttribute("pieces", service.pieces(sinistre.getId()));
        req.setAttribute("commentaires", service.commentaires(sinistre.getId()));
        req.setAttribute("peutAjouterPieces", SinistreService.accepteDesPieces(sinistre.getStatut()));
        req.setAttribute("maxPieces", ControlePieces.MAX_PIECES);
        req.setAttribute("erreurs", erreurs);
        poserLayout(req, "Sinistre " + sinistre.getNumero());
        req.getRequestDispatcher(VUE_DETAIL).forward(req, resp);
    }

    private static SinistreForm lireFormulaire(HttpServletRequest req) {
        try {
            return new SinistreForm(req.getParameter("contratId"), req.getParameter("dateSinistre"),
                    req.getParameter("typeSinistre"), req.getParameter("description"),
                    req.getParameter("montantEstime"));
        } catch (IllegalStateException exception) {
            return new SinistreForm(null, null, null, null, null);
        }
    }

    /**
     * Lit le filtre {@code statut} ; absent ou inconnu : aucun filtre.
     */
    static StatutSinistre lireStatut(HttpServletRequest req) {
        String valeur = req.getParameter("statut");
        if (ValidationUtil.estVide(valeur)) {
            return null;
        }
        return ValidationUtil.enumeration(StatutSinistre.class, valeur, "statut", new HashMap<>());
    }

    static void poserLayout(HttpServletRequest req, String titre) {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", "sinistres");
    }

    /**
     * Découpe le chemin après l'adresse de la servlet, sans segment vide.
     */
    static String[] segments(HttpServletRequest req) {
        String chemin = req.getPathInfo();
        if (chemin == null || chemin.equals("/")) {
            return new String[0];
        }
        return chemin.replaceAll("^/+|/+$", "").split("/+");
    }

    private static Long exigerId(String segment) {
        return exigerId(PiecesHttp.identifiant(segment));
    }

    private static Long exigerId(Long id) {
        if (id == null) {
            throw RefusSinistreException.introuvable();
        }
        return id;
    }
}
