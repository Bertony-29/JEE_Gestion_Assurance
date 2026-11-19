package j2e_assurance.util.paiement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Map;

/**
 * Contrôle des saisies reçues par les servlets.
 *
 * Chaque méthode reçoit la valeur brute (un paramètre de requête), le nom du champ et la table
 * des erreurs du formulaire. Elle renvoie la valeur convertie si elle est correcte ; sinon elle
 * renvoie {@code null} et ajoute un message dans {@code erreurs} sous la clé {@code champ}.
 * Une valeur absente ou vide est toujours une erreur (champ obligatoire).
 *
 * Exemple dans une servlet :
 * <pre>
 * Map&lt;String, String&gt; erreurs = new HashMap&lt;&gt;();
 * Long id = Validateur.entierPositif(req.getParameter("id"), "id", erreurs);
 * if (!erreurs.isEmpty()) { ... réafficher le formulaire ... }
 * </pre>
 */
public final class Validateur {

    private Validateur() {
    }

    /**
     * Champ texte obligatoire.
     *
     * @return la valeur sans espaces autour, ou {@code null} si elle est vide
     */
    public static String requis(String valeur, String champ, Map<String, String> erreurs) {
        if (valeur == null || valeur.isBlank()) {
            erreurs.put(champ, "Ce champ est obligatoire.");
            return null;
        }
        return valeur.trim();
    }

    /**
     * Entier strictement positif (identifiant, nombre de jours).
     *
     * @return l'entier, ou {@code null} si la saisie est vide, non numérique ou inférieure à 1
     */
    public static Long entierPositif(String valeur, String champ, Map<String, String> erreurs) {
        String texte = requis(valeur, champ, erreurs);
        if (texte == null) {
            return null;
        }
        try {
            long nombre = Long.parseLong(texte);
            if (nombre <= 0) {
                erreurs.put(champ, "La valeur doit être un entier strictement positif.");
                return null;
            }
            return nombre;
        } catch (NumberFormatException e) {
            erreurs.put(champ, "La valeur doit être un entier strictement positif.");
            return null;
        }
    }

    /**
     * Montant strictement positif avec au plus 2 décimales ; la virgule est acceptée
     * comme séparateur décimal (« 45,08 » vaut « 45.08 »).
     *
     * @return le montant, ou {@code null} si la saisie est vide, invalide, nulle, négative
     *         ou a plus de 2 décimales
     */
    public static BigDecimal decimalPositif(String valeur, String champ, Map<String, String> erreurs) {
        String texte = requis(valeur, champ, erreurs);
        if (texte == null) {
            return null;
        }
        try {
            BigDecimal montant = new BigDecimal(texte.replace(',', '.'));
            if (montant.signum() <= 0) {
                erreurs.put(champ, "Le montant doit être strictement positif.");
                return null;
            }
            if (montant.stripTrailingZeros().scale() > 2) {
                erreurs.put(champ, "Le montant accepte au plus 2 décimales.");
                return null;
            }
            return montant;
        } catch (NumberFormatException e) {
            erreurs.put(champ, "Le montant doit être un nombre (exemple : 45,08).");
            return null;
        }
    }

    /**
     * Date au format ISO {@code yyyy-MM-dd} (format envoyé par un champ HTML de type date).
     * Ne contrôle pas si la date est passée ou future : c'est la règle métier de la servlet.
     *
     * @return la date, ou {@code null} si la saisie est vide ou mal formée
     */
    public static LocalDate date(String valeur, String champ, Map<String, String> erreurs) {
        String texte = requis(valeur, champ, erreurs);
        if (texte == null) {
            return null;
        }
        try {
            return LocalDate.parse(texte);
        } catch (DateTimeParseException e) {
            erreurs.put(champ, "La date doit être au format AAAA-MM-JJ.");
            return null;
        }
    }

    /**
     * Constante d'une énumération, à partir de son nom exact (ex. {@code "CB"}).
     *
     * @param type classe de l'énumération (ex. {@code ModePaiement.class})
     * @return la constante, ou {@code null} si la saisie est vide ou ne correspond à aucune constante
     */
    public static <E extends Enum<E>> E enumValeur(Class<E> type, String valeur, String champ,
                                                   Map<String, String> erreurs) {
        String texte = requis(valeur, champ, erreurs);
        if (texte == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, texte);
        } catch (IllegalArgumentException e) {
            erreurs.put(champ, "Valeur non autorisée.");
            return null;
        }
    }

    /**
     * Valeur prise dans une liste blanche (ex. un filtre d'affichage).
     *
     * @param autorisees valeurs acceptées
     * @return la valeur, ou {@code null} si elle est vide ou absente de la liste
     */
    public static String dansListe(String valeur, String champ, Map<String, String> erreurs,
                                   String... autorisees) {
        String texte = requis(valeur, champ, erreurs);
        if (texte == null) {
            return null;
        }
        if (!Arrays.asList(autorisees).contains(texte)) {
            erreurs.put(champ, "Valeur non autorisée.");
            return null;
        }
        return texte;
    }
}
