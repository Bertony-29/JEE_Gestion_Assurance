package j2e_assurance.exceptions;

/**
 * Inscription ou création de compte refusée : un autre compte utilise déjà cette adresse email.
 */
public class EmailDejaUtiliseException extends RuntimeException {

    /**
     * @param message explication affichée à l'utilisateur
     */
    public EmailDejaUtiliseException(String message) {
        super(message);
    }
}
