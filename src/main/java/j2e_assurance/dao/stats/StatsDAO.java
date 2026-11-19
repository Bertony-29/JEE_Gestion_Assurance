package j2e_assurance.dao.stats;

import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Requêtes d'agrégation du tableau de bord (module P5).
 *
 * Chaque méthode exécute en SQL natif ({@code createNativeQuery}) une requête du fichier
 * {@code stats.sql}, dont le code (C1, K3, F4, I2...) est rappelé en commentaire. Les calculs
 * sont faits par PostgreSQL : on ne charge jamais une table entière en Java. Les séries
 * mensuelles ont toujours 12 points (mois sans donnée à 0, grâce à {@code generate_series}),
 * et un taux dont le dénominateur vaut 0 vaut {@code null}.
 */
public class StatsDAO {

    /** Fournit un EntityManager neuf à chaque appel (JPAUtil en production, base de test sinon). */
    private final Supplier<EntityManager> fournisseurEm;

    /**
     * DAO branché sur la base de l'application ({@link JPAUtil#getEntityManager()}).
     */
    public StatsDAO() {
        this.fournisseurEm = JPAUtil::getEntityManager;
    }

    /**
     * DAO branché sur une autre base, par exemple la base locale des tests.
     *
     * @param emf fabrique d'EntityManager à utiliser
     */
    public StatsDAO(EntityManagerFactory emf) {
        this.fournisseurEm = emf::createEntityManager;
    }

    // ---------------------------------------------------------------- requêtes

    /** C1 : clients total, actifs, inactifs. */
    private static final String C1_NOMBRE_CLIENTS = """
            SELECT
                COUNT(*)                                   AS total_clients,
                COUNT(*) FILTER (WHERE u.actif)            AS clients_actifs,
                COUNT(*) FILTER (WHERE NOT u.actif)        AS clients_inactifs
            FROM utilisateurs u
            JOIN roles r ON r.id = u.role_id
            WHERE r.libelle = 'CLIENT'
            """;

    /** C2 : nouveaux clients par mois, 12 derniers mois. */
    private static final String C2_NOUVEAUX_CLIENTS_PAR_MOIS = """
            WITH mois AS (
                SELECT generate_series(
                    date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
                    date_trunc('month', CURRENT_DATE),
                    INTERVAL '1 month'
                )::date AS debut_mois
            )
            SELECT
                to_char(m.debut_mois, 'YYYY-MM')           AS mois,
                COUNT(u.id)                                AS nouveaux_clients
            FROM mois m
            LEFT JOIN utilisateurs u
                   ON date_trunc('month', u.date_inscription) = m.debut_mois
                  AND u.role_id = (SELECT id FROM roles WHERE libelle = 'CLIENT')
            GROUP BY m.debut_mois
            ORDER BY m.debut_mois
            """;

    /** C5 : clients par type d'assurance (un client compté une fois par type). */
    private static final String C5_CLIENTS_PAR_TYPE = """
            SELECT
                t.nom                                      AS type_assurance,
                COUNT(DISTINCT c.client_id)                AS nb_clients
            FROM types_assurance t
            LEFT JOIN contrats c ON c.type_assurance_id = t.id
            GROUP BY t.id, t.nom
            ORDER BY t.nom
            """;

    /** K1 : contrats par statut. */
    private static final String K1_CONTRATS_PAR_STATUT = """
            SELECT statut, COUNT(*) AS nb
            FROM contrats
            GROUP BY statut
            ORDER BY statut
            """;

    /** K2 : contrats par type d'assurance (tous statuts, puis actifs). */
    private static final String K2_CONTRATS_PAR_TYPE = """
            SELECT
                t.nom                                      AS type_assurance,
                COUNT(c.id)                                AS nb_contrats,
                COUNT(c.id) FILTER (WHERE c.statut = 'ACTIF') AS nb_actifs
            FROM types_assurance t
            LEFT JOIN contrats c ON c.type_assurance_id = t.id
            GROUP BY t.id, t.nom
            ORDER BY nb_contrats DESC, t.nom
            """;

    /** K3 : nouveaux contrats par mois (sur date_debut), 12 derniers mois. */
    private static final String K3_CONTRATS_PAR_MOIS = """
            WITH mois AS (
                SELECT generate_series(
                    date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
                    date_trunc('month', CURRENT_DATE),
                    INTERVAL '1 month'
                )::date AS debut_mois
            )
            SELECT
                to_char(m.debut_mois, 'YYYY-MM')           AS mois,
                COUNT(c.id)                                AS nouveaux_contrats
            FROM mois m
            LEFT JOIN contrats c ON date_trunc('month', c.date_debut) = m.debut_mois
            GROUP BY m.debut_mois
            ORDER BY m.debut_mois
            """;

    /** K4 : prime moyenne, minimale et maximale par type d'assurance. */
    private static final String K4_PRIME_PAR_TYPE = """
            SELECT
                t.nom                                      AS type_assurance,
                ROUND(AVG(c.prime), 2)                     AS prime_moyenne,
                MIN(c.prime)                               AS prime_min,
                MAX(c.prime)                               AS prime_max
            FROM contrats c
            JOIN types_assurance t ON t.id = c.type_assurance_id
            GROUP BY t.id, t.nom
            ORDER BY t.nom
            """;

    /** K7 : contrats actifs, expirés, résiliés. */
    private static final String K7_COMPTEURS_CONTRATS = """
            SELECT
                COUNT(*) FILTER (WHERE statut = 'ACTIF')   AS actifs,
                COUNT(*) FILTER (WHERE statut = 'EXPIRE')  AS expires,
                COUNT(*) FILTER (WHERE statut = 'RESILIE') AS resilies
            FROM contrats
            """;

    /** F1 : primes annuelles attendues (contrats actifs). */
    private static final String F1_PRIMES_ATTENDUES = """
            SELECT COALESCE(SUM(prime), 0) AS primes_annuelles_attendues
            FROM contrats
            WHERE statut = 'ACTIF'
            """;

    /** F2 : nombre et montant des paiements par statut. */
    private static final String F2_PAIEMENTS_PAR_STATUT = """
            SELECT
                statut,
                COUNT(*)                                   AS nb,
                COALESCE(SUM(montant), 0)                  AS total
            FROM paiements
            GROUP BY statut
            ORDER BY statut
            """;

    /** F3 : encaissé par mois (paiements PAYE, sur date_paiement), 12 derniers mois. */
    private static final String F3_ENCAISSE_PAR_MOIS = """
            WITH mois AS (
                SELECT generate_series(
                    date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
                    date_trunc('month', CURRENT_DATE),
                    INTERVAL '1 month'
                )::date AS debut_mois
            )
            SELECT
                to_char(m.debut_mois, 'YYYY-MM')           AS mois,
                COALESCE(SUM(p.montant), 0)                AS encaisse
            FROM mois m
            LEFT JOIN paiements p
                   ON p.statut = 'PAYE'
                  AND date_trunc('month', p.date_paiement) = m.debut_mois
            GROUP BY m.debut_mois
            ORDER BY m.debut_mois
            """;

    /** F4 : taux de recouvrement des échéances échues = payé / (payé + en retard). */
    private static final String F4_TAUX_RECOUVREMENT = """
            SELECT
                COALESCE(SUM(montant) FILTER (WHERE statut = 'PAYE'), 0)      AS paye,
                COALESCE(SUM(montant) FILTER (WHERE statut = 'EN_RETARD'), 0) AS en_retard,
                CASE
                    WHEN SUM(montant) FILTER (WHERE statut IN ('PAYE', 'EN_RETARD')) > 0
                    THEN ROUND(
                        100.0 * SUM(montant) FILTER (WHERE statut = 'PAYE')
                              / SUM(montant) FILTER (WHERE statut IN ('PAYE', 'EN_RETARD')), 1)
                    ELSE NULL
                END                                                             AS taux_recouvrement_pct
            FROM paiements
            WHERE date_echeance < CURRENT_DATE
              AND statut IN ('PAYE', 'EN_RETARD')
            """;

    /** F5 : sinistres indemnisés, nombre et total. */
    private static final String F5_INDEMNISATIONS = """
            SELECT
                COUNT(*)                                   AS nb_sinistres_indemnises,
                COALESCE(SUM(montant_indemnisation), 0)    AS total_indemnise
            FROM sinistres
            WHERE statut = 'INDEMNISE'
            """;

    /** F6 : indemnisations par mois (sur date_declaration), 12 derniers mois. */
    private static final String F6_INDEMNISATIONS_PAR_MOIS = """
            WITH mois AS (
                SELECT generate_series(
                    date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
                    date_trunc('month', CURRENT_DATE),
                    INTERVAL '1 month'
                )::date AS debut_mois
            )
            SELECT
                to_char(m.debut_mois, 'YYYY-MM')           AS mois,
                COALESCE(SUM(s.montant_indemnisation), 0)  AS indemnise
            FROM mois m
            LEFT JOIN sinistres s
                   ON s.statut = 'INDEMNISE'
                  AND date_trunc('month', s.date_declaration) = m.debut_mois
            GROUP BY m.debut_mois
            ORDER BY m.debut_mois
            """;

    /** F7 : résultat technique = encaissé moins indemnisé, toutes périodes. */
    private static final String F7_RESULTAT_TECHNIQUE = """
            SELECT
                (SELECT COALESCE(SUM(montant), 0) FROM paiements WHERE statut = 'PAYE')                 AS encaisse,
                (SELECT COALESCE(SUM(montant_indemnisation), 0) FROM sinistres WHERE statut = 'INDEMNISE') AS indemnise,
                (SELECT COALESCE(SUM(montant), 0) FROM paiements WHERE statut = 'PAYE')
              - (SELECT COALESCE(SUM(montant_indemnisation), 0) FROM sinistres WHERE statut = 'INDEMNISE') AS resultat
            """;

    /** F8 : paiements en retard par client (liste de relance). */
    private static final String F8_RETARDS_PAR_CLIENT = """
            SELECT
                u.id AS client_id, u.nom, u.prenom, u.email,
                COUNT(p.id)                                AS nb_en_retard,
                SUM(p.montant)                             AS montant_en_retard,
                MIN(p.date_echeance)                       AS plus_ancienne_echeance
            FROM paiements p
            JOIN contrats c     ON c.id = p.contrat_id
            JOIN utilisateurs u ON u.id = c.client_id
            WHERE p.statut = 'EN_RETARD'
            GROUP BY u.id, u.nom, u.prenom, u.email
            ORDER BY montant_en_retard DESC
            """;

    /** F9 : passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée. */
    private static final String F9_MISE_A_JOUR_RETARDS = """
            UPDATE paiements
            SET statut = 'EN_RETARD'
            WHERE statut = 'EN_ATTENTE' AND date_echeance < CURRENT_DATE
            """;

    /** I1 : taux de résiliation des contrats commencés dans les 12 mois. */
    private static final String I1_TAUX_RESILIATION = """
            SELECT
                COUNT(*) FILTER (WHERE statut = 'RESILIE') AS resilies,
                COUNT(*)                                   AS commences_12_mois,
                CASE WHEN COUNT(*) > 0
                     THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut = 'RESILIE') / COUNT(*), 1)
                     ELSE NULL END                          AS taux_resiliation_pct
            FROM contrats
            WHERE date_debut >= CURRENT_DATE - INTERVAL '12 months'
            """;

    /** I2 : taux de paiements en retard = EN_RETARD / (EN_ATTENTE + EN_RETARD + PAYE). */
    private static final String I2_TAUX_RETARD = """
            SELECT
                COUNT(*) FILTER (WHERE statut = 'EN_RETARD')                          AS en_retard,
                COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')) AS total_non_annules,
                CASE WHEN COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')) > 0
                     THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut = 'EN_RETARD')
                                / COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')), 1)
                     ELSE NULL END                                                     AS taux_retard_pct
            FROM paiements
            """;

    /** I3 : taux d'acceptation des sinistres = (ACCEPTE + INDEMNISE) / (ACCEPTE + INDEMNISE + REFUSE). */
    private static final String I3_TAUX_ACCEPTATION = """
            SELECT
                COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE'))           AS acceptes,
                COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')) AS tranches,
                CASE WHEN COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')) > 0
                     THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE'))
                                / COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')), 1)
                     ELSE NULL END                                                    AS taux_acceptation_pct
            FROM sinistres
            """;

    /** I4 : ratio sinistres / primes sur 12 mois = indemnisations / encaissé. */
    private static final String I4_RATIO_SINISTRES_PRIMES = """
            SELECT
                i.indemnise,
                e.encaisse,
                CASE WHEN e.encaisse > 0 THEN ROUND(100.0 * i.indemnise / e.encaisse, 1) ELSE NULL END AS ratio_pct
            FROM (SELECT COALESCE(SUM(montant_indemnisation), 0) AS indemnise
                  FROM sinistres
                  WHERE statut = 'INDEMNISE'
                    AND date_declaration >= CURRENT_DATE - INTERVAL '12 months') i,
                 (SELECT COALESCE(SUM(montant), 0) AS encaisse
                  FROM paiements
                  WHERE statut = 'PAYE'
                    AND date_paiement >= CURRENT_DATE - INTERVAL '12 months') e
            """;

    // ---------------------------------------------------------------- tableau de bord

    /**
     * Construit le tableau de bord commun à l'agent et à l'administrateur : met d'abord à jour
     * les retards (F9) pour que les chiffres soient justes, puis lance les requêtes affichées.
     *
     * @return compteurs, séries et liste de relance, sans les indicateurs de performance
     */
    public TableauDeBord tableauDeBord() {
        mettreAJourRetards();
        TableauDeBord t = new TableauDeBord();
        t.clients = nombreClients();
        t.contrats = compteursContrats();
        t.primesAnnuellesAttendues = primesAnnuellesAttendues();
        t.indemnisations = indemnisations();
        t.resultatTechnique = resultatTechnique();
        t.tauxRecouvrement = tauxRecouvrement();
        t.retardsParClient = retardsParClient();
        t.nouveauxClientsParMois = nouveauxClientsParMois();
        t.clientsParType = clientsParType();
        t.contratsParStatut = contratsParStatut();
        t.contratsParMois = contratsParMois();
        t.encaisseParMois = encaisseParMois();
        t.montantsParStatutPaiement = montantsParStatutPaiement();
        return t;
    }

    /**
     * Ajoute au tableau de bord les quatre indicateurs de performance (I1 à I4) et la prime
     * moyenne par type, réservés à l'administrateur.
     *
     * @param t tableau de bord déjà construit par {@link #tableauDeBord()}
     */
    public void ajouterIndicateurs(TableauDeBord t) {
        t.tauxResiliation = tauxResiliation();
        t.tauxRetard = tauxRetard();
        t.tauxAcceptationSinistres = tauxAcceptationSinistres();
        t.ratioSinistresPrimes = ratioSinistresPrimes();
        t.primeMoyenneParType = primeMoyenneParType();
    }

    /**
     * F9 : passe {@code EN_RETARD} les paiements {@code EN_ATTENTE} dont l'échéance est dépassée,
     * dans une transaction. Sans effet si c'est déjà fait (on peut l'appeler à chaque affichage).
     *
     * @return nombre de paiements passés en retard
     */
    public int mettreAJourRetards() {
        EntityManager em = fournisseurEm.get();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            int nb = em.createNativeQuery(F9_MISE_A_JOUR_RETARDS).executeUpdate();
            tx.commit();
            return nb;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // ---------------------------------------------------------------- clients

    /** C1 : clés {@code total_clients}, {@code clients_actifs}, {@code clients_inactifs}. */
    public Map<String, BigDecimal> nombreClients() {
        return uneLigne(C1_NOMBRE_CLIENTS);
    }

    /** C2 : nouveaux clients par mois, 12 points {@code yyyy-MM}. */
    public List<PointSerie> nouveauxClientsParMois() {
        return serie(C2_NOUVEAUX_CLIENTS_PAR_MOIS, 1);
    }

    /** C5 : nombre de clients par type d'assurance (types sans client à 0). */
    public List<PointSerie> clientsParType() {
        return serie(C5_CLIENTS_PAR_TYPE, 1);
    }

    // ---------------------------------------------------------------- contrats

    /** K1 : nombre de contrats par statut. */
    public List<PointSerie> contratsParStatut() {
        return serie(K1_CONTRATS_PAR_STATUT, 1);
    }

    /** K2 : nombre de contrats par type d'assurance, tous statuts confondus. */
    public List<PointSerie> contratsParType() {
        return serie(K2_CONTRATS_PAR_TYPE, 1);
    }

    /** K3 : nouveaux contrats par mois (date de début), 12 points {@code yyyy-MM}. */
    public List<PointSerie> contratsParMois() {
        return serie(K3_CONTRATS_PAR_MOIS, 1);
    }

    /** K4 : prime annuelle moyenne par type d'assurance (arrondie au centime par la requête). */
    public List<PointSerie> primeMoyenneParType() {
        return serie(K4_PRIME_PAR_TYPE, 1);
    }

    /** K7 : clés {@code actifs}, {@code expires}, {@code resilies}. */
    public Map<String, BigDecimal> compteursContrats() {
        return uneLigne(K7_COMPTEURS_CONTRATS);
    }

    // ---------------------------------------------------------------- financier

    /** F1 : somme des primes annuelles des contrats actifs (0 s'il n'y en a pas). */
    public BigDecimal primesAnnuellesAttendues() {
        return uneLigne(F1_PRIMES_ATTENDUES).get("primes_annuelles_attendues");
    }

    /** F2 : montant total des paiements par statut. */
    public List<PointSerie> montantsParStatutPaiement() {
        return serie(F2_PAIEMENTS_PAR_STATUT, 2);
    }

    /** F3 : montant encaissé par mois, 12 points {@code yyyy-MM}. */
    public List<PointSerie> encaisseParMois() {
        return serie(F3_ENCAISSE_PAR_MOIS, 1);
    }

    /** F4 : taux de recouvrement en pourcentage (une décimale), {@code null} si aucune échéance échue. */
    public BigDecimal tauxRecouvrement() {
        return uneLigne(F4_TAUX_RECOUVREMENT).get("taux_recouvrement_pct");
    }

    /** F5 : clés {@code nb_sinistres_indemnises}, {@code total_indemnise}. */
    public Map<String, BigDecimal> indemnisations() {
        return uneLigne(F5_INDEMNISATIONS);
    }

    /** F6 : montant indemnisé par mois de déclaration, 12 points {@code yyyy-MM}. */
    public List<PointSerie> indemnisationsParMois() {
        return serie(F6_INDEMNISATIONS_PAR_MOIS, 1);
    }

    /** F7 : clés {@code encaisse}, {@code indemnise}, {@code resultat}. */
    public Map<String, BigDecimal> resultatTechnique() {
        return uneLigne(F7_RESULTAT_TECHNIQUE);
    }

    /**
     * F8 : une ligne par client ayant des paiements en retard, du plus gros montant au plus petit.
     * Clés : {@code client_id}, {@code nom}, {@code prenom}, {@code email}, {@code nb_en_retard},
     * {@code montant_en_retard}, {@code plus_ancienne_echeance}.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> retardsParClient() {
        EntityManager em = fournisseurEm.get();
        try {
            List<Tuple> lignes = em.createNativeQuery(F8_RETARDS_PAR_CLIENT, Tuple.class).getResultList();
            List<Map<String, Object>> resultat = new ArrayList<>();
            for (Tuple ligne : lignes) {
                Map<String, Object> valeurs = new LinkedHashMap<>();
                for (TupleElement<?> colonne : ligne.getElements()) {
                    valeurs.put(colonne.getAlias(), ligne.get(colonne));
                }
                resultat.add(valeurs);
            }
            return resultat;
        } finally {
            em.close();
        }
    }

    // ---------------------------------------------------------------- indicateurs admin

    /** I1 : taux de résiliation en pourcentage, {@code null} si aucun contrat commencé sur 12 mois. */
    public BigDecimal tauxResiliation() {
        return uneLigne(I1_TAUX_RESILIATION).get("taux_resiliation_pct");
    }

    /** I2 : taux de paiements en retard en pourcentage, {@code null} s'il n'y a aucun paiement. */
    public BigDecimal tauxRetard() {
        return uneLigne(I2_TAUX_RETARD).get("taux_retard_pct");
    }

    /** I3 : taux d'acceptation des sinistres en pourcentage, {@code null} si aucun n'est tranché. */
    public BigDecimal tauxAcceptationSinistres() {
        return uneLigne(I3_TAUX_ACCEPTATION).get("taux_acceptation_pct");
    }

    /** I4 : ratio sinistres / primes sur 12 mois en pourcentage, {@code null} si rien n'est encaissé. */
    public BigDecimal ratioSinistresPrimes() {
        return uneLigne(I4_RATIO_SINISTRES_PRIMES).get("ratio_pct");
    }

    // ---------------------------------------------------------------- outils

    /**
     * Exécute une requête qui renvoie plusieurs lignes et en fait une série : la première colonne
     * donne le libellé, la colonne {@code colonneValeur} (comptée à partir de 0) donne la valeur.
     */
    @SuppressWarnings("unchecked")
    private List<PointSerie> serie(String sql, int colonneValeur) {
        EntityManager em = fournisseurEm.get();
        try {
            List<Object[]> lignes = em.createNativeQuery(sql).getResultList();
            List<PointSerie> points = new ArrayList<>();
            for (Object[] ligne : lignes) {
                points.add(new PointSerie(String.valueOf(ligne[0]), enDecimal(ligne[colonneValeur])));
            }
            return points;
        } finally {
            em.close();
        }
    }

    /**
     * Exécute une requête qui renvoie une seule ligne et range chaque colonne sous son alias SQL
     * (par exemple {@code taux_retard_pct}). Une colonne {@code NULL} donne {@code null}.
     */
    private Map<String, BigDecimal> uneLigne(String sql) {
        EntityManager em = fournisseurEm.get();
        try {
            Tuple ligne = (Tuple) em.createNativeQuery(sql, Tuple.class).getSingleResult();
            Map<String, BigDecimal> valeurs = new LinkedHashMap<>();
            for (TupleElement<?> colonne : ligne.getElements()) {
                valeurs.put(colonne.getAlias(), enDecimal(ligne.get(colonne)));
            }
            return valeurs;
        } finally {
            em.close();
        }
    }

    /** Convertit un nombre renvoyé par PostgreSQL (COUNT donne un Long, SUM un BigDecimal) en BigDecimal. */
    private static BigDecimal enDecimal(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(valeur.toString());
    }
}
