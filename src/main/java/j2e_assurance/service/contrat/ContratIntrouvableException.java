package j2e_assurance.service.contrat;

/**
 * Levée quand un contrat demandé n'existe pas (la servlet répond 404).
 */
public class ContratIntrouvableException extends RuntimeException {

    /**
     * @param contratId identifiant demandé
     */
    public ContratIntrouvableException(Long contratId) {
        super("Contrat introuvable : " + contratId);
    }
}
