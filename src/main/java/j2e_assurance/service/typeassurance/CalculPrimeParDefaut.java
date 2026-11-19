package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.TypeAssurance;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calcul par défaut, valable pour tout type : prix de base multiplié par un coefficient,
 * plus un supplément par garantie disponible. Les calculs propres à un type héritent
 * de cette classe et ne changent que le coefficient, le supplément et le motif.
 */
public class CalculPrimeParDefaut implements CalculPrime {

    private final String code;
    private final BigDecimal coefficient;
    private final BigDecimal supplementParGarantie;
    private final String motif;

    /** Calcul par défaut : coefficient 1, 10 euros par garantie disponible. */
    public CalculPrimeParDefaut() {
        this(null, "1.00", "10.00", "calcul commun à tout type sans règle propre");
    }

    /**
     * Calcul paramétré, pour les sous-classes propres à un type.
     *
     * @param code code du type servi, ou null
     * @param coefficient coefficient appliqué au prix de base (ex : "1.15")
     * @param supplementParGarantie montant ajouté par garantie disponible, en euros
     * @param motif raison du réglage, affichée dans l'explication
     */
    protected CalculPrimeParDefaut(String code, String coefficient, String supplementParGarantie, String motif) {
        this.code = code;
        this.coefficient = new BigDecimal(coefficient);
        this.supplementParGarantie = new BigDecimal(supplementParGarantie);
        this.motif = motif;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public BigDecimal calculer(TypeAssurance type) {
        BigDecimal prixBase = type.getPrixBase() == null ? BigDecimal.ZERO : type.getPrixBase();
        BigDecimal nbGaranties = BigDecimal.valueOf(type.getGaranties().size());
        return prixBase.multiply(coefficient)
                .add(supplementParGarantie.multiply(nbGaranties))
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String explication() {
        return "Prix de base x " + coefficient.toPlainString() + " + " + supplementParGarantie.toPlainString()
                + " EUR par garantie disponible (" + motif + ").";
    }
}
