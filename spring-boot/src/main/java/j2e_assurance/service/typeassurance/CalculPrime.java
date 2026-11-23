package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.TypeAssurance;

import java.math.BigDecimal;

/**
 * Calcul de la prime annuelle indicative d'un type d'assurance (pattern Strategy).
 * Chaque type peut avoir son propre calcul, choisi par son code stable dans
 * {@link RegistreCalculsPrime} ; un type nouveau sans calcul propre utilise
 * {@link CalculPrimeParDefaut}, sans aucune modification du code.
 */
public interface CalculPrime {

    /**
     * @return le code de type servi par ce calcul (ex : AUTO), ou null pour le calcul par défaut
     */
    String code();

    /**
     * Calcule la prime annuelle indicative, arrondie au centime.
     *
     * @param type type d'assurance (prix de base et garanties disponibles)
     * @return la prime indicative en euros
     */
    BigDecimal calculer(TypeAssurance type);

    /**
     * @return la règle de calcul, en une phrase, pour l'afficher à côté du résultat
     */
    String explication();
}
