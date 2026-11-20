package j2e_assurance.servlet.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.util.paiement.SessionP5;
import j2e_assurance.util.paiement.Validateur;
import jakarta.servlet.ServletException;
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
 * Liste des paiements côté agent : {@code GET /paiements?filtre=&contratId=}.
 *
 * Réservée aux rôles AGENT et ADMIN. Sans {@code contratId} : tous les paiements selon le filtre
 * (par défaut {@code attente}). Avec {@code contratId} : l'échéancier complet du contrat, et le
 * bouton de génération s'il n'a aucune échéance due. La page ne fait que lire : les retards sont
 * marqués en tâche de fond par {@link MarquageRetardsListener}.
 */
@WebServlet("/paiements")
public class AgentPaiementsServlet extends HttpServlet {

    static final String VUE = "/WEB-INF/views/paiement/agent-liste.jsp";

    private final PaiementDAO paiementDAO = new PaiementDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionP5.exiger(req, resp, "AGENT", "ADMIN")) {
            return;
        }
        afficher(req, resp, paiementDAO, new LinkedHashMap<>());
    }

    /**
     * Prépare et affiche la liste agent. Aussi appelée par les servlets d'action pour réafficher
     * la page avec les erreurs de saisie. Contrat inconnu : 404.
     *
     * @param erreurs erreurs à afficher en haut de la page (vide si aucune)
     */
    static void afficher(HttpServletRequest req, HttpServletResponse resp, PaiementDAO paiementDAO,
                         Map<String, String> erreurs) throws ServletException, IOException {
        String filtre = lireFiltre(req);
        Long contratId = lireContratId(req, erreurs);

        Contrat contrat = null;
        if (contratId != null) {
            contrat = paiementDAO.chargerContrat(contratId);
            if (contrat == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
        }
        List<Paiement> paiements = paiementDAO.findAgent(filtre, contratId);
        boolean peutGenerer = contrat != null
                && PaiementDAO.peutRecevoirEcheances(contrat)
                && paiements.stream().allMatch(p -> p.getStatut() == StatutPaiement.ANNULE);

        req.setAttribute("filtre", filtre);
        req.setAttribute("contrat", contrat);
        req.setAttribute("paiements", paiements);
        req.setAttribute("totaux", PaiementDAO.totaux(paiements));
        req.setAttribute("peutGenerer", peutGenerer);
        req.setAttribute("modes", ModePaiement.values());
        req.setAttribute("aujourdhui", LocalDate.now().toString());
        req.setAttribute("nomsTypes", paiementDAO.nomsTypesAssurance());
        req.setAttribute("erreurs", erreurs);
        SessionP5.poserLayout(req, contrat == null ? "Paiements" : "Échéancier du contrat " + contrat.getNumero(),
                "paiements");
        req.getRequestDispatcher(VUE).forward(req, resp);
    }

    /**
     * Lit le paramètre {@code filtre} contre la liste blanche ; absent ou inconnu : {@code attente}.
     */
    static String lireFiltre(HttpServletRequest req) {
        String filtre = Validateur.dansListe(req.getParameter("filtre"), "filtre", new HashMap<>(),
                PaiementDAO.FILTRES);
        return filtre != null ? filtre : PaiementDAO.FILTRE_ATTENTE;
    }

    /**
     * Lit le paramètre facultatif {@code contratId}.
     *
     * @param erreurs reçoit un message si la valeur est saisie mais invalide
     * @return l'identifiant, ou {@code null} s'il est absent ou invalide
     */
    static Long lireContratId(HttpServletRequest req, Map<String, String> erreurs) {
        String valeur = req.getParameter("contratId");
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return Validateur.entierPositif(valeur, "Contrat", erreurs);
    }

    /**
     * Adresse de retour après une action réussie : la liste avec le même filtre et le même contrat.
     * Construite uniquement à partir de valeurs validées.
     */
    static String urlListe(HttpServletRequest req) {
        Long contratId = lireContratId(req, new HashMap<>());
        return req.getContextPath() + "/paiements?filtre=" + lireFiltre(req)
                + (contratId != null ? "&contratId=" + contratId : "");
    }
}
