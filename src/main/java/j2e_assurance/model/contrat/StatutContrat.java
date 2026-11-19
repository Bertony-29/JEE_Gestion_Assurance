package j2e_assurance.model.contrat;

import java.util.EnumSet;
import java.util.Set;

/**
 * Etats possibles d'un contrat et transitions métier autorisées.
 */
public enum StatutContrat {
    EN_ATTENTE,
    ACTIF,
    SUSPENDU,
    EXPIRE,
    RESILIE;

    /**
     * Vérifie qu'un contrat peut passer de l'état courant à l'état demandé.
     * Une transition vers le même état est volontairement refusée : elle
     * masque généralement une double soumission côté interface.
     */
    public boolean peutPasserA(StatutContrat destination) {
        if (destination == null || destination == this) {
            return false;
        }
        return transitionsAutorisees().contains(destination);
    }

    private Set<StatutContrat> transitionsAutorisees() {
        return switch (this) {
            case EN_ATTENTE -> EnumSet.of(ACTIF, RESILIE);
            case ACTIF -> EnumSet.of(SUSPENDU, EXPIRE, RESILIE);
            case SUSPENDU -> EnumSet.of(ACTIF, EXPIRE, RESILIE);
            case EXPIRE, RESILIE -> EnumSet.noneOf(StatutContrat.class);
        };
    }
}
