package j2e_assurance.dto.contrat;

import j2e_assurance.util.ValidationUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Saisie d'un formulaire de contrat (création, modification, renouvellement). Garde les valeurs
 * brutes pour le réaffichage et donne, après validation, les valeurs converties.
 * Clés d'erreur : {@code clientId}, {@code typeId}, {@code dateDebut}, {@code dateFin},
 * {@code prime}, {@code garantieIds}.
 */
public class FormulaireContrat {

    private final String clientId;
    private final String typeId;
    private final String dateDebut;
    private final String dateFin;
    private final String prime;
    private final List<String> garantieIds;

    private Long clientIdValeur;
    private Long typeIdValeur;
    private LocalDate dateDebutValeur;
    private LocalDate dateFinValeur;
    private BigDecimal primeValeur;
    private final Set<Long> garantieIdsValeur = new LinkedHashSet<>();

    /**
     * @param clientId    identifiant du client (création seulement)
     * @param typeId      identifiant du type (création seulement)
     * @param dateDebut   date de début AAAA-MM-JJ
     * @param dateFin     date de fin AAAA-MM-JJ
     * @param prime       prime annuelle
     * @param garantieIds identifiants des garanties cochées (peut être null)
     */
    public FormulaireContrat(String clientId, String typeId, String dateDebut, String dateFin,
                       String prime, String[] garantieIds) {
        this.clientId = nettoyer(clientId);
        this.typeId = nettoyer(typeId);
        this.dateDebut = nettoyer(dateDebut);
        this.dateFin = nettoyer(dateFin);
        this.prime = nettoyer(prime);
        List<String> ids = new ArrayList<>();
        if (garantieIds != null) {
            for (String id : garantieIds) {
                ids.add(nettoyer(id));
            }
        }
        this.garantieIds = Collections.unmodifiableList(ids);
    }

    /**
     * Valide une création : client, type, période, prime et garanties.
     *
     * @return les erreurs par champ, vide si tout est valide
     */
    public Map<String, String> validerCreation() {
        Map<String, String> erreurs = new LinkedHashMap<>();
        clientIdValeur = ValidationUtil.identifiant(clientId, "clientId", erreurs);
        typeIdValeur = ValidationUtil.identifiant(typeId, "typeId", erreurs);
        validerPeriodeEtPrime(erreurs);
        for (String id : garantieIds) {
            Long valeur = ValidationUtil.identifiant(id, "garantieIds", erreurs);
            if (valeur != null) {
                garantieIdsValeur.add(valeur);
            }
        }
        if (garantieIdsValeur.isEmpty()) {
            erreurs.putIfAbsent("garantieIds", "Choisissez au moins une garantie.");
        }
        return erreurs;
    }

    /**
     * Valide une modification ou un renouvellement : période et prime.
     *
     * @return les erreurs par champ, vide si tout est valide
     */
    public Map<String, String> validerPeriodeEtPrime() {
        Map<String, String> erreurs = new LinkedHashMap<>();
        validerPeriodeEtPrime(erreurs);
        return erreurs;
    }

    private void validerPeriodeEtPrime(Map<String, String> erreurs) {
        dateDebutValeur = ValidationUtil.date(dateDebut, "dateDebut", erreurs);
        dateFinValeur = ValidationUtil.date(dateFin, "dateFin", erreurs);
        if (dateDebutValeur != null && dateFinValeur != null && !dateFinValeur.isAfter(dateDebutValeur)) {
            erreurs.put("dateFin", "La date de fin doit être postérieure à la date de début.");
            dateFinValeur = null;
        }
        primeValeur = ValidationUtil.decimalPositif(prime, "prime", erreurs);
        if (primeValeur != null && primeValeur.compareTo(new BigDecimal("9999999999.99")) > 0) {
            erreurs.put("prime", "La prime est trop élevée.");
            primeValeur = null;
        }
    }

    /**
     * Vrai si la garantie d'identifiant donné est cochée (réaffichage du formulaire).
     *
     * @param id identifiant de garantie
     * @return vrai si cochée
     */
    public boolean estCochee(Long id) {
        return id != null && garantieIds.contains(String.valueOf(id));
    }

    private static String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    /** @return saisie brute du client */
    public String getClientId() { return clientId; }

    /** @return saisie brute du type */
    public String getTypeId() { return typeId; }

    /** @return saisie brute de la date de début */
    public String getDateDebut() { return dateDebut; }

    /** @return saisie brute de la date de fin */
    public String getDateFin() { return dateFin; }

    /** @return saisie brute de la prime */
    public String getPrime() { return prime; }

    /** @return identifiants bruts des garanties cochées */
    public List<String> getGarantieIds() { return garantieIds; }

    /** @return client converti (après validation) */
    public Long getClientIdValeur() { return clientIdValeur; }

    /** @return type converti (après validation) */
    public Long getTypeIdValeur() { return typeIdValeur; }

    /** @return date de début convertie (après validation) */
    public LocalDate getDateDebutValeur() { return dateDebutValeur; }

    /** @return date de fin convertie (après validation) */
    public LocalDate getDateFinValeur() { return dateFinValeur; }

    /** @return prime convertie (après validation) */
    public BigDecimal getPrimeValeur() { return primeValeur; }

    /** @return garanties converties, sans doublon (après validation) */
    public Set<Long> getGarantieIdsValeur() { return garantieIdsValeur; }
}
