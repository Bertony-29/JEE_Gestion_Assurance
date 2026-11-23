package j2e_assurance.exceptions;

/**
 * Échec de la connexion : email inconnu, mot de passe faux ou compte désactivé. Le message est
 * destiné à l'utilisateur et ne dit pas lequel des deux champs est faux.
 */
public class AuthentificationException extends Exception {

    /**
     * @param message explication affichée à l'utilisateur
     */
    public AuthentificationException(String message) {
        super(message);
    }
}
