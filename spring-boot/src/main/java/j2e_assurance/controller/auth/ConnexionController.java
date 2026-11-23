package j2e_assurance.controller.auth;

import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Connexion : affiche le formulaire (GET), authentifie l'utilisateur (POST), range l'utilisateur dans la session
 * ({@link Connexions#connecter}) et redirige vers l'accueil de son rôle ({@code /admin}, {@code /agent} ou
 * {@code /espace-client}). Remplace {@code ConnexionServlet}.
 */
@Controller
public class ConnexionController {

    private static final String VUE = "auth/connexion";

    /** Message unique d'échec : ne révèle ni l'existence du compte ni son état. */
    static final String MESSAGE_ECHEC = "Identifiants incorrects.";

    private final AuthService auth;
    private final Connexions connexions;

    /**
     * @param auth       authentification
     * @param connexions ouverture de la session
     */
    public ConnexionController(AuthService auth, Connexions connexions) {
        this.auth = auth;
        this.connexions = connexions;
    }

    /**
     * Message d'un compte au mot de passe juste dont le rôle n'a pas d'espace (rôle créé par l'administrateur).
     * Il n'est affiché qu'après une authentification réussie : il ne révèle rien à un inconnu.
     *
     * @param role libellé du rôle du compte
     * @return le message à afficher
     */
    static String messageRoleSansEspace(String role) {
        return "Votre compte porte le rôle « " + role + " », qui n'a pas encore d'espace dans l'application. "
                + "Contactez un administrateur.";
    }

    /**
     * Affiche le formulaire de connexion ; un utilisateur déjà connecté part vers son accueil.
     *
     * @param moi   utilisateur connecté, ou {@code null}
     * @param model modèle de la vue
     * @return la vue ou la redirection
     */
    @GetMapping("/connexion")
    public String afficher(@AuthenticationPrincipal UtilisateurConnecte moi, Model model) {
        if (moi != null) {
            return "redirect:" + UtilisateurConnecte.accueil(moi.role());
        }
        return vue(model);
    }

    /**
     * Authentifie l'utilisateur puis redirige selon son rôle ; en cas d'échec (email inconnu, mot de passe faux,
     * compte désactivé), réaffiche le formulaire avec un message unique ; un compte authentifié dont le rôle n'a
     * pas d'espace reçoit un message distinct.
     *
     * @param email      adresse saisie
     * @param motDePasse mot de passe saisi
     * @param request    requête (nouvel identifiant de session)
     * @param response   réponse en cours
     * @param model      modèle de la vue
     * @return la redirection vers l'accueil du rôle, ou la vue avec le message
     */
    @PostMapping("/connexion")
    public String connecter(@RequestParam(required = false) String email,
                            @RequestParam(required = false) String motDePasse,
                            HttpServletRequest request, HttpServletResponse response, Model model) {
        try {
            Utilisateur utilisateur = auth.authentifier(email, motDePasse);
            String role = utilisateur.getRole().getLibelle();
            if (!UtilisateurConnecte.ROLES_CONNUS.contains(role)) {
                model.addAttribute("erreur", messageRoleSansEspace(role));
                model.addAttribute("email", email);
                return vue(model);
            }
            connexions.connecter(request, response, new UtilisateurConnecte(utilisateur.getId(), role,
                    utilisateur.getPrenom(), utilisateur.getNom()));
            return "redirect:" + UtilisateurConnecte.accueil(role);
        } catch (AuthentificationException | IllegalArgumentException e) {
            model.addAttribute("erreur", MESSAGE_ECHEC);
            model.addAttribute("email", email);
            return vue(model);
        }
    }

    private static String vue(Model model) {
        model.addAttribute("pageTitle", "Connexion");
        model.addAttribute("activePage", "connexion");
        return VUE;
    }
}
