package j2e_assurance.servlet.contrat;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import j2e_assurance.dto.contrat.ContratForm;
import j2e_assurance.dto.contrat.ContratVue;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.service.contrat.demo.ContratDemoService;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Contrôleur MVC du parcours contrats, utilisable sans la base de données. */
@WebServlet(urlPatterns = {"/contrats/*", "/espace-client/contrats/*"})
public class ContratServlet extends HttpServlet {
    private static final String CLIENT_DEMO = "Ryan Martin";
    private static final String CSRF_SESSION = "csrfContrats";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private ContratDemoService service;

    @Override
    public void init() {
        service = ContratDemoService.getInstance();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        preparerContexteCommun(request);
        String chemin = chemin(request);
        try {
            if ("/".equals(chemin)) {
                afficherListe(request, response);
            } else if ("/nouveau".equals(chemin)) {
                if (!exigerVueAgent(request, response)) return;
                afficherFormulaireCreation(request, response);
            } else {
                traiterRouteDetailGet(chemin, request, response);
            }
        } catch (IllegalArgumentException exception) {
            envoyerErreur404(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (estVueClient(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!jetonCsrfValide(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "La session du formulaire a expiré. Rechargez la page.");
            return;
        }

        preparerContexteCommun(request);
        String chemin = chemin(request);
        try {
            if ("/nouveau".equals(chemin)) {
                creer(request, response);
                return;
            }
            traiterRoutePost(chemin, request, response);
        } catch (IllegalArgumentException exception) {
            envoyerErreur404(response);
        }
    }

    private void afficherListe(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String recherche = valeur(request.getParameter("q"));
        StatutContrat statut = lireStatut(request.getParameter("statut"));
        List<ContratVue> contrats = service.rechercher(recherche, statut);
        if (estVueClient(request)) {
            contrats = contrats.stream()
                    .filter(c -> CLIENT_DEMO.equals(c.getClientNom()))
                    .toList();
        }

        List<ContratVue> tous = service.rechercher("", null);
        if (estVueClient(request)) {
            tous = tous.stream().filter(c -> CLIENT_DEMO.equals(c.getClientNom())).toList();
        }
        request.setAttribute("contrats", contrats);
        request.setAttribute("recherche", recherche);
        request.setAttribute("statutFiltre", statut == null ? "" : statut.name());
        request.setAttribute("nombreActifs", tous.stream()
                .filter(c -> c.getStatut() == StatutContrat.ACTIF).count());
        request.setAttribute("nombreEnAttente", tous.stream()
                .filter(c -> c.getStatut() == StatutContrat.EN_ATTENTE).count());
        request.setAttribute("nombreTotal", tous.size());
        forward(request, response, "/WEB-INF/views/contrat/liste.jsp");
    }

    private void traiterRouteDetailGet(String chemin, HttpServletRequest request,
                                       HttpServletResponse response)
            throws ServletException, IOException {
        String[] segments = segments(chemin);
        Long id = lireId(segments[0]);
        ContratVue contrat = exigerContratAutorise(id, request);

        if (segments.length == 1) {
            request.setAttribute("contrat", contrat);
            forward(request, response, "/WEB-INF/views/contrat/detail.jsp");
        } else if (segments.length == 2 && "modifier".equals(segments[1])) {
            if (!exigerVueAgent(request, response)) return;
            if (!contrat.isModifiable()) {
                redirigerDetail(request, response, id, null,
                        "Seul un contrat en attente peut être modifié.");
                return;
            }
            request.setAttribute("contrat", contrat);
            request.setAttribute("form", depuisContrat(contrat));
            request.setAttribute("modeFormulaire", "modifier");
            forward(request, response, "/WEB-INF/views/contrat/formulaire.jsp");
        } else if (segments.length == 2 && "renouveler".equals(segments[1])) {
            if (!exigerVueAgent(request, response)) return;
            if (!contrat.isRenouvelable()) {
                redirigerDetail(request, response, id, null,
                        "Ce contrat ne peut pas être renouvelé dans son état actuel.");
                return;
            }
            request.setAttribute("contrat", contrat);
            request.setAttribute("form", formulaireRenouvellement(contrat));
            forward(request, response, "/WEB-INF/views/contrat/renouvellement.jsp");
        } else {
            envoyerErreur404(response);
        }
    }

    private void afficherFormulaireCreation(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (request.getAttribute("form") == null) {
            request.setAttribute("form", new ContratForm("", "", "",
                    LocalDate.now().toString(), LocalDate.now().plusYears(1).toString(),
                    "", ""));
        }
        request.setAttribute("modeFormulaire", "creer");
        forward(request, response, "/WEB-INF/views/contrat/formulaire.jsp");
    }

    private void creer(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ContratForm form = lireFormulaire(request);
        Map<String, String> erreurs = form.valider();
        if (!erreurs.isEmpty()) {
            request.setAttribute("form", form);
            request.setAttribute("erreurs", erreurs);
            afficherFormulaireCreation(request, response);
            return;
        }
        try {
            ContratVue cree = service.creer(form);
            redirigerDetail(request, response, cree.getId(), "Contrat créé avec succès.", null);
        } catch (IllegalArgumentException exception) {
            request.setAttribute("form", form);
            request.setAttribute("erreurGlobale", exception.getMessage());
            afficherFormulaireCreation(request, response);
        }
    }

    private void traiterRoutePost(String chemin, HttpServletRequest request,
                                  HttpServletResponse response)
            throws ServletException, IOException {
        String[] segments = segments(chemin);
        if (segments.length != 2) {
            envoyerErreur404(response);
            return;
        }
        Long id = lireId(segments[0]);
        service.trouver(id).orElseThrow(() -> new IllegalArgumentException("Contrat introuvable"));
        switch (segments[1]) {
            case "modifier" -> modifier(id, request, response);
            case "statut" -> changerStatut(id, request, response);
            case "renouveler" -> renouveler(id, request, response);
            default -> envoyerErreur404(response);
        }
    }

    private void modifier(Long id, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ContratForm form = lireFormulaire(request);
        Map<String, String> erreurs = form.valider();
        if (!erreurs.isEmpty()) {
            request.setAttribute("contrat", service.trouver(id).orElseThrow());
            request.setAttribute("form", form);
            request.setAttribute("erreurs", erreurs);
            request.setAttribute("modeFormulaire", "modifier");
            forward(request, response, "/WEB-INF/views/contrat/formulaire.jsp");
            return;
        }
        try {
            service.modifier(id, form);
            redirigerDetail(request, response, id, "Contrat modifié avec succès.", null);
        } catch (IllegalStateException | IllegalArgumentException exception) {
            redirigerDetail(request, response, id, null, exception.getMessage());
        }
    }

    private void changerStatut(Long id, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        StatutContrat destination = switch (valeur(request.getParameter("action"))) {
            case "activer" -> StatutContrat.ACTIF;
            case "suspendre" -> StatutContrat.SUSPENDU;
            case "resilier" -> StatutContrat.RESILIE;
            case "expirer" -> StatutContrat.EXPIRE;
            default -> throw new IllegalArgumentException("Action inconnue");
        };
        try {
            service.changerStatut(id, destination);
            redirigerDetail(request, response, id, "Statut mis à jour.", null);
        } catch (IllegalStateException exception) {
            redirigerDetail(request, response, id, null, exception.getMessage());
        }
    }

    private void renouveler(Long id, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ContratVue precedent = service.trouver(id).orElseThrow();
        ContratForm form = new ContratForm(request.getParameter("numero"),
                precedent.getClientNom(), precedent.getTypeAssurance(),
                request.getParameter("dateDebut"), request.getParameter("dateFin"),
                request.getParameter("prime"), precedent.getGarantiesTexte());
        Map<String, String> erreurs = form.valider();
        if (!erreurs.isEmpty()) {
            request.setAttribute("contrat", precedent);
            request.setAttribute("form", form);
            request.setAttribute("erreurs", erreurs);
            forward(request, response, "/WEB-INF/views/contrat/renouvellement.jsp");
            return;
        }
        try {
            ContratVue nouveau = service.renouveler(id, form);
            redirigerDetail(request, response, nouveau.getId(),
                    "Renouvellement créé. Il est en attente d'activation.", null);
        } catch (IllegalStateException | IllegalArgumentException exception) {
            request.setAttribute("contrat", precedent);
            request.setAttribute("form", form);
            request.setAttribute("erreurGlobale", exception.getMessage());
            forward(request, response, "/WEB-INF/views/contrat/renouvellement.jsp");
        }
    }

    private ContratVue exigerContratAutorise(Long id, HttpServletRequest request) {
        ContratVue contrat = service.trouver(id)
                .orElseThrow(() -> new IllegalArgumentException("Contrat introuvable"));
        if (estVueClient(request) && !CLIENT_DEMO.equals(contrat.getClientNom())) {
            throw new IllegalArgumentException("Contrat introuvable");
        }
        return contrat;
    }

    private void preparerContexteCommun(HttpServletRequest request) {
        request.setAttribute("pageTitle", "Gestion des contrats");
        request.setAttribute("activePage", "contrats");
        request.setAttribute("vueClient", estVueClient(request));
        request.setAttribute("roleUtilisateur", estVueClient(request) ? "CLIENT" : "AGENT");
        request.setAttribute("prenomClient", estVueClient(request) ? "Ryan" : "Agent");
        request.setAttribute("csrfToken", obtenirJetonCsrf(request.getSession()));
    }

    private static ContratForm lireFormulaire(HttpServletRequest request) {
        return new ContratForm(request.getParameter("numero"), request.getParameter("clientNom"),
                request.getParameter("typeAssurance"), request.getParameter("dateDebut"),
                request.getParameter("dateFin"), request.getParameter("prime"),
                request.getParameter("garanties"));
    }

    private static ContratForm depuisContrat(ContratVue contrat) {
        return new ContratForm(contrat.getNumero(), contrat.getClientNom(),
                contrat.getTypeAssurance(), contrat.getDateDebut().toString(),
                contrat.getDateFin().toString(), contrat.getPrime().toPlainString(),
                contrat.getGarantiesTexte());
    }

    private static ContratForm formulaireRenouvellement(ContratVue contrat) {
        LocalDate debut = contrat.getDateFin().plusDays(1);
        return new ContratForm(contrat.getNumero() + "-R", contrat.getClientNom(),
                contrat.getTypeAssurance(), debut.toString(), debut.plusYears(1).minusDays(1).toString(),
                contrat.getPrime().toPlainString(), contrat.getGarantiesTexte());
    }

    private static String[] segments(String chemin) {
        String propre = chemin.startsWith("/") ? chemin.substring(1) : chemin;
        if (propre.isBlank()) return new String[0];
        return propre.split("/");
    }

    private static Long lireId(String valeur) {
        try {
            long id = Long.parseLong(valeur);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Identifiant invalide");
        }
    }

    private static StatutContrat lireStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) return null;
        try {
            return StatutContrat.valueOf(valeur);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String chemin(HttpServletRequest request) {
        String pathInfo = request.getPathInfo();
        return pathInfo == null || pathInfo.isBlank() ? "/" : pathInfo;
    }

    private static boolean estVueClient(HttpServletRequest request) {
        return request.getServletPath().startsWith("/espace-client/");
    }

    private static boolean exigerVueAgent(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (estVueClient(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    private static String obtenirJetonCsrf(HttpSession session) {
        Object existant = session.getAttribute(CSRF_SESSION);
        if (existant instanceof String token) return token;
        byte[] aleatoire = new byte[32];
        SECURE_RANDOM.nextBytes(aleatoire);
        String token = HexFormat.of().formatHex(aleatoire);
        session.setAttribute(CSRF_SESSION, token);
        return token;
    }

    private static boolean jetonCsrfValide(HttpServletRequest request) {
        Object attendu = request.getSession(false) == null ? null
                : request.getSession(false).getAttribute(CSRF_SESSION);
        String fourni = request.getParameter("csrfToken");
        if (!(attendu instanceof String token) || fourni == null) return false;
        return MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                fourni.getBytes(StandardCharsets.UTF_8));
    }

    private static void redirigerDetail(HttpServletRequest request, HttpServletResponse response,
                                        Long id, String succes, String erreur) throws IOException {
        String base = request.getContextPath() + request.getServletPath() + "/" + id;
        String message = succes != null ? "succes=" + encoder(succes)
                : erreur != null ? "erreur=" + encoder(erreur) : "";
        response.sendRedirect(base + (message.isBlank() ? "" : "?" + message));
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }

    private static String valeur(String valeur) { return valeur == null ? "" : valeur.trim(); }

    private static void forward(HttpServletRequest request, HttpServletResponse response, String vue)
            throws ServletException, IOException {
        request.getRequestDispatcher(vue).forward(request, response);
    }

    private static void envoyerErreur404(HttpServletResponse response) throws IOException {
        if (!response.isCommitted()) response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
}
