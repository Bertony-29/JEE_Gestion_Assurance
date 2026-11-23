package j2e_assurance.controller.sinistre;

import j2e_assurance.dto.sinistre.FormulaireSinistre;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.security.Acces;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.sinistre.ControlePieces;
import j2e_assurance.service.sinistre.PieceRecue;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.util.Flash;
import j2e_assurance.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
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
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sinistres du client connecté, sous {@code /espace-client/sinistres} (ancienne {@code ClientSinistresServlet}) :
 * <ul>
 *   <li>{@code GET /} historique (filtre facultatif {@code statut}) ;</li>
 *   <li>{@code GET|POST /declarer} formulaire de déclaration avec pièces (champ {@code pieces}) ;</li>
 *   <li>{@code GET /{id}} suivi ; {@code POST /{id}/pieces} ajout de pièces ;</li>
 *   <li>{@code GET /pieces/{id}} téléchargement d'une de ses pièces.</li>
 * </ul>
 * Sinistre ou pièce d'un autre client : 404. Les envois de pièces sont lus par {@code request.getParts()}
 * (voir {@link PiecesHttp}) ; le jeton CSRF des formulaires de pièces est aussi dans l'adresse.
 */
@Controller
public class ClientSinistresController {

    static final String VUE_LISTE = "sinistre/client-liste";
    static final String VUE_DECLARER = "sinistre/client-declarer";
    static final String VUE_DETAIL = "sinistre/client-detail";

    private static final String MESSAGE_TAILLE =
            "L'envoi est trop volumineux : chaque pièce fait au plus 5 Mo.";

    private static final String MESSAGE_NON_MULTIPART =
            "Le formulaire doit être envoyé avec ses pièces (encodage multipart/form-data) : rien n'a été enregistré.";

    private final SinistreService service;

    /**
     * @param service règles métier des sinistres
     */
    public ClientSinistresController(SinistreService service) {
        this.service = service;
    }

    /**
     * Historique des sinistres du client.
     *
     * @param moi client connecté
     * @param statut filtre facultatif (inconnu : aucun filtre)
     * @param model modèle de la vue
     * @return la vue de la liste
     */
    @GetMapping({"/espace-client/sinistres", "/espace-client/sinistres/"})
    public String liste(@AuthenticationPrincipal UtilisateurConnecte moi,
                        @RequestParam(required = false) String statut, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        StatutSinistre choisi = lireStatut(statut);
        model.addAttribute("sinistres", service.listerPourClient(moi.id(), choisi));
        model.addAttribute("statuts", StatutSinistre.values());
        model.addAttribute("statutChoisi", choisi == null ? "" : choisi.name());
        poserLayout(model, "Mes sinistres");
        return VUE_LISTE;
    }

    /**
     * Formulaire de déclaration vide.
     *
     * @param moi client connecté
     * @param model modèle de la vue
     * @return la vue du formulaire
     */
    @GetMapping("/espace-client/sinistres/declarer")
    public String formulaire(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        return afficherFormulaire(model, moi.id(), new FormulaireSinistre(null, null, null, null, null),
                new LinkedHashMap<>());
    }

    /**
     * Suivi d'un sinistre du client.
     *
     * @param moi client connecté
     * @param id identifiant reçu dans l'adresse
     * @param model modèle de la vue
     * @return la vue du détail
     */
    @GetMapping("/espace-client/sinistres/{id}")
    public String detail(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id, Model model) {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        try {
            return afficherDetail(model, moi.id(), PiecesHttp.identifiant(id), new LinkedHashMap<>());
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Téléchargement d'une pièce du client.
     *
     * @param moi client connecté
     * @param id identifiant de la pièce reçu dans l'adresse
     * @param response réponse qui reçoit le fichier
     * @throws IOException écriture impossible
     */
    @GetMapping("/espace-client/sinistres/pieces/{id}")
    public void telecharger(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                            HttpServletResponse response) throws IOException {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        try {
            PiecesHttp.envoyer(response, service.trouverPiece(moi.id(), exigerId(PiecesHttp.identifiant(id))),
                    service.getStockage());
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Déclaration d'un sinistre avec ses pièces (envoi {@code multipart/form-data}).
     *
     * @param moi client connecté
     * @param request requête (champs et pièces lus par l'API du conteneur)
     * @param response réponse (400 pour un envoi qui n'est pas multipart)
     * @param model modèle de la vue
     * @param redirection message flash
     * @return redirection vers le suivi, ou le formulaire réaffiché avec ses erreurs
     * @throws IOException lecture des pièces impossible
     * @throws ServletException lecture des pièces impossible
     */
    @PostMapping("/espace-client/sinistres/declarer")
    public String declarer(@AuthenticationPrincipal UtilisateurConnecte moi, HttpServletRequest request,
                           HttpServletResponse response, Model model, RedirectAttributes redirection)
            throws IOException, ServletException {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        Map<String, String> erreurs = new LinkedHashMap<>();
        List<PieceRecue> pieces = List.of();
        if (!PiecesHttp.estMultipart(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            erreurs.put("pieces", MESSAGE_NON_MULTIPART);
        } else {
            try {
                pieces = PiecesHttp.lire(request);
            } catch (IllegalStateException exception) {
                erreurs.put("pieces", MESSAGE_TAILLE);
            }
        }
        FormulaireSinistre form = lireFormulaire(request);
        erreurs.putAll(form.valider());
        if (!erreurs.containsKey("pieces")) {
            String erreurPieces = ControlePieces.verifierLot(pieces, 0);
            if (erreurPieces != null) {
                erreurs.put("pieces", erreurPieces);
            }
        }
        if (erreurs.isEmpty()) {
            try {
                Sinistre sinistre = service.declarer(moi.id(), form, pieces);
                redirection.addFlashAttribute(Flash.ATTRIBUT,
                        Flash.succes("Sinistre " + sinistre.getNumero() + " déclaré."));
                return "redirect:/espace-client/sinistres/" + sinistre.getId();
            } catch (RefusSinistreException exception) {
                erreurs.put(exception.getChamp(), exception.getMessage());
            }
        }
        if (!pieces.isEmpty() && !erreurs.containsKey("pieces")) {
            erreurs.put("pieces", "Rien n'a été enregistré : choisissez à nouveau vos pièces.");
        }
        return afficherFormulaire(model, moi.id(), form, erreurs);
    }

    /**
     * Ajout de pièces à un sinistre du client (envoi {@code multipart/form-data}).
     *
     * @param moi client connecté
     * @param id identifiant du sinistre reçu dans l'adresse
     * @param request requête (pièces lues par l'API du conteneur)
     * @param response réponse (400 pour un envoi qui n'est pas multipart)
     * @param model modèle de la vue
     * @param redirection message flash
     * @return redirection vers le suivi, ou le suivi réaffiché avec l'erreur
     * @throws IOException lecture des pièces impossible
     * @throws ServletException lecture des pièces impossible
     */
    @PostMapping("/espace-client/sinistres/{id}/pieces")
    public String ajouterPieces(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable String id,
                                HttpServletRequest request, HttpServletResponse response, Model model,
                                RedirectAttributes redirection) throws IOException, ServletException {
        Acces.exiger(moi, UtilisateurConnecte.CLIENT);
        Long sinistreId = PiecesHttp.identifiant(id);
        if (sinistreId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Map<String, String> erreurs = new LinkedHashMap<>();
        try {
            if (!PiecesHttp.estMultipart(request)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                erreurs.put("pieces", MESSAGE_NON_MULTIPART);
                return afficherDetail(model, moi.id(), sinistreId, erreurs);
            }
            List<PieceRecue> pieces = PiecesHttp.lire(request);
            service.ajouterPieces(moi.id(), sinistreId, pieces);
            redirection.addFlashAttribute(Flash.ATTRIBUT, Flash.succes(pieces.size() == 1
                    ? "Pièce ajoutée." : pieces.size() + " pièces ajoutées."));
            return "redirect:/espace-client/sinistres/" + sinistreId;
        } catch (IllegalStateException exception) {
            erreurs.put("pieces", MESSAGE_TAILLE);
        } catch (RefusSinistreException exception) {
            if (exception.estIntrouvable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            erreurs.put(exception.getChamp(), exception.getMessage());
        }
        try {
            return afficherDetail(model, moi.id(), sinistreId, erreurs);
        } catch (RefusSinistreException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Toute autre adresse sous {@code /espace-client/sinistres}, en lecture comme en écriture : 404,
     * comme la servlet d'origine.
     */
    @RequestMapping(value = "/espace-client/sinistres/**", method = {RequestMethod.GET, RequestMethod.POST})
    public void inconnue() {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String afficherFormulaire(Model model, Long clientId, FormulaireSinistre form,
                                      Map<String, String> erreurs) {
        model.addAttribute("contrats", service.contratsDeclarables(clientId));
        Map<String, String> types = new LinkedHashMap<>();
        for (String code : FormulaireSinistre.TYPES) {
            types.put(code, Sinistre.libelleType(code));
        }
        model.addAttribute("types", types);
        model.addAttribute("form", form);
        model.addAttribute("erreurs", erreurs);
        model.addAttribute("maxPieces", ControlePieces.MAX_PIECES);
        model.addAttribute("aujourdhui", LocalDate.now().toString());
        poserLayout(model, "Déclarer un sinistre");
        return VUE_DECLARER;
    }

    private String afficherDetail(Model model, Long clientId, Long sinistreId, Map<String, String> erreurs) {
        Sinistre sinistre = service.trouverPourClient(clientId, exigerId(sinistreId));
        model.addAttribute("sinistre", sinistre);
        model.addAttribute("pieces", service.pieces(sinistre.getId()));
        model.addAttribute("commentaires", service.commentaires(sinistre.getId()));
        model.addAttribute("peutAjouterPieces", SinistreService.accepteDesPieces(sinistre.getStatut()));
        model.addAttribute("maxPieces", ControlePieces.MAX_PIECES);
        model.addAttribute("erreurs", erreurs);
        poserLayout(model, "Sinistre " + sinistre.getNumero());
        return VUE_DETAIL;
    }

    private static FormulaireSinistre lireFormulaire(HttpServletRequest request) {
        try {
            return new FormulaireSinistre(request.getParameter("contratId"), request.getParameter("dateSinistre"),
                    request.getParameter("typeSinistre"), request.getParameter("description"),
                    request.getParameter("montantEstime"));
        } catch (IllegalStateException exception) {
            return new FormulaireSinistre(null, null, null, null, null);
        }
    }

    /**
     * Lit le filtre {@code statut} ; absent ou inconnu : aucun filtre.
     *
     * @param valeur paramètre reçu
     * @return le statut, ou null
     */
    static StatutSinistre lireStatut(String valeur) {
        if (ValidationUtil.estVide(valeur)) {
            return null;
        }
        return ValidationUtil.enumeration(StatutSinistre.class, valeur, "statut", new HashMap<>());
    }

    /**
     * Pose le titre et l'entrée de menu des pages de sinistres.
     *
     * @param model modèle de la vue
     * @param titre titre de la page
     */
    static void poserLayout(Model model, String titre) {
        model.addAttribute("pageTitle", titre);
        model.addAttribute("activePage", "sinistres");
    }

    private static Long exigerId(Long id) {
        if (id == null) {
            throw RefusSinistreException.introuvable();
        }
        return id;
    }
}
