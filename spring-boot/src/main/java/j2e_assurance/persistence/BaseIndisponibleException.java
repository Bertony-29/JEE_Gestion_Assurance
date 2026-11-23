package j2e_assurance.persistence;

import jakarta.servlet.ServletException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.springframework.transaction.CannotCreateTransactionException;

/**
 * Levée quand la base de données n'est pas joignable. {@code ErreursAdvice} (contrôleurs) et le filtre de
 * rafraîchissement du compte (sécurité) la traduisent en réponse HTTP 503.
 */
public class BaseIndisponibleException extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    /** Classe d'état SQL des erreurs de connexion (08001, 08006...). */
    private static final String CLASSE_ERREUR_CONNEXION = "08";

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

    /**
     * Cherche, dans une erreur et ses causes, la trace d'une base injoignable : cette exception elle-même, une
     * connexion impossible à ouvrir ({@link CannotCreateTransactionException}, {@link SQLTransientConnectionException})
     * ou une erreur SQL de la classe 08.
     *
     * @param erreur erreur levée pendant la requête
     * @return l'exception à journaliser, ou {@code null} si l'erreur n'a rien à voir avec la disponibilité de la base
     */
    public static BaseIndisponibleException trouverDans(Throwable erreur) {
        Throwable courante = erreur;
        int profondeur = 0;
        while (courante != null && profondeur < 20) {
            if (courante instanceof BaseIndisponibleException indisponible) {
                return indisponible;
            }
            if (connexionPerdue(courante)) {
                return new BaseIndisponibleException("La connexion à la base de données a été perdue.", courante);
            }
            Throwable suivante = courante instanceof ServletException servlet && servlet.getRootCause() != null
                    ? servlet.getRootCause() : courante.getCause();
            courante = suivante == courante ? null : suivante;
            profondeur++;
        }
        return null;
    }

    private static boolean connexionPerdue(Throwable erreur) {
        if (erreur instanceof SQLTransientConnectionException || erreur instanceof CannotCreateTransactionException) {
            return true;
        }
        return erreur instanceof SQLException sql && sql.getSQLState() != null
                && sql.getSQLState().startsWith(CLASSE_ERREUR_CONNEXION);
    }
}
