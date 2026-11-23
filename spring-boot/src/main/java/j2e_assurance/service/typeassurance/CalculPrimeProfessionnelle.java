package j2e_assurance.service.typeassurance;

/** Calcul de l'assurance professionnelle : activité et locaux, majorée. */
public class CalculPrimeProfessionnelle extends CalculPrimeParDefaut {

    /** Code PROFESSIONNELLE, coefficient 1.25, 40.00 euros par garantie. */
    public CalculPrimeProfessionnelle() {
        super("PROFESSIONNELLE", "1.25", "40.00", "risques de l'activité et des locaux");
    }
}
