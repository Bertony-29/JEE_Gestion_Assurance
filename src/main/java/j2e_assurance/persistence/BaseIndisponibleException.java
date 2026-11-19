package j2e_assurance.persistence;

/**
 * Levée quand la base de données n'est pas joignable ou pas configurée.
 * Le filtre commun la traduit en réponse HTTP 503.
 */
public class BaseIndisponibleException extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    /**
     * Crée l'exception.
     *
     * @param message explication lisible
     */
    public BaseIndisponibleException(String message) {
        super(message);
    }

    /**
     * Crée l'exception avec sa cause.
     *
     * @param message explication lisible
     * @param cause erreur d'origine
     */
    public BaseIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
