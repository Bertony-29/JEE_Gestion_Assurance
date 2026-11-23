package j2e_assurance.exceptions;

/**
 * Refus d'une opération par une règle métier (ancien mot de passe faux, dernier administrateur,
 * rôle protégé ou encore utilisé...). Le message est destiné à l'utilisateur.
 */
public class RegleMetierException extends RuntimeException {

    /**
     * @param message explication affichée à l'utilisateur
     */
    public RegleMetierException(String message) {
        super(message);
    }
}
