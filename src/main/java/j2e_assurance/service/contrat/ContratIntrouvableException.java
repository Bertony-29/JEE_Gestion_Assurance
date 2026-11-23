package j2e_assurance.service.contrat;

import j2e_assurance.exceptions.RegleMetierException;

/**
 * Levée quand un contrat demandé n'existe pas : une règle métier particulière, à laquelle la servlet
 * répond 404.
 */
public class ContratIntrouvableException extends RegleMetierException {

    /**
     * @param contratId identifiant demandé
     */
    public ContratIntrouvableException(Long contratId) {
        super("Contrat introuvable : " + contratId);
    }
}
