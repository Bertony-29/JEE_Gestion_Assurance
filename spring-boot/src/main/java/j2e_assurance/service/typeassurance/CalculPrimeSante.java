package j2e_assurance.service.typeassurance;

/** Calcul de l'assurance santé : frais de soins majorés. */
public class CalculPrimeSante extends CalculPrimeParDefaut {

    /** Code SANTE, coefficient 1.10, 30.00 euros par garantie. */
    public CalculPrimeSante() {
        super("SANTE", "1.10", "30.00", "majoration des frais de soins");
    }
}
