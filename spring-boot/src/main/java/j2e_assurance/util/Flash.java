package j2e_assurance.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.Serializable;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/**
 * Message affiché une fois, en haut de la page suivante (après une redirection).
 *
 * <p>Dans un contrôleur : {@code redirectAttributes.addFlashAttribute("flash", Flash.succes("..."))}. Le gabarit
 * commun affiche {@code ${flash}} (classe {@code alerte-erreur} ou {@code alerte-succes}). Hors d'un contrôleur
 * (refus du jeton, déconnexion) : {@link #poserAvantRedirection}. Une servlet J2EE qui posait un message puis
 * affichait directement la vue met désormais le message dans le modèle ({@code model.addAttribute("flash", ...)}).</p>
 */
public final class Flash implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Nom de l'attribut lu par le gabarit. */
    public static final String ATTRIBUT = "flash";
    /** Type d'un message de réussite. */
    public static final String SUCCES = "succes";
    /** Type d'un message d'erreur. */
    public static final String ERREUR = "erreur";

    private final String type;
    private final String message;

    private Flash(String type, String message) {
        this.type = type;
        this.message = message;
    }

    /**
     * Message de réussite.
     *
     * @param message texte affiché
     * @return le message
     */
    public static Flash succes(String message) {
        return new Flash(SUCCES, message);
    }

    /**
     * Message d'erreur.
     *
     * @param message texte affiché
     * @return le message
     */
    public static Flash erreur(String message) {
        return new Flash(ERREUR, message);
    }

    /**
     * Pose un message pour la page vers laquelle la réponse redirige, hors d'un contrôleur Spring MVC (filtre de
     * sécurité, gestionnaire de refus). La cible est un chemin relatif au contexte, par exemple {@code /connexion}.
     *
     * @param request  requête en cours
     * @param response réponse en cours
     * @param cible    chemin de la page qui affichera le message
     * @param flash    message
     */
    public static void poserAvantRedirection(HttpServletRequest request, HttpServletResponse response,
                                             String cible, Flash flash) {
        FlashMap flashMap = new FlashMap();
        flashMap.put(ATTRIBUT, flash);
        flashMap.setTargetRequestPath(request.getContextPath() + cible);
        new SessionFlashMapManager().saveOutputFlashMap(flashMap, request, response);
    }

    /**
     * @return {@link #SUCCES} ou {@link #ERREUR}
     */
    public String getType() {
        return type;
    }

    /**
     * @return texte affiché
     */
    public String getMessage() {
        return message;
    }

    /**
     * @return {@code true} pour un message d'erreur
     */
    public boolean isErreur() {
        return ERREUR.equals(type);
    }
}
