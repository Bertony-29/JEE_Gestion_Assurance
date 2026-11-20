package j2e_assurance.servlet.contrat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import j2e_assurance.dto.contrat.ContratForm;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.service.contrat.ContratIntrouvableException;
import j2e_assurance.service.contrat.ContratService;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.SessionUtil;
import j2e_assurance.util.ValidationUtil;

import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Gestion des contrats côté agence ({@code /contrats/*}). L'agent consulte, crée, modifie,
 * change le statut, renouvelle et gère les garanties ; l'administrateur consulte seulement
 * (toute écriture : 403). Adresses :
 * GET {@code /contrats} (filtres {@code q}, {@code statut}, {@code typeId}, {@code clientId}),
 * GET et POST {@code /contrats/nouveau}, GET {@code /contrats/{id}},
 * GET et POST {@code /contrats/{id}/modifier} et {@code /contrats/{id}/renouveler},
 * POST {@code /contrats/{id}/activer|suspendre|reprendre|resilier|expirer},
 * POST {@code /contrats/{id}/garanties/ajouter|retirer} (paramètre {@code garantieId}).
 */
@WebServlet(urlPatterns = {"/contrats", "/contrats/*"})
public class ContratServlet extends HttpServlet {

    static final String VUE_LISTE = "/WEB-INF/views/contrat/liste.jsp";
    static final String VUE_DETAIL = "/WEB-INF/views/contrat/detail.jsp";
    static final String VUE_FORMULAIRE = "/WEB-INF/views/contrat/formulaire.jsp";
    static final String VUE_RENOUVELLEMENT = "/WEB-INF/views/contrat/renouvellement.jsp";

    private static final Set<String> ACTIONS_STATUT = Set.of("activer", "suspendre", "reprendre", "resilier", "expirer");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT, SessionUtil.ADMIN)) {
            return;
        }
        String[] segments = segments(req);
        try (EntityManager em = JPAUtil.getEntityManager()) {
            ContratService service = new ContratService(em);
            if (segments.length == 0) {
                afficherListe(req, resp, service);
            } else if (segments.length == 1 && "nouveau".equals(segments[0])) {
                if (SessionUtil.exiger(req, resp, SessionUtil.AGENT)) {
                    afficherFormulaire(req, resp, service, null, new ContratForm(
                            req.getParameter("clientId"), null, null, null, null, null), new LinkedHashMap<>());
                }
            } else {
                Long id = ValidationUtil.identifiantOuNull(segments[0]);
                Contrat contrat = id == null ? null : service.detail(id).orElse(null);
                if (contrat == null || segments.length > 2) {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                } else if (segments.length == 1) {
                    afficherDetail(req, resp, service, contrat);
                } else if ("modifier".equals(segments[1])) {
                    if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT)) {
                        return;
                    }
                    if (contrat.isModifiable()) {
                        afficherFormulaire(req, resp, service, contrat, formulaireDepuis(contrat), new LinkedHashMap<>());
                    } else {
                        SessionUtil.flash(req, SessionUtil.ERREUR, "Seul un contrat en attente peut être modifié.");
                        redirigerDetail(req, resp, contrat.getId());
                    }
                } else if ("renouveler".equals(segments[1])) {
                    if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT)) {
                        return;
                    }
                    if (contrat.getStatut() == StatutContrat.ACTIF || contrat.getStatut() == StatutContrat.EXPIRE) {
                        afficherRenouvellement(req, resp, contrat, formulaireRenouvellement(contrat), new LinkedHashMap<>());
                    } else {
                        SessionUtil.flash(req, SessionUtil.ERREUR, "Seul un contrat actif ou expiré peut être renouvelé.");
                        redirigerDetail(req, resp, contrat.getId());
                    }
                } else {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                }
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!SessionUtil.exiger(req, resp, SessionUtil.AGENT)) {
            return;
        }
        String[] segments = segments(req);
        try (EntityManager em = JPAUtil.getEntityManager()) {
            ContratService service = new ContratService(em);
            if (segments.length == 1 && "nouveau".equals(segments[0])) {
                creer(req, resp, service);
                return;
            }
            Long id = segments.length >= 2 ? ValidationUtil.identifiantOuNull(segments[0]) : null;
            if (id == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String action = segments[1];
            if (segments.length == 2 && "modifier".equals(action)) {
                modifier(req, resp, service, id);
            } else if (segments.length == 2 && "renouveler".equals(action)) {
                renouveler(req, resp, service, id);
            } else if (segments.length == 2 && ACTIONS_STATUT.contains(action)) {
                changerStatut(req, resp, service, id, action);
            } else if (segments.length == 3 && "garanties".equals(action)
                    && ("ajouter".equals(segments[2]) || "retirer".equals(segments[2]))) {
                changerGarantie(req, resp, service, id, "ajouter".equals(segments[2]));
            } else {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (ContratIntrouvableException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    // ----- Lectures -----

    private void afficherListe(HttpServletRequest req, HttpServletResponse resp, ContratService service)
            throws ServletException, IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        String q = ValidationUtil.texteFacultatif(req.getParameter("q"), "q", 100, erreurs);
        StatutContrat statut = ValidationUtil.estVide(req.getParameter("statut")) ? null
                : ValidationUtil.enumeration(StatutContrat.class, req.getParameter("statut"), "statut", erreurs);
        Long typeId = filtreIdentifiant(req, "typeId", erreurs);
        Long clientId = filtreIdentifiant(req, "clientId", erreurs);

        req.setAttribute("contrats", service.rechercher(q, statut, typeId, clientId));
        req.setAttribute("q", req.getParameter("q"));
        req.setAttribute("statutChoisi", statut == null ? "" : statut.name());
        req.setAttribute("typeIdChoisi", typeId);
        req.setAttribute("clientIdChoisi", clientId);
        req.setAttribute("statuts", StatutContrat.values());
        req.setAttribute("types", service.tousLesTypes());
        req.setAttribute("erreurs", erreurs);
        req.setAttribute("peutEcrire", SessionUtil.AGENT.equals(SessionUtil.role(req)));
        afficher(req, resp, VUE_LISTE, "Contrats");
    }

    private void afficherDetail(HttpServletRequest req, HttpServletResponse resp, ContratService service,
                                Contrat contrat) throws ServletException, IOException {
        Contrat renouvellement = service.renouvellementDe(contrat.getId()).orElse(null);
        StatutContrat statut = contrat.getStatut();
        req.setAttribute("contrat", contrat);
        req.setAttribute("garantiesDisponibles", service.garantiesDisponibles(contrat));
        req.setAttribute("renouvellement", renouvellement);
        req.setAttribute("peutEcrire", SessionUtil.AGENT.equals(SessionUtil.role(req)));
        req.setAttribute("peutExpirer", statut == StatutContrat.ACTIF && contrat.getDateFin().isBefore(LocalDate.now()));
        req.setAttribute("peutRenouveler", renouvellement == null
                && (statut == StatutContrat.ACTIF || statut == StatutContrat.EXPIRE));
        afficher(req, resp, VUE_DETAIL, "Contrat " + contrat.getNumero());
    }

    private void afficherFormulaire(HttpServletRequest req, HttpServletResponse resp, ContratService service,
                                    Contrat contrat, ContratForm form, Map<String, String> erreurs)
            throws ServletException, IOException {
        req.setAttribute("mode", contrat == null ? "creation" : "modification");
        req.setAttribute("contrat", contrat);
        req.setAttribute("form", form);
        req.setAttribute("erreurs", erreurs);
        if (contrat == null) {
            req.setAttribute("clients", service.clientsActifs());
            req.setAttribute("types", service.typesActifs());
        }
        afficher(req, resp, VUE_FORMULAIRE, contrat == null ? "Nouveau contrat" : "Modifier le contrat " + contrat.getNumero());
    }

    private void afficherRenouvellement(HttpServletRequest req, HttpServletResponse resp, Contrat contrat,
                                        ContratForm form, Map<String, String> erreurs)
            throws ServletException, IOException {
        req.setAttribute("contrat", contrat);
        req.setAttribute("form", form);
        req.setAttribute("erreurs", erreurs);
        afficher(req, resp, VUE_RENOUVELLEMENT, "Renouveler le contrat " + contrat.getNumero());
    }

    // ----- Écritures -----

    private void creer(HttpServletRequest req, HttpServletResponse resp, ContratService service)
            throws ServletException, IOException {
        ContratForm form = lireFormulaire(req);
        Map<String, String> erreurs = form.validerCreation();
        if (erreurs.isEmpty()) {
            try {
                Contrat contrat = service.creer(form.getClientIdValeur(), form.getTypeIdValeur(),
                        form.getDateDebutValeur(), form.getDateFinValeur(), form.getPrimeValeur(),
                        form.getGarantieIdsValeur());
                SessionUtil.flash(req, SessionUtil.SUCCES, "Contrat " + contrat.getNumero() + " créé (en attente).");
                redirigerDetail(req, resp, contrat.getId());
                return;
            } catch (IllegalArgumentException | IllegalStateException e) {
                erreurs.put("global", e.getMessage());
            }
        }
        afficherFormulaire(req, resp, service, null, form, erreurs);
    }

    private void modifier(HttpServletRequest req, HttpServletResponse resp, ContratService service, Long id)
            throws ServletException, IOException {
        ContratForm form = lireFormulaire(req);
        Map<String, String> erreurs = form.validerPeriodeEtPrime();
        if (erreurs.isEmpty()) {
            try {
                service.modifier(id, lireVersion(req), form.getDateDebutValeur(), form.getDateFinValeur(),
                        form.getPrimeValeur());
                SessionUtil.flash(req, SessionUtil.SUCCES, "Contrat modifié.");
                redirigerDetail(req, resp, id);
                return;
            } catch (IllegalArgumentException | IllegalStateException | OptimisticLockException e) {
                erreurs.put("global", e.getMessage());
            }
        }
        Contrat contrat = service.detail(id).orElseThrow(() -> new ContratIntrouvableException(id));
        afficherFormulaire(req, resp, service, contrat, form, erreurs);
    }

    private void renouveler(HttpServletRequest req, HttpServletResponse resp, ContratService service, Long id)
            throws ServletException, IOException {
        ContratForm form = lireFormulaire(req);
        Map<String, String> erreurs = form.validerPeriodeEtPrime();
        if (erreurs.isEmpty()) {
            try {
                Contrat nouveau = service.renouveler(id, lireVersion(req), form.getDateDebutValeur(),
                        form.getDateFinValeur(), form.getPrimeValeur());
                SessionUtil.flash(req, SessionUtil.SUCCES,
                        "Contrat renouvelé : nouveau contrat " + nouveau.getNumero() + " (en attente).");
                redirigerDetail(req, resp, nouveau.getId());
                return;
            } catch (IllegalArgumentException | IllegalStateException | OptimisticLockException e) {
                erreurs.put("global", e.getMessage());
            }
        }
        Contrat contrat = service.detail(id).orElseThrow(() -> new ContratIntrouvableException(id));
        afficherRenouvellement(req, resp, contrat, form, erreurs);
    }

    private void changerStatut(HttpServletRequest req, HttpServletResponse resp, ContratService service,
                               Long id, String action) throws IOException {
        Long version = lireVersion(req);
        try {
            String message = switch (action) {
                case "activer" -> {
                    Contrat active = service.activer(id, version);
                    int nb = Paiement.nombreMensualites(active.getDateDebut(), active.getDateFin());
                    yield "Contrat activé : échéancier de " + nb + (nb > 1 ? " mensualités" : " mensualité")
                            + " créé.";
                }
                case "suspendre" -> {
                    service.suspendre(id, version);
                    yield "Contrat suspendu.";
                }
                case "reprendre" -> {
                    service.reprendre(id, version);
                    yield "Contrat repris : il est de nouveau actif.";
                }
                case "resilier" -> {
                    service.resilier(id, version);
                    yield "Contrat résilié : les échéances non payées sont annulées"
                            + " (aucune pour un contrat encore en attente).";
                }
                default -> {
                    service.expirer(id, version, LocalDate.now());
                    yield "Contrat expiré.";
                }
            };
            SessionUtil.flash(req, SessionUtil.SUCCES, message);
        } catch (IllegalArgumentException | IllegalStateException | OptimisticLockException e) {
            SessionUtil.flash(req, SessionUtil.ERREUR, e.getMessage());
        }
        redirigerDetail(req, resp, id);
    }

    private void changerGarantie(HttpServletRequest req, HttpServletResponse resp, ContratService service,
                                 Long id, boolean ajout) throws IOException {
        Map<String, String> erreurs = new LinkedHashMap<>();
        Long garantieId = ValidationUtil.identifiant(req.getParameter("garantieId"), "garantieId", erreurs);
        if (garantieId == null) {
            SessionUtil.flash(req, SessionUtil.ERREUR, "Choisissez une garantie.");
        } else {
            try {
                if (ajout) {
                    service.ajouterGarantie(id, lireVersion(req), garantieId);
                    SessionUtil.flash(req, SessionUtil.SUCCES, "Garantie ajoutée au contrat.");
                } else {
                    service.retirerGarantie(id, lireVersion(req), garantieId);
                    SessionUtil.flash(req, SessionUtil.SUCCES, "Garantie retirée du contrat.");
                }
            } catch (IllegalArgumentException | IllegalStateException | OptimisticLockException e) {
                SessionUtil.flash(req, SessionUtil.ERREUR, e.getMessage());
            }
        }
        redirigerDetail(req, resp, id);
    }

    // ----- Outils -----

    private static ContratForm lireFormulaire(HttpServletRequest req) {
        return new ContratForm(req.getParameter("clientId"), req.getParameter("typeId"),
                req.getParameter("dateDebut"), req.getParameter("dateFin"), req.getParameter("prime"),
                req.getParameterValues("garantieIds"));
    }

    private static ContratForm formulaireDepuis(Contrat contrat) {
        return new ContratForm(String.valueOf(contrat.getClient().getId()), String.valueOf(contrat.getTypeAssuranceId()),
                contrat.getDateDebut().toString(), contrat.getDateFin().toString(),
                contrat.getPrime().toPlainString(), null);
    }

    private static ContratForm formulaireRenouvellement(Contrat contrat) {
        LocalDate debut = contrat.getDateFin().plusDays(1);
        return new ContratForm(null, null, debut.toString(), debut.plusYears(1).minusDays(1).toString(),
                contrat.getPrime().toPlainString(), null);
    }

    /** Version cachée du formulaire ; absente ou illisible : pas de contrôle (le verrou JPA reste actif). */
    private static Long lireVersion(HttpServletRequest req) {
        String valeur = req.getParameter("version");
        if (ValidationUtil.estVide(valeur)) {
            return null;
        }
        try {
            return Long.valueOf(valeur.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long filtreIdentifiant(HttpServletRequest req, String champ, Map<String, String> erreurs) {
        String valeur = req.getParameter(champ);
        return ValidationUtil.estVide(valeur) ? null : ValidationUtil.identifiant(valeur, champ, erreurs);
    }

    private static String[] segments(HttpServletRequest req) {
        String chemin = req.getPathInfo();
        if (chemin == null || chemin.isBlank() || "/".equals(chemin)) {
            return new String[0];
        }
        String propre = chemin.startsWith("/") ? chemin.substring(1) : chemin;
        if (propre.endsWith("/")) {
            propre = propre.substring(0, propre.length() - 1);
        }
        return propre.split("/");
    }

    private static void redirigerDetail(HttpServletRequest req, HttpServletResponse resp, Long id) throws IOException {
        resp.sendRedirect(req.getContextPath() + "/contrats/" + id);
    }

    private static void afficher(HttpServletRequest req, HttpServletResponse resp, String vue, String titre)
            throws ServletException, IOException {
        req.setAttribute("pageTitle", titre);
        req.setAttribute("activePage", "contrats");
        req.getRequestDispatcher(vue).forward(req, resp);
    }
}
