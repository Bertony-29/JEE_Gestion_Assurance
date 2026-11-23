package j2e_assurance.dto.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.ValidationUtil;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Saisie des informations personnelles d'un utilisateur (inscription, profil, création et modification
 * par l'administrateur), lue et validée champ par champ. Le téléphone et l'adresse sont facultatifs : vides, ils
 * valent {@code null}. Les valeurs saisies sont gardées telles quelles pour réafficher le formulaire ; les
 * valeurs validées sont rangées après nettoyage.
 */
public final class FormulaireUtilisateur {

    /** Longueur minimale d'un mot de passe. */
    public static final int MOT_DE_PASSE_MIN = 8;
    /** Longueur maximale d'un mot de passe en octets (limite de BCrypt). */
    public static final int MOT_DE_PASSE_MAX_OCTETS = 72;

    private static final Pattern TELEPHONE = Pattern.compile("\\+?[0-9][0-9 .-]*[0-9]");

    private String nom;
    private String prenom;
    private String email;
    private String telephone;
    private String adresse;
    private String motDePasse;

    private FormulaireUtilisateur() {
    }

    /**
     * Lit et valide les champs {@code nom}, {@code prenom}, {@code email}, {@code telephone}, {@code adresse}
     * et, si demandé, {@code motDePasse} et {@code confirmation}.
     *
     * @param parametres     lecture d'un paramètre de requête par son nom (ex. {@code request::getParameter})
     * @param avecMotDePasse {@code true} pour exiger le mot de passe et sa confirmation
     * @param erreurs        reçoit un message par champ invalide
     * @return la saisie, nettoyée si elle est valide (l'email est mis en minuscules)
     */
    public static FormulaireUtilisateur lire(Function<String, String> parametres, boolean avecMotDePasse,
                                         Map<String, String> erreurs) {
        FormulaireUtilisateur saisie = new FormulaireUtilisateur();
        saisie.nom = garder(ValidationUtil.texte(parametres.apply("nom"), "nom", 100, erreurs), parametres, "nom");
        saisie.prenom = garder(ValidationUtil.texte(parametres.apply("prenom"), "prenom", 100, erreurs),
                parametres, "prenom");
        String email = ValidationUtil.email(parametres.apply("email"), "email", erreurs);
        saisie.email = email != null ? email.toLowerCase(Locale.ROOT) : brut(parametres, "email");
        saisie.telephone = garderFacultatif(telephone(parametres.apply("telephone"), erreurs), parametres,
                "telephone");
        saisie.adresse = garderFacultatif(
                ValidationUtil.texteFacultatif(parametres.apply("adresse"), "adresse", 255, erreurs),
                parametres, "adresse");
        if (avecMotDePasse) {
            saisie.motDePasse = motDePasse(parametres.apply("motDePasse"), parametres.apply("confirmation"),
                    "motDePasse", erreurs);
        }
        return saisie;
    }

    /**
     * Saisie préremplie avec les informations actuelles d'un utilisateur (premier affichage d'un formulaire).
     *
     * @param utilisateur utilisateur existant
     * @return la saisie, sans mot de passe
     */
    public static FormulaireUtilisateur depuis(Utilisateur utilisateur) {
        FormulaireUtilisateur saisie = new FormulaireUtilisateur();
        saisie.nom = utilisateur.getNom();
        saisie.prenom = utilisateur.getPrenom();
        saisie.email = utilisateur.getEmail();
        saisie.telephone = utilisateur.getNumero();
        saisie.adresse = utilisateur.getAdresse();
        return saisie;
    }

    /**
     * Valide un nouveau mot de passe et sa confirmation.
     *
     * @param motDePasse   mot de passe saisi
     * @param confirmation confirmation saisie
     * @param champ        clé de l'erreur
     * @param erreurs      reçoit les messages (sous {@code champ} et {@code confirmation})
     * @return le mot de passe s'il est valide, sinon {@code null}
     */
    public static String motDePasse(String motDePasse, String confirmation, String champ,
                                    Map<String, String> erreurs) {
        if (motDePasse == null || motDePasse.isEmpty()) {
            erreurs.put(champ, ValidationUtil.MESSAGE_OBLIGATOIRE);
            return null;
        }
        if (motDePasse.length() < MOT_DE_PASSE_MIN) {
            erreurs.put(champ, "Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
            return null;
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > MOT_DE_PASSE_MAX_OCTETS) {
            erreurs.put(champ, "Le mot de passe est trop long (" + MOT_DE_PASSE_MAX_OCTETS + " octets au plus).");
            return null;
        }
        if (!motDePasse.equals(confirmation)) {
            erreurs.put("confirmation", "La confirmation ne correspond pas au mot de passe.");
            return null;
        }
        return motDePasse;
    }

    /**
     * Valide un numéro de téléphone facultatif : un champ vide est accepté (résultat {@code null}) ; sinon
     * chiffres, espaces, points ou tirets, un {@code +} initial permis, de 10 à 15 chiffres.
     *
     * @param valeur  saisie brute
     * @param erreurs reçoit un message sous {@code telephone}
     * @return le numéro sans espaces autour, ou {@code null} s'il est vide ou invalide
     */
    public static String telephone(String valeur, Map<String, String> erreurs) {
        String texte = ValidationUtil.texteFacultatif(valeur, "telephone", 20, erreurs);
        if (texte == null) {
            return null;
        }
        long chiffres = texte.chars().filter(Character::isDigit).count();
        if (!TELEPHONE.matcher(texte).matches() || chiffres < 10 || chiffres > 15) {
            erreurs.put("telephone", "Le numéro de téléphone n'est pas valide (10 à 15 chiffres).");
            return null;
        }
        return texte;
    }

    private static String garder(String valide, Function<String, String> parametres, String champ) {
        return valide != null ? valide : brut(parametres, champ);
    }

    /** Comme {@code garder}, mais un champ vide est rangé {@code null} (jamais une chaîne vide en base). */
    private static String garderFacultatif(String valide, Function<String, String> parametres, String champ) {
        String retenu = garder(valide, parametres, champ);
        return retenu == null || retenu.isEmpty() ? null : retenu;
    }

    private static String brut(Function<String, String> parametres, String champ) {
        String valeur = parametres.apply(champ);
        return valeur != null ? valeur.trim() : null;
    }

    /** @return le nom saisi */
    public String getNom() { return nom; }
    /** @return le prénom saisi */
    public String getPrenom() { return prenom; }
    /** @return l'email saisi (en minuscules s'il est valide) */
    public String getEmail() { return email; }
    /** @return le téléphone saisi */
    public String getTelephone() { return telephone; }
    /** @return l'adresse saisie */
    public String getAdresse() { return adresse; }
    /** @return le mot de passe validé, jamais réaffiché */
    public String getMotDePasse() { return motDePasse; }
}
