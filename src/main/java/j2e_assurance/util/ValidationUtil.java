package j2e_assurance.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Contrôle commun des saisies reçues par les servlets, avant tout accès à la base.
 *
 * Chaque méthode reçoit la valeur brute (un paramètre de requête), le nom du champ et la table
 * des erreurs du formulaire. Elle renvoie la valeur convertie si elle est correcte ; sinon elle
 * renvoie {@code null} et range un message sous la clé {@code champ} dans {@code erreurs}.
 * Sauf mention « facultatif », une valeur absente ou vide est une erreur (champ obligatoire).
 *
 * Exemple dans une servlet :
 * <pre>
 * Map&lt;String, String&gt; erreurs = new LinkedHashMap&lt;&gt;();
 * String nom = ValidationUtil.texte(req.getParameter("nom"), "nom", 100, erreurs);
 * Long id = ValidationUtil.identifiant(req.getParameter("id"), "id", erreurs);
 * if (!erreurs.isEmpty()) { ... réafficher le formulaire avec les valeurs saisies ... }
 * </pre>
 */
public final class ValidationUtil {

    /** Message d'un champ obligatoire laissé vide. */
    public static final String MESSAGE_OBLIGATOIRE = "Ce champ est obligatoire.";

    /** Plus grand montant accepté : celui des colonnes {@code NUMERIC(12,2)}. */
    public static final BigDecimal DECIMAL_MAX = new BigDecimal("9999999999.99");

    /** Plus petite année acceptée dans une date. */
    public static final int ANNEE_MIN = 1900;

    /** Plus grande année acceptée dans une date. */
    public static final int ANNEE_MAX = 2200;

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final int LONGUEUR_MAX_EMAIL = 255;

    private ValidationUtil() {
    }

    /**
     * Texte obligatoire d'au plus {@code longueurMax} caractères.
     *
     * @param valeur      saisie brute
     * @param champ       nom du champ (clé de l'erreur)
     * @param longueurMax longueur maximale admise
     * @param erreurs     erreurs du formulaire
     * @return le texte sans espaces autour, ou {@code null} s'il est vide ou trop long
     */
    public static String texte(String valeur, String champ, int longueurMax, Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        return longueurBornee(valeur.trim(), champ, longueurMax, erreurs);
    }

    /**
     * Texte facultatif d'au plus {@code longueurMax} caractères.
     *
     * @param valeur      saisie brute
     * @param champ       nom du champ (clé de l'erreur)
     * @param longueurMax longueur maximale admise
     * @param erreurs     erreurs du formulaire
     * @return le texte sans espaces autour, ou {@code null} s'il est vide (sans erreur) ou trop long
     */
    public static String texteFacultatif(String valeur, String champ, int longueurMax,
                                         Map<String, String> erreurs) {
        if (estVide(valeur)) {
            return null;
        }
        return longueurBornee(valeur.trim(), champ, longueurMax, erreurs);
    }

    /**
     * Entier obligatoire compris entre {@code min} et {@code max} (bornes incluses).
     *
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param min     valeur minimale admise
     * @param max     valeur maximale admise
     * @param erreurs erreurs du formulaire
     * @return l'entier, ou {@code null} si la saisie est vide, non numérique ou hors bornes
     */
    public static Integer entier(String valeur, String champ, int min, int max, Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        try {
            int nombre = Integer.parseInt(valeur.trim());
            if (nombre < min || nombre > max) {
                erreurs.put(champ, "La valeur doit être comprise entre " + min + " et " + max + ".");
                return null;
            }
            return nombre;
        } catch (NumberFormatException e) {
            erreurs.put(champ, "La valeur doit être un nombre entier.");
            return null;
        }
    }

    /**
     * Décimal obligatoire strictement positif, au plus 2 décimales et au plus {@link #DECIMAL_MAX}
     * (montant). La virgule est acceptée comme séparateur décimal (« 45,08 » vaut « 45.08 ») ;
     * la notation exponentielle ({@code 1E+20}) est refusée.
     *
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param erreurs erreurs du formulaire
     * @return le nombre, ou {@code null} si la saisie est vide, invalide, nulle, négative,
     *         trop grande ou a plus de 2 décimales
     */
    public static BigDecimal decimalPositif(String valeur, String champ, Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        String texte = valeur.trim().replace(',', '.');
        if (texte.indexOf('e') >= 0 || texte.indexOf('E') >= 0) {
            erreurs.put(champ, "La valeur doit être un nombre écrit en chiffres (exemple : 45,08).");
            return null;
        }
        try {
            BigDecimal nombre = new BigDecimal(texte);
            if (nombre.signum() <= 0) {
                erreurs.put(champ, "La valeur doit être strictement positive.");
                return null;
            }
            if (nombre.stripTrailingZeros().scale() > 2) {
                erreurs.put(champ, "La valeur accepte au plus 2 décimales.");
                return null;
            }
            if (nombre.compareTo(DECIMAL_MAX) > 0) {
                erreurs.put(champ, "La valeur ne peut pas dépasser 9 999 999 999,99.");
                return null;
            }
            return nombre;
        } catch (NumberFormatException e) {
            erreurs.put(champ, "La valeur doit être un nombre (exemple : 45,08).");
            return null;
        }
    }

    /**
     * Date obligatoire au format ISO {@code AAAA-MM-JJ} (format envoyé par un champ HTML de type date).
     * L'année doit être comprise entre {@link #ANNEE_MIN} et {@link #ANNEE_MAX}. Ne contrôle pas si
     * la date est passée ou future : c'est une règle métier de la servlet.
     *
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param erreurs erreurs du formulaire
     * @return la date, ou {@code null} si la saisie est vide, mal formée ou hors bornes
     */
    public static LocalDate date(String valeur, String champ, Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(valeur.trim());
            if (date.getYear() < ANNEE_MIN || date.getYear() > ANNEE_MAX) {
                erreurs.put(champ, "L'année doit être comprise entre " + ANNEE_MIN + " et " + ANNEE_MAX + ".");
                return null;
            }
            return date;
        } catch (DateTimeParseException e) {
            erreurs.put(champ, "La date doit être au format AAAA-MM-JJ.");
            return null;
        }
    }

    /**
     * Adresse email obligatoire (forme {@code nom@domaine.ext}, au plus 255 caractères).
     *
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param erreurs erreurs du formulaire
     * @return l'adresse sans espaces autour, ou {@code null} si elle est invalide
     */
    public static String email(String valeur, String champ, Map<String, String> erreurs) {
        String texte = texte(valeur, champ, LONGUEUR_MAX_EMAIL, erreurs);
        if (texte == null) {
            return null;
        }
        if (!EMAIL.matcher(texte).matches()) {
            erreurs.put(champ, "L'adresse email n'est pas valide.");
            return null;
        }
        return texte;
    }

    /**
     * Constante obligatoire d'une énumération, à partir de son nom exact (ex. {@code "ACTIF"}).
     *
     * @param <E>     type de l'énumération
     * @param type    classe de l'énumération (ex. {@code StatutContrat.class})
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param erreurs erreurs du formulaire
     * @return la constante, ou {@code null} si la saisie est vide ou ne correspond à aucune constante
     */
    public static <E extends Enum<E>> E enumeration(Class<E> type, String valeur, String champ,
                                                    Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        try {
            return Enum.valueOf(type, valeur.trim());
        } catch (IllegalArgumentException e) {
            erreurs.put(champ, "Valeur non reconnue.");
            return null;
        }
    }

    /**
     * Valeur obligatoire choisie dans une liste fermée (filtre d'une liste, par exemple).
     *
     * @param valeur     saisie brute
     * @param champ      clé de l'erreur
     * @param erreurs    erreurs de validation, complétées si besoin
     * @param autorisees valeurs acceptées
     * @return la valeur sans espaces autour, ou null si elle est vide ou absente de la liste
     */
    public static String dansListe(String valeur, String champ, Map<String, String> erreurs, String... autorisees) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        String texte = valeur.trim();
        if (!Arrays.asList(autorisees).contains(texte)) {
            erreurs.put(champ, "Valeur non autorisée.");
            return null;
        }
        return texte;
    }

    /**
     * Identifiant obligatoire : entier strictement positif.
     *
     * @param valeur  saisie brute
     * @param champ   nom du champ (clé de l'erreur)
     * @param erreurs erreurs du formulaire
     * @return l'identifiant, ou {@code null} si la saisie est vide, non numérique ou inférieure à 1
     */
    public static Long identifiant(String valeur, String champ, Map<String, String> erreurs) {
        if (estVide(valeur)) {
            erreurs.put(champ, MESSAGE_OBLIGATOIRE);
            return null;
        }
        Long id = identifiantOuNull(valeur);
        if (id == null) {
            erreurs.put(champ, "L'identifiant doit être un entier strictement positif.");
        }
        return id;
    }

    /**
     * Identifiant facultatif sans message d'erreur, pour un paramètre de lecture
     * (filtre {@code clientId}, identifiant dans l'adresse) : la servlet répond 404 si c'est {@code null}.
     *
     * @param valeur saisie brute
     * @return l'identifiant, ou {@code null} si la saisie est vide, non numérique ou inférieure à 1
     */
    public static Long identifiantOuNull(String valeur) {
        if (estVide(valeur)) {
            return null;
        }
        try {
            long id = Long.parseLong(valeur.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Indique si une saisie est absente ou ne contient que des espaces.
     *
     * @param valeur saisie brute
     * @return vrai si elle est vide
     */
    public static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static String longueurBornee(String texte, String champ, int longueurMax,
                                         Map<String, String> erreurs) {
        if (texte.length() > longueurMax) {
            erreurs.put(champ, "Ce champ accepte au plus " + longueurMax + " caractères.");
            return null;
        }
        return texte;
    }
}
