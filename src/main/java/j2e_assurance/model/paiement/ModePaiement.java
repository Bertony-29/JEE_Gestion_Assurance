package j2e_assurance.model.paiement;

/**
 * Modes de règlement acceptés (module P5).
 * Le MCD cite CB et VIREMENT ; PRELEVEMENT et CHEQUE servent aux données de démo.
 * Même liste que la contrainte {@code ck_paiement_mode} en base.
 */
public enum ModePaiement {
    CB("Carte bancaire"),
    VIREMENT("Virement"),
    PRELEVEMENT("Prélèvement"),
    CHEQUE("Chèque");

    private final String libelle;

    ModePaiement(String libelle) {
        this.libelle = libelle;
    }

    /**
     * @return le nom affiché à l'écran (ex. « Carte bancaire »)
     */
    public String getLibelle() {
        return libelle;
    }
}
