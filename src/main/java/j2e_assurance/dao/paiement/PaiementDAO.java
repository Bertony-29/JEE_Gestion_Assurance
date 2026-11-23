package j2e_assurance.dao.paiement;

import j2e_assurance.dao.contrat.ContratDAO;
import j2e_assurance.dao.typeassurance.TypeAssuranceDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Requêtes sur les paiements (module P5). Les règles (règlement, annulation, génération de
 * l'échéancier, totaux) sont dans {@code PaiementService}, qui appelle ce DAO.
 *
 * Les lectures ouvrent leur propre {@link EntityManager} et le ferment avant de rendre la main :
 * les paiements renvoyés sont détachés. Les lectures destinées aux JSP chargent donc le contrat
 * et le client par {@code JOIN FETCH} (sinon chargement paresseux hors session).
 * Les requêtes d'écriture reçoivent l'EntityManager du service, dont la transaction est déjà ouverte.
 *
 * Ce DAO n'hérite pas du {@code GenericDAO} du groupe : celui-ci garde un seul EntityManager
 * reçu à la construction, alors qu'ici chaque lecture ouvre et ferme le sien.
 */
public class PaiementDAO {

    /** Filtre « tous les paiements ». */
    public static final String FILTRE_TOUT = "tout";
    /** Filtre « paiements effectués » (PAYE). */
    public static final String FILTRE_EFFECTUES = "effectues";
    /** Filtre « paiements en attente » (EN_ATTENTE et EN_RETARD). */
    public static final String FILTRE_ATTENTE = "attente";
    /** Filtre « échéances à venir » (EN_ATTENTE dans les 30 prochains jours). */
    public static final String FILTRE_ECHEANCES = "echeances";
    /** Liste blanche des filtres acceptés par les écrans. */
    public static final String[] FILTRES = {FILTRE_TOUT, FILTRE_EFFECTUES, FILTRE_ATTENTE, FILTRE_ECHEANCES};

    /**
     * Filtre demandé dans l'adresse, s'il fait partie de {@link #FILTRES}.
     *
     * @param valeur paramètre {@code filtre} de la requête, éventuellement absent
     * @param defaut filtre retenu quand la valeur est absente ou inconnue
     * @return le filtre à appliquer
     */
    public static String lireFiltre(String valeur, String defaut) {
        String filtre = ValidationUtil.dansListe(valeur, "filtre", new HashMap<>(), FILTRES);
        return filtre != null ? filtre : defaut;
    }

    /** Horizon du filtre « échéances », en jours. */
    public static final int JOURS_ECHEANCES = 30;

    private static final List<StatutPaiement> STATUTS_DUS =
            List.of(StatutPaiement.EN_ATTENTE, StatutPaiement.EN_RETARD);

    /** Début commun des requêtes de liste : paiement, contrat, client et type chargés en une fois. */
    private static final String SELECT_AVEC_CONTRAT =
            "SELECT p FROM Paiement p JOIN FETCH p.contrat c JOIN FETCH c.client";

    /** Fournit un EntityManager neuf à chaque appel (JPAUtil en production, base de test sinon). */
    private final Supplier<EntityManager> fournisseurEm;

    /**
     * DAO branché sur la base de l'application ({@link JPAUtil#getEntityManager()}).
     */
    public PaiementDAO() {
        this.fournisseurEm = JPAUtil::getEntityManager;
    }

    /**
     * DAO branché sur une autre base, par exemple la base locale des tests.
     *
     * @param emf fabrique d'EntityManager à utiliser
     */
    public PaiementDAO(EntityManagerFactory emf) {
        this.fournisseurEm = emf::createEntityManager;
    }

    // ----- Lectures -----

    /**
     * Paiement par son identifiant (sans son contrat).
     *
     * @param id identifiant du paiement
     * @return le paiement, ou {@code null} s'il n'existe pas
     */
    public Paiement trouverParId(Long id) {
        return lire(em -> em.find(Paiement.class, id));
    }

    /**
     * Nom de chaque type d'assurance, rangé par identifiant : les écrans de paiement affichent le
     * type du contrat de chaque échéance (lecture déléguée à {@link TypeAssuranceDAO}).
     *
     * @return table identifiant vers nom
     */
    public Map<Long, String> nomsTypesAssurance() {
        return lire(em -> new TypeAssuranceDAO(em).trouverTousTries().stream()
                .collect(Collectors.toMap(TypeAssurance::getId, TypeAssurance::getNom)));
    }

    /**
     * Échéancier complet d'un contrat, du plus ancien au plus récent.
     *
     * @param contratId identifiant du contrat
     * @return les paiements du contrat, tous statuts confondus
     */
    public List<Paiement> trouverParContrat(Long contratId) {
        return lire(em -> em.createQuery(SELECT_AVEC_CONTRAT
                        + " WHERE c.id = :contratId ORDER BY p.dateEcheance, p.id", Paiement.class)
                .setParameter("contratId", contratId)
                .getResultList());
    }

    /**
     * Paiements des contrats d'un client, selon le filtre de l'écran.
     *
     * @param clientId identifiant du client (toujours pris dans la session par la servlet)
     * @param filtre   une des valeurs de {@link #FILTRES} ; une valeur inconnue vaut {@link #FILTRE_TOUT}
     * @return les paiements correspondants
     */
    public List<Paiement> trouverParClient(Long clientId, String filtre) {
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(clientId, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(clientId, STATUTS_DUS);
            case FILTRE_ECHEANCES -> trouverEcheancesAVenir(clientId, JOURS_ECHEANCES);
            default -> chercher(clientId, null);
        };
    }

    /**
     * Liste de l'écran agent : l'échéancier d'un contrat si {@code contratId} est donné
     * (le filtre est alors ignoré), sinon tous les paiements selon le filtre.
     *
     * @param filtre    une des valeurs de {@link #FILTRES}
     * @param contratId identifiant du contrat, ou {@code null} pour la liste globale
     * @return les paiements correspondants
     */
    public List<Paiement> trouverPourAgent(String filtre, Long contratId) {
        if (contratId != null) {
            return trouverParContrat(contratId);
        }
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(null, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(null, STATUTS_DUS);
            case FILTRE_ECHEANCES -> trouverEcheancesAVenir(null, JOURS_ECHEANCES);
            default -> chercher(null, null);
        };
    }

    /**
     * Échéances EN_ATTENTE dont la date tombe entre aujourd'hui et aujourd'hui plus {@code jours}.
     *
     * @param clientId identifiant du client, ou {@code null} pour tous les clients
     * @param jours    horizon en jours
     * @return les échéances, la plus proche d'abord
     */
    public List<Paiement> trouverEcheancesAVenir(Long clientId, int jours) {
        LocalDate aujourdHui = LocalDate.now();
        String jpql = SELECT_AVEC_CONTRAT
                + " WHERE p.statut = :enAttente AND p.dateEcheance BETWEEN :debut AND :fin"
                + (clientId != null ? " AND c.client.id = :clientId" : "")
                + " ORDER BY p.dateEcheance, p.id";
        return lire(em -> {
            TypedQuery<Paiement> requete = em.createQuery(jpql, Paiement.class)
                    .setParameter("enAttente", StatutPaiement.EN_ATTENTE)
                    .setParameter("debut", aujourdHui)
                    .setParameter("fin", aujourdHui.plusDays(jours));
            if (clientId != null) {
                requete.setParameter("clientId", clientId);
            }
            return requete.getResultList();
        });
    }

    /**
     * Indique si un paiement porte sur un contrat du client donné (contrôle de propriété avant
     * qu'un client ne règle une échéance).
     *
     * @return {@code true} si le paiement existe et appartient au client
     */
    public boolean appartientAuClient(Long paiementId, Long clientId) {
        Long nombre = lire(em -> em.createQuery(
                        "SELECT COUNT(p) FROM Paiement p WHERE p.id = :id AND p.contrat.client.id = :clientId",
                        Long.class)
                .setParameter("id", paiementId)
                .setParameter("clientId", clientId)
                .getSingleResult());
        return nombre > 0;
    }

    /**
     * Charge un contrat avec son client, son type et ses garanties, pour l'en-tête de l'échéancier
     * agent (lecture déléguée à {@link ContratDAO#trouverDetail}).
     *
     * @param contratId identifiant du contrat
     * @return le contrat, ou {@code null} s'il n'existe pas
     */
    public Contrat chargerContrat(Long contratId) {
        return lire(em -> new ContratDAO(em).trouverDetail(contratId).orElse(null));
    }

    // ----- Requêtes dans la transaction de l'appelant -----

    /**
     * Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée (une seule requête UPDATE),
     * dans la transaction de l'appelant ({@code PaiementService.marquerRetards}).
     *
     * @param em         gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param aujourdHui date de référence (la date du jour en production)
     * @return le nombre de paiements passés en retard
     */
    public int marquerRetards(EntityManager em, LocalDate aujourdHui) {
        return em.createQuery(
                        "UPDATE Paiement p SET p.statut = :retard"
                                + " WHERE p.statut = :attente AND p.dateEcheance < :aujourdHui")
                .setParameter("retard", StatutPaiement.EN_RETARD)
                .setParameter("attente", StatutPaiement.EN_ATTENTE)
                .setParameter("aujourdHui", aujourdHui)
                .executeUpdate();
    }

    /**
     * Annule tous les paiements encore dus (EN_ATTENTE, EN_RETARD) d'un contrat. Méthode offerte
     * à P3 : elle s'exécute dans la transaction de résiliation de l'appelant, qui fait le commit.
     * Les paiements PAYE ne bougent pas. Un paiement en cours de règlement tient sa ligne verrouillée
     * ({@link #trouverVerrouille}) : la mise à jour attend son commit, puis PostgreSQL réévalue la condition
     * sur le statut et laisse le PAYE intact ; un PAYE ne peut donc pas remplacer un ANNULE.
     *
     * @param em        gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param contratId identifiant du contrat résilié
     * @return le nombre de paiements annulés
     */
    public int annulerNonPayes(EntityManager em, Long contratId) {
        return em.createQuery("UPDATE Paiement p SET p.statut = :annule"
                        + " WHERE p.contrat.id = :contratId AND p.statut IN :dus")
                .setParameter("annule", StatutPaiement.ANNULE)
                .setParameter("contratId", contratId)
                .setParameter("dus", STATUTS_DUS)
                .executeUpdate();
    }

    /**
     * Paiement géré par {@code em}, ligne verrouillée jusqu'au commit : un règlement qui croise une
     * résiliation attend sa fin, puis relit le statut ANNULE.
     *
     * @param em         gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param paiementId identifiant du paiement
     * @return le paiement, ou {@code null} s'il n'existe pas
     */
    public Paiement trouverVerrouille(EntityManager em, Long paiementId) {
        return em.find(Paiement.class, paiementId, LockModeType.PESSIMISTIC_WRITE);
    }

    /**
     * Contrat géré par {@code em}, ligne verrouillée jusqu'au commit : deux générations d'échéances
     * simultanées passent l'une après l'autre.
     *
     * @param em        gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param contratId identifiant du contrat
     * @return le contrat, ou {@code null} s'il n'existe pas
     */
    public Contrat trouverContratVerrouille(EntityManager em, Long contratId) {
        return em.find(Contrat.class, contratId, LockModeType.PESSIMISTIC_WRITE);
    }

    /**
     * Nombre d'échéances d'un contrat qui ne sont pas annulées (dues ou payées).
     *
     * @param em        gestionnaire d'entités de l'appelant
     * @param contratId identifiant du contrat
     * @return le nombre d'échéances non annulées
     */
    public long compterEcheancesNonAnnulees(EntityManager em, Long contratId) {
        return em.createQuery("SELECT COUNT(p) FROM Paiement p"
                        + " WHERE p.contrat.id = :contratId AND p.statut <> :annule", Long.class)
                .setParameter("contratId", contratId)
                .setParameter("annule", StatutPaiement.ANNULE)
                .getSingleResult();
    }

    /**
     * Enregistre une nouvelle échéance dans la transaction de l'appelant.
     *
     * @param em       gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param paiement échéance à enregistrer
     */
    public void ajouter(EntityManager em, Paiement paiement) {
        em.persist(paiement);
    }

    // ----- Outils internes -----

    /** Liste de l'écran (un client ou tous), restreinte aux statuts donnés s'ils ne sont pas null. */
    private List<Paiement> chercher(Long clientId, List<StatutPaiement> statuts) {
        List<String> conditions = new ArrayList<>();
        if (clientId != null) {
            conditions.add("c.client.id = :clientId");
        }
        if (statuts != null) {
            conditions.add("p.statut IN :statuts");
        }
        String jpql = SELECT_AVEC_CONTRAT
                + (conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions))
                + " ORDER BY p.dateEcheance DESC, p.id DESC";
        return lire(em -> {
            TypedQuery<Paiement> requete = em.createQuery(jpql, Paiement.class);
            if (clientId != null) {
                requete.setParameter("clientId", clientId);
            }
            if (statuts != null) {
                requete.setParameter("statuts", statuts);
            }
            return requete.getResultList();
        });
    }

    /** Exécute une lecture avec un gestionnaire d'entités fermé à la fin. */
    private <R> R lire(Function<EntityManager, R> lecture) {
        EntityManager em = fournisseurEm.get();
        try {
            return lecture.apply(em);
        } finally {
            em.close();
        }
    }

}
