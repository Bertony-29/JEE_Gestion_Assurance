package j2e_assurance.controller.sinistre;

import j2e_assurance.dto.sinistre.FormulaireSinistre;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gestion des sinistres côté agent, sous {@code /sinistres} (ancienne {@code AgentSinistresServlet}) :
 * <ul>
 *   <li>{@code GET /} liste (filtres facultatifs {@code statut}, {@code contratId}, {@code q} : numéro ou nom du client) ;</li>
 *   <li>{@code GET /{id}} détail ; {@code GET /pieces/{id}} téléchargement d'une pièce ;</li>
 *   <li>{@code POST /{id}/statut} ({@code statut}, {@code motif} obligatoire au refus),
 *       {@code POST /{id}/commentaires} ({@code contenu}),
 *       {@code POST /{id}/indemnisation} ({@code montant}).</li>
 * </ul>
 * L'ADMIN consulte seulement : toute écriture lui est refusée (403).
 */
@Controller
public class AgentSinistresController {

    static final String VUE_LISTE = "sinistre/agent-liste";
    static final String VUE_DETAIL = "sinistre/agent-detail";

    private static final int LONGUEUR_MOTIF = 1000;
    private static final int LONGUEUR_COMMENTAIRE = 2000;

    private final SinistreService service;

    /**
     * @param service règles métier des sinistres
     */
    public AgentSinistresController(SinistreService service) {
        this.service = service;
    }

    /**
     * Liste des sinistres, filtrée.
     *
     * @param moi agent ou administrateur connecté
     * @param statut filtre facultatif (inconnu : aucun filtre)
     * @param contratId filtre facultatif (non numérique : aucun filtre)
     * @param q partie du numéro ou du nom du client, facultative (50 caractères au plus)
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/sinistres", "/sinistres/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String statut,
                        @RequestParam(required = false) String contratId,
                        @RequestParam(required = false) String q, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        StatutSinistre choisi = ClientSinistresController.lireStatut(statut);
        Long contrat = PiecesHttp.identifiant(contratId);
        String terme = ValidationUtil.estVide(q) ? null : q.trim();
        if (terme != null && terme.length() > 50) {
            terme = terme.substring(0, 50);
        }
        List<Sinistre> sinistres = service.listerPourAgent(choisi, contrat, terme);
        model.addAttribute("sinistres", sinistres);
        model.addAttribute("traitePar", service.agentsAyantTraite(sinistres));
        model.addAttribute("statuts", StatutSinistre.values());
        model.addAttribute("statutChoisi", choisi == null ? "" : choisi.name());
        model.addAttribute("contratId", contrat);
        model.addAttribute("q", terme == null ? "" : terme);
        ClientSinistresController.poserLayout(model, "Sinistres");
        return VUE_LISTE;
    }

    /**
     * Détail d'un sinistre.
     *
     * @param moi agent ou administrateur connecté
     * @param id identifiant reçu dans l'adresse
     * @param model modèle de la vue
     * @return la vue du détail
     */
    @GetMapping("/sinistres/{id}")
    public String detail(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        try {
            return afficherDetail(model, moi, PiecesHttp.identifiant(id), new LinkedHashMap<>());
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Téléchargement d'une pièce, quel que soit son client.
     *
     * @param moi agent ou administrateur connecté
     * @param id identifiant de la pièce reçu dans l'adresse
     * @param response réponse qui reçoit le fichier
     * @throws IOException écriture impossible
     */
    @GetMapping("/sinistres/pieces/{id}")
    public void telecharger(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                            HttpServletResponse response) throws IOException {
        Acces.exiger(moi, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);
        try {
            PiecesHttp.envoyer(response, service.trouverPiece(null, PiecesHttp.identifiant(id)),
                    service.getStockage());
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Écritures de l'agent : {@code statut}, {@code commentaires} ou {@code indemnisation}.
     *
     * @param moi agent connecté
     * @param id identifiant du sinistre reçu dans l'adresse
     * @param action dernier segment de l'adresse
     * @param statut statut visé ({@code statut})
     * @param motif motif du refus ({@code statut})
     * @param contenu texte du commentaire ({@code commentaires})
     * @param montant montant d'indemnisation ({@code indemnisation})
     * @param model modèle de la vue
     * @param redirection message flash
     * @return redirection vers le détail, ou le détail réaffiché avec l'erreur
     */
    @PostMapping("/sinistres/{id}/{action}")
    public String ecrire(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                         @PathVariable String action,
                         @RequestParam(required = false) String statut,
                         @RequestParam(required = false) String motif,
                         @RequestParam(required = false) String contenu,
                         @RequestParam(required = false) String montant,
                         Model model, RedirectAttributes redirection) {
        Acces.exiger(moi, UtilisateurConnecte.AGENT);
        Long sinistreId = PiecesHttp.identifiant(id);
        if (sinistreId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Long agentId = moi.id();
        Map<String, String> erreurs = new LinkedHashMap<>();
        try {
            switch (action) {
                case "statut" -> {
                    StatutSinistre cible = ValidationUtil.enumeration(StatutSinistre.class, statut, "statut",
                            erreurs);
                    String motifSaisi = null;
                    if (cible == StatutSinistre.REFUSE) {
                        motifSaisi = ValidationUtil.texte(motif, "motif", LONGUEUR_MOTIF, erreurs);
                    }
                    if (erreurs.isEmpty()) {
                        service.changerStatut(agentId, sinistreId, cible, motifSaisi);
                        redirection.addFlashAttribute(Flash.ATTRIBUT,
                                Flash.succes("Statut changé : " + cible.getLibelle() + "."));
                    }
                }
                case "commentaires" -> {
                    String texte = ValidationUtil.texte(contenu, "contenu", LONGUEUR_COMMENTAIRE, erreurs);
                    if (erreurs.isEmpty()) {
                        service.commenter(agentId, sinistreId, texte);
                        redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Commentaire ajouté."));
                    }
                }
                case "indemnisation" -> {
                    BigDecimal valeur = ValidationUtil.decimalPositif(montant, "montant", erreurs);
                    if (valeur != null && valeur.compareTo(FormulaireSinistre.MONTANT_MAX) > 0) {
                        erreurs.put("montant", FormulaireSinistre.MESSAGE_MONTANT_MAX);
                    }
                    if (erreurs.isEmpty()) {
                        service.indemniser(agentId, sinistreId, valeur);
                        redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes("Sinistre indemnisé."));
                    }
                }
                default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
        } catch (RefusSinistreException exception) {
            if (exception.estIntrouvable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            erreurs.put(exception.getChamp(), exception.getMessage());
        }
        if (erreurs.isEmpty()) {
            return "redirect:/sinistres/" + sinistreId;
        }
        try {
            return afficherDetail(model, moi, sinistreId, erreurs);
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Toute autre adresse sous {@code /sinistres}, en lecture comme en écriture : 404, comme la servlet d'origine.
     */
    @RequestMapping(value = "/sinistres/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String afficherDetail(Model model, UtilisateurConnecte moi, Long sinistreId,
                                  Map<String, String> erreurs) {
        Sinistre sinistre = service.trouver(sinistreId);
        model.addAttribute("sinistre", sinistre);
        model.addAttribute("pieces", service.pieces(sinistre.getId()));
        model.addAttribute("commentaires", service.commentaires(sinistre.getId()));
        model.addAttribute("transitions", SinistreService.transitionsManuelles(sinistre.getStatut()));
        model.addAttribute("peutIndemniser", sinistre.getStatut().peutPasserA(StatutSinistre.INDEMNISE));
        model.addAttribute("peutEcrire", UtilisateurConnecte.AGENT.equals(moi.role()));
        model.addAttribute("erreurs", erreurs);
        ClientSinistresController.poserLayout(model, "Sinistre " + sinistre.getNumero());
        return VUE_DETAIL;
    }
}
