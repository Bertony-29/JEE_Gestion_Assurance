package j2e_assurance.service.typeassurance;

import j2e_assurance.model.typeassurance.TypeAssurance;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Registre des calculs de prime, indexés par code de type.
 * Ajouter un type d'assurance : une ligne en base suffit (calcul par défaut) ;
 * lui donner un calcul propre : une classe de plus et une entrée dans {@link #CALCULS}.
 */
public final class RegistreCalculsPrime {

    private static final CalculPrime PAR_DEFAUT = new CalculPrimeParDefaut();

    private static final Map<String, CalculPrime> CALCULS = Stream.of(
                    new CalculPrimeAutomobile(),
                    new CalculPrimeHabitation(),
                    new CalculPrimeSante(),
                    new CalculPrimeVoyage(),
                    new CalculPrimeProfessionnelle())
            .collect(Collectors.toUnmodifiableMap(CalculPrime::code, Function.identity()));

    private RegistreCalculsPrime() {
    }

    /**
     * Calcul associé à un code.
     *
     * @param code code du type, éventuellement null
     * @return le calcul propre à ce code, ou le calcul par défaut si le code est absent ou inconnu
     */
    public static CalculPrime pour(String code) {
        return code == null ? PAR_DEFAUT : CALCULS.getOrDefault(code, PAR_DEFAUT);
    }

    /**
     * Calcul associé à un type d'assurance (par son code).
     *
     * @param type type d'assurance
     * @return le calcul à appliquer à ce type
     */
    public static CalculPrime pour(TypeAssurance type) {
        return pour(type.getCode());
    }

    /**
     * @param code code du type, éventuellement null
     * @return vrai si ce code a un calcul propre
     */
    public static boolean estConnu(String code) {
        return code != null && CALCULS.containsKey(code);
    }
}
