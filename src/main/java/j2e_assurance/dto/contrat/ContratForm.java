package j2e_assurance.dto.contrat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Données d'un formulaire contrat et validation indépendante de la servlet. */
public class ContratForm {
    private final String numero;
    private final String clientNom;
    private final String typeAssurance;
    private final String dateDebut;
    private final String dateFin;
    private final String prime;
    private final String garanties;

    public ContratForm(String numero, String clientNom, String typeAssurance,
                       String dateDebut, String dateFin, String prime, String garanties) {
        this.numero = nettoyer(numero);
        this.clientNom = nettoyer(clientNom);
        this.typeAssurance = nettoyer(typeAssurance);
        this.dateDebut = nettoyer(dateDebut);
        this.dateFin = nettoyer(dateFin);
        this.prime = nettoyer(prime);
        this.garanties = nettoyer(garanties);
    }

    public Map<String, String> valider() {
        Map<String, String> erreurs = new LinkedHashMap<>();
        if (!numero.matches("[A-Za-z0-9/_-]{3,50}")) {
            erreurs.put("numero", "Utilisez 3 à 50 lettres, chiffres, tirets, / ou _.");
        }
        if (clientNom.length() < 2 || clientNom.length() > 100) {
            erreurs.put("clientNom", "Le nom du client doit contenir entre 2 et 100 caractères.");
        }
        if (typeAssurance.length() < 2 || typeAssurance.length() > 80) {
            erreurs.put("typeAssurance", "Le type d'assurance est obligatoire.");
        }

        LocalDate debut = lireDate(dateDebut, "dateDebut", erreurs);
        LocalDate fin = lireDate(dateFin, "dateFin", erreurs);
        if (debut != null && fin != null && !fin.isAfter(debut)) {
            erreurs.put("dateFin", "La date de fin doit être postérieure à la date de début.");
        }

        try {
            BigDecimal valeur = getPrimeValeur();
            if (valeur.signum() <= 0 || valeur.scale() > 2) {
                erreurs.put("prime", "La prime doit être positive avec au maximum 2 décimales.");
            }
        } catch (NumberFormatException exception) {
            erreurs.put("prime", "Saisissez un montant valide, par exemple 750,00.");
        }
        return erreurs;
    }

    public String getNumero() { return numero; }
    public String getClientNom() { return clientNom; }
    public String getTypeAssurance() { return typeAssurance; }
    public String getDateDebut() { return dateDebut; }
    public String getDateFin() { return dateFin; }
    public String getPrime() { return prime; }
    public String getGaranties() { return garanties; }
    public LocalDate getDateDebutValeur() { return LocalDate.parse(dateDebut); }
    public LocalDate getDateFinValeur() { return LocalDate.parse(dateFin); }
    public BigDecimal getPrimeValeur() { return new BigDecimal(prime.replace(',', '.')); }

    public List<String> getGarantiesValeurs() {
        if (garanties.isBlank()) return List.of();
        List<String> resultat = new ArrayList<>();
        for (String garantie : garanties.split(",")) {
            String valeur = garantie.trim();
            if (!valeur.isBlank() && resultat.stream().noneMatch(valeur::equalsIgnoreCase)) {
                resultat.add(valeur);
            }
        }
        return List.copyOf(resultat);
    }

    private static LocalDate lireDate(String valeur, String champ, Map<String, String> erreurs) {
        try {
            return LocalDate.parse(valeur);
        } catch (DateTimeParseException exception) {
            erreurs.put(champ, "Saisissez une date valide.");
            return null;
        }
    }

    private static String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }
}
