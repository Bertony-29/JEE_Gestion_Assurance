package j2e_assurance.servlet.sinistre;

import j2e_assurance.dto.sinistre.FormulaireSinistre;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.util.RequeteUtil;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gestion des sinistres côté agent, sous {@code /sinistres} :
 * <ul>
 *   <li>{@code GET /} liste (filtres facultatifs {@code statut}, {@code contratId}, {@code q} : numéro ou nom du client) ;</li>
 *   <li>{@code GET /{id}} détail ; {@code GET /pieces/{id}} téléchargement d'une pièce ;</li>
 *   <li>{@code POST /{id}/statut} ({@code statut}, {@code motif} obligatoire au refus),
 *       {@code POST /{id}/commentaires} ({@code contenu}),
 *       {@code POST /{id}/indemnisation} ({@code montant}).</li>
 * </ul>
 * L'ADMIN consulte seulement : toute écriture lui est refusée (403).
 */
@WebServlet("/sinistres/*")
public class AgentSinistresServlet extends HttpServlet {

    static final String VUE_LISTE = "/WEB-INF/views/sinistre/agent-liste.jsp";
    static final String VUE_DETAIL = "/WEB-INF/views/sinistre/agent-detail.jsp";

    private static final int LONGUEUR_MOTIF = 1000;
    private static final int LONGUEUR_COMMENTAIRE = 2000;

    private final SinistreService service = new SinistreService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        String[] segments = RequeteUtil.segments(req);
        try {
            if (segments.length == 0) {
                afficherListe(req, resp);
            } else if (segments.length == 1) {
                afficherDetail(req, resp, PiecesHttp.identifiant(segments[0]), new LinkedHashMap<>());
            } else if (segments.length == 2 && "pieces".equals(segments[0])) {
                PiecesHttp.envoyer(resp, service.trouverPiece(null, PiecesHttp.identifiant(segments[1])),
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
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT)) {
            return;
        }
        String[] segments = RequeteUtil.segments(req);
        Long sinistreId = segments.length == 2 ? PiecesHttp.identifiant(segments[0]) : null;
        if (sinistreId == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Long agentId = SessionUtil.utilisateurId(req);
        Map<String, String> erreurs = new LinkedHashMap<>();
        try {
            switch (segments[1]) {
                case "statut" -> {
                    StatutSinistre cible = ValidationUtil.enumeration(StatutSinistre.class,
                            req.getParameter("statut"), "statut", erreurs);
                    String motif = null;
                    if (cible == StatutSinistre.REFUSE) {
                        motif = ValidationUtil.texte(req.getParameter("motif"), "motif", LONGUEUR_MOTIF, erreurs);
                    }
                    if (erreurs.isEmpty()) {
                        service.changerStatut(agentId, sinistreId, cible, motif);
                        SessionUtil.flash(req, SessionUtil.SUCCES, "Statut changé : " + cible.getLibelle() + ".");
                    }
                }
                case "commentaires" -> {
                    String contenu = ValidationUtil.texte(req.getParameter("contenu"), "contenu",
                            LONGUEUR_COMMENTAIRE, erreurs);
                    if (erreurs.isEmpty()) {
                        service.commenter(agentId, sinistreId, contenu);
                        SessionUtil.flash(req, SessionUtil.SUCCES, "Commentaire ajouté.");
                    }
                }
                case "indemnisation" -> {
                    BigDecimal montant = ValidationUtil.decimalPositif(req.getParameter("montant"), "montant",
                            erreurs);
                    if (montant != null && montant.compareTo(FormulaireSinistre.MONTANT_MAX) > 0) {
                        erreurs.put("montant", FormulaireSinistre.MESSAGE_MONTANT_MAX);
                    }
                    if (erreurs.isEmpty()) {
                        service.indemniser(agentId, sinistreId, montant);
                        SessionUtil.flash(req, SessionUtil.SUCCES, "Sinistre indemnisé.");
                    }
                }
                default -> {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
            }
        } catch (RefusSinistreException exception) {
            if (exception.estIntrouvable()) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            erreurs.put(exception.getChamp(), exception.getMessage());
        }
        if (erreurs.isEmpty()) {
            resp.sendRedirect(req.getContextPath() + "/sinistres/" + sinistreId);
            return;
        }
        try {
            afficherDetail(req, resp, sinistreId, erreurs);
        } catch (RefusSinistreException exception) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void afficherListe(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        StatutSinistre statut = ClientSinistresServlet.lireStatut(req);
        Long contratId = PiecesHttp.identifiant(req.getParameter("contratId"));
        String q = req.getParameter("q");
        String terme = ValidationUtil.estVide(q) ? null : q.trim();
        if (terme != null && terme.length() > 50) {
            terme = terme.substring(0, 50);
        }
        List<Sinistre> sinistres = service.listerPourAgent(statut, contratId, terme);
        req.setAttribute("sinistres", sinistres);
        req.setAttribute("traitePar", service.agentsAyantTraite(sinistres));
        req.setAttribute("statuts", StatutSinistre.values());
        req.setAttribute("statutChoisi", statut == null ? "" : statut.name());
        req.setAttribute("contratId", contratId);
        req.setAttribute("q", terme == null ? "" : terme);
        ClientSinistresServlet.poserLayout(req, "Sinistres");
        req.getRequestDispatcher(VUE_LISTE).forward(req, resp);
    }

    private void afficherDetail(HttpServletRequest req, HttpServletResponse resp, Long sinistreId,
                                Map<String, String> erreurs) throws ServletException, IOException {
        Sinistre sinistre = service.trouver(sinistreId);
        boolean peutEcrire = SessionUtil.AGENT.equals(SessionUtil.role(req));
        req.setAttribute("sinistre", sinistre);
        req.setAttribute("pieces", service.pieces(sinistre.getId()));
        req.setAttribute("commentaires", service.commentaires(sinistre.getId()));
        req.setAttribute("transitions", SinistreService.transitionsManuelles(sinistre.getStatut()));
        req.setAttribute("peutIndemniser", sinistre.getStatut().peutPasserA(StatutSinistre.INDEMNISE));
        req.setAttribute("peutEcrire", peutEcrire);
        req.setAttribute("erreurs", erreurs);
        ClientSinistresServlet.poserLayout(req, "Sinistre " + sinistre.getNumero());
        req.getRequestDispatcher(VUE_DETAIL).forward(req, resp);
    }
}
