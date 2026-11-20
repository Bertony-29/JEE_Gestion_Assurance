package j2e_assurance.model.contrat;

import java.util.EnumSet;
import java.util.Set;

/**
 * États possibles d'un contrat et transitions métier autorisées :
 * EN_ATTENTE vers ACTIF ou RESILIE (contrat abandonné avant activation) ; ACTIF vers SUSPENDU, RESILIE ou EXPIRE ; SUSPENDU vers ACTIF ou RESILIE ;
 * RESILIE et EXPIRE sont terminaux.
 */
public enum StatutContrat {
    EN_ATTENTE("En attente"),
    ACTIF("Actif"),
    SUSPENDU("Suspendu"),
    EXPIRE("Expiré"),
    RESILIE("Résilié");

    private final String libelle;

    StatutContrat(String libelle) {
        this.libelle = libelle;
    }

    /** @return le libellé affiché */
    public String getLibelle() {
        return libelle;
    }

    /** @return vrai pour un état sans transition possible (RESILIE, EXPIRE) */
    public boolean estTerminal() {
        return transitionsAutorisees().isEmpty();
    }

    /**
     * Vérifie qu'un contrat peut passer de l'état courant à l'état demandé.
     * Une transition vers le même état est refusée (double soumission).
     *
     * @param destination état visé
     * @return vrai si la transition est autorisée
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
            case SUSPENDU -> EnumSet.of(ACTIF, RESILIE);
            case EXPIRE, RESILIE -> EnumSet.noneOf(StatutContrat.class);
        };
    }
}
