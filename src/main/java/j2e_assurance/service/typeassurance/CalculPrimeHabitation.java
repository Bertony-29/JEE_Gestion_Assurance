package j2e_assurance.service.typeassurance;

/** Calcul de l'assurance habitation : prix de base, garanties du logement. */
public class CalculPrimeHabitation extends CalculPrimeParDefaut {

    /** Code HABITATION, coefficient 1.00, 15.00 euros par garantie. */
    public CalculPrimeHabitation() {
        super("HABITATION", "1.00", "15.00", "garanties du logement");
    }
}
