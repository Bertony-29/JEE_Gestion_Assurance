package j2e_assurance.model.paiement;

/**
 * Statuts d'un paiement et machine à états associée (module P5).
 *
 * Transitions autorisées :
 * <ul>
 *   <li>EN_ATTENTE vers PAYE, EN_RETARD ou ANNULE ;</li>
 *   <li>EN_RETARD vers PAYE ou ANNULE ;</li>
 *   <li>PAYE et ANNULE sont terminaux.</li>
 * </ul>
 * Même liste que la contrainte {@code ck_paiement_statut} en base.
 */
public enum StatutPaiement {
    EN_ATTENTE,
    PAYE,
    EN_RETARD,
    ANNULE;

    /**
     * @param cible statut visé
     * @return {@code true} si la transition de ce statut vers {@code cible} est autorisée
     */
    public boolean peutPasserA(StatutPaiement cible) {
        return switch (this) {
            case EN_ATTENTE -> cible == PAYE || cible == EN_RETARD || cible == ANNULE;
            case EN_RETARD -> cible == PAYE || cible == ANNULE;
            case PAYE, ANNULE -> false;
        };
    }

    /**
     * @return {@code true} si le paiement reste dû (EN_ATTENTE ou EN_RETARD)
     */
    public boolean estDu() {
        return this == EN_ATTENTE || this == EN_RETARD;
    }
}
