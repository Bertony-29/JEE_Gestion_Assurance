package j2e_assurance.service.assistant;

import com.openai.errors.InternalServerException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIRetryableException;
import com.openai.errors.PermissionDeniedException;
import com.openai.errors.RateLimitException;
import com.openai.errors.UnauthorizedException;

/**
 * Panne de l'assistant distant, classée par cause. Le message s'adresse au client : il est en
 * français, sans détail technique, et ne contient jamais la clé d'API ni la réponse brute du service.
 * L'exception d'origine reste disponible par {@link #getCause()} pour le seul journal du serveur.
 */
public final class AssistantIndisponibleException extends IllegalStateException {
    static final String MESSAGE_CLE_INVALIDE =
            "L'assistant distant refuse la connexion : sa clé d'accès est invalide.";
    static final String MESSAGE_QUOTA_DEPASSE =
            "L'assistant distant reçoit trop de demandes pour le moment. Réessayez dans quelques minutes.";
    static final String MESSAGE_SANS_REPONSE =
            "L'assistant distant ne répond pas pour le moment.";
    static final String MESSAGE_REPONSE_VIDE =
            "L'assistant distant n'a fourni aucune réponse.";
    static final String MESSAGE_ERREUR =
            "L'assistant distant a rencontré une erreur.";

    private AssistantIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Construit l'exception d'une réponse vide de l'API.
     *
     * @return l'exception au message « réponse vide »
     */
    static AssistantIndisponibleException reponseVide() {
        return new AssistantIndisponibleException(MESSAGE_REPONSE_VIDE, null);
    }

    /**
     * Classe une exception levée lors de l'appel à l'API (clé refusée, débit dépassé, service muet).
     *
     * @param exception exception d'origine
     * @return l'exception portant le message destiné au client
     */
    static AssistantIndisponibleException depuis(RuntimeException exception) {
        return new AssistantIndisponibleException(messagePour(exception), exception);
    }

    private static String messagePour(Throwable exception) {
        for (Throwable courante = exception; courante != null; courante = courante.getCause()) {
            if (courante instanceof UnauthorizedException || courante instanceof PermissionDeniedException) {
                return MESSAGE_CLE_INVALIDE;
            }
            if (courante instanceof RateLimitException) {
                return MESSAGE_QUOTA_DEPASSE;
            }
            if (courante instanceof OpenAIIoException
                    || courante instanceof OpenAIRetryableException
                    || courante instanceof InternalServerException) {
                return MESSAGE_SANS_REPONSE;
            }
        }
        return MESSAGE_ERREUR;
    }
}
