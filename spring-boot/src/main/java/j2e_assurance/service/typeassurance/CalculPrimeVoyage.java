package j2e_assurance.service.typeassurance;

/** Calcul de l'assurance voyage : couverture courte, minorée. */
public class CalculPrimeVoyage extends CalculPrimeParDefaut {

    /** Code VOYAGE, coefficient 0.90, 10.00 euros par garantie. */
    public CalculPrimeVoyage() {
        super("VOYAGE", "0.90", "10.00", "couverture limitée à la durée du voyage");
    }
}
