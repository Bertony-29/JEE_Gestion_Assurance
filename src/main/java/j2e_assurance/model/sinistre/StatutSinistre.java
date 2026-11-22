package j2e_assurance.model.sinistre;

/**
 * Statuts possibles d'un sinistre.
 *
 * Le cycle de vie autorisé est :
 * DECLARE -> EN_ANALYSE -> ACCEPTE ou REFUSE ; ACCEPTE -> INDEMNISE.
 */
public enum StatutSinistre {
    DECLARE("Déclaré"),
    EN_ANALYSE("En analyse"),
    ACCEPTE("Accepté"),
    REFUSE("Refusé"),
    INDEMNISE("Indemnisé");

    /** Libellé affiché à l'écran (la base garde le nom de la constante). */
    private final String libelle;

    StatutSinistre(String libelle) {
        this.libelle = libelle;
    }

    /**
     * @return le libellé français du statut, par exemple « En analyse »
     */
    public String getLibelle() {
        return libelle;
    }

    /**
     * Indique si le passage vers le statut donné est autorisé
     * depuis le statut courant.
     *
     * @param suivant le statut visé
     * @return true si la transition est autorisée, false sinon
     */
    public boolean peutPasserA(StatutSinistre suivant){
        return switch (this) {
            case DECLARE -> suivant == EN_ANALYSE;
            case EN_ANALYSE -> suivant == ACCEPTE || suivant == REFUSE;
            case ACCEPTE -> suivant == INDEMNISE;
            case REFUSE, INDEMNISE -> false;
        };
    }
}