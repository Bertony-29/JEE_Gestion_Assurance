package j2e_assurance.repository.stats;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Résultats du tableau de bord, regroupés pour la vue : compteurs, séries des graphiques et
 * liste de relance. Rempli par {@link StatsRepository} (même paquet), lu par la vue grâce aux getters
 * (par exemple {@code ${tableau.contrats.actifs}}).
 *
 * Les indicateurs de performance (taux, ratio, prime moyenne par type) restent {@code null}
 * tant que {@link StatsRepository#ajouterIndicateurs(TableauDeBord)} n'a pas été appelée (page agent).
 */
public class TableauDeBord {

    // Compteurs (clé = alias SQL de la requête, voir StatsRepository).
    Map<String, BigDecimal> clients;
    Map<String, BigDecimal> contrats;
    BigDecimal primesAnnuellesAttendues;
    Map<String, BigDecimal> indemnisations;
    Map<String, BigDecimal> resultatTechnique;
    BigDecimal tauxRecouvrement;

    // Liste de relance (F8).
    List<Map<String, Object>> retardsParClient;

    // Séries des graphiques.
    List<PointSerie> nouveauxClientsParMois;
    List<PointSerie> clientsParType;
    List<PointSerie> contratsParStatut;
    List<PointSerie> contratsParMois;
    List<PointSerie> encaisseParMois;
    List<PointSerie> montantsParStatutPaiement;
    List<PointSerie> contratsParType;
    List<PointSerie> indemnisationsParMois;

    // Indicateurs de performance, réservés à l'administrateur.
    BigDecimal tauxResiliation;
    BigDecimal tauxRetard;
    BigDecimal tauxAcceptationSinistres;
    BigDecimal ratioSinistresPrimes;
    List<PointSerie> primeMoyenneParType;

    /**
     * Transforme une série en tableau JSON lisible par {@code JSON.parse}, par exemple
     * {@code [{"libelle":"2026-01","valeur":12.5}]}. Écrit à la main, sans bibliothèque :
     * les libellés sont des mois, des statuts ou des noms de types d'assurance.
     *
     * @param serie points à convertir (une liste vide donne {@code []})
     * @return le texte JSON, à placer tel quel dans un bloc {@code <script type="application/json">}
     */
    public static String enJson(List<PointSerie> serie) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < serie.size(); i++) {
            PointSerie point = serie.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"libelle\":\"").append(echapper(point.libelle())).append("\",\"valeur\":");
            json.append(point.valeur() == null ? "null" : point.valeur().toPlainString());
            json.append('}');
        }
        return json.append(']').toString();
    }

    /**
     * Échappe un libellé pour une chaîne JSON : antislash et guillemet sont précédés d'un antislash,
     * et le chevron {@code <} devient la séquence JSON antislash, u, 003c (le même caractère pour
     * {@code JSON.parse}) pour qu'un nom contenant {@code </script>}
     * ne puisse pas fermer le bloc de données de la page.
     */
    private static String echapper(String texte) {
        if (texte == null) {
            return "";
        }
        return texte.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("<", "\\u003c");
    }

    /** @return clés {@code total_clients}, {@code clients_actifs}, {@code clients_inactifs} */
    public Map<String, BigDecimal> getClients() {
        return clients;
    }

    /** @return clés {@code actifs}, {@code expires}, {@code resilies} */
    public Map<String, BigDecimal> getContrats() {
        return contrats;
    }

    /** @return somme des primes annuelles des contrats actifs */
    public BigDecimal getPrimesAnnuellesAttendues() {
        return primesAnnuellesAttendues;
    }

    /** @return clés {@code nb_sinistres_indemnises}, {@code total_indemnise} */
    public Map<String, BigDecimal> getIndemnisations() {
        return indemnisations;
    }

    /** @return clés {@code encaisse}, {@code indemnise}, {@code resultat} */
    public Map<String, BigDecimal> getResultatTechnique() {
        return resultatTechnique;
    }

    /** @return taux de recouvrement en pourcentage, ou {@code null} */
    public BigDecimal getTauxRecouvrement() {
        return tauxRecouvrement;
    }

    /** @return une ligne par client en retard (voir {@link StatsRepository#retardsParClient()}) */
    public List<Map<String, Object>> getRetardsParClient() {
        return retardsParClient;
    }

    /** @return nouveaux clients par mois (12 points) */
    public List<PointSerie> getNouveauxClientsParMois() {
        return nouveauxClientsParMois;
    }

    /** @return nombre de clients par type d'assurance */
    public List<PointSerie> getClientsParType() {
        return clientsParType;
    }

    /** @return nombre de contrats par statut */
    public List<PointSerie> getContratsParStatut() {
        return contratsParStatut;
    }

    /** @return nouveaux contrats par mois (12 points) */
    public List<PointSerie> getContratsParMois() {
        return contratsParMois;
    }

    /** @return montant encaissé par mois (12 points) */
    public List<PointSerie> getEncaisseParMois() {
        return encaisseParMois;
    }

    /** @return montant total des paiements par statut */
    public List<PointSerie> getMontantsParStatutPaiement() {
        return montantsParStatutPaiement;
    }

    /** @return nombre de contrats par type d'assurance, tous statuts confondus */
    public List<PointSerie> getContratsParType() {
        return contratsParType;
    }

    /** @return montant indemnisé par mois de déclaration (12 points) */
    public List<PointSerie> getIndemnisationsParMois() {
        return indemnisationsParMois;
    }

    /** @return taux de résiliation en pourcentage, ou {@code null} */
    public BigDecimal getTauxResiliation() {
        return tauxResiliation;
    }

    /** @return taux de paiements en retard en pourcentage, ou {@code null} */
    public BigDecimal getTauxRetard() {
        return tauxRetard;
    }

    /** @return taux d'acceptation des sinistres en pourcentage, ou {@code null} */
    public BigDecimal getTauxAcceptationSinistres() {
        return tauxAcceptationSinistres;
    }

    /** @return ratio sinistres / primes sur 12 mois en pourcentage, ou {@code null} */
    public BigDecimal getRatioSinistresPrimes() {
        return ratioSinistresPrimes;
    }

    /** @return prime annuelle moyenne par type d'assurance */
    public List<PointSerie> getPrimeMoyenneParType() {
        return primeMoyenneParType;
    }
}
