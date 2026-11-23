package j2e_assurance.service.typeassurance;

/** Calcul de l'assurance automobile : risque routier majoré. */
public class CalculPrimeAutomobile extends CalculPrimeParDefaut {

    /** Code AUTO, coefficient 1.15, 25.00 euros par garantie. */
    public CalculPrimeAutomobile() {
        super("AUTO", "1.15", "25.00", "majoration du risque routier");
    }
}
