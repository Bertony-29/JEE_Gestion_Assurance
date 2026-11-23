package j2e_assurance.dao.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.ValidationUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Accès aux paiements (module P5) : lectures pour les écrans client et agent, et écritures
 * (retards, règlement, annulation, génération de l'échéancier).
 *
 * Chaque méthode ouvre son propre {@link EntityManager} et le ferme avant de rendre la main :
 * les paiements renvoyés sont détachés. Les lectures destinées aux JSP chargent donc le contrat
 * et le client par {@code JOIN FETCH} (sinon chargement paresseux hors session).
 * Les écritures passent par une transaction ; les changements de statut passent par les méthodes
 * de {@link Paiement}, qui appliquent {@link StatutPaiement#peutPasserA(StatutPaiement)}.
 *
 * Ce DAO n'hérite pas du {@code GenericDAO} du groupe : celui-ci garde un seul EntityManager
 * reçu à la construction, alors qu'ici chaque méthode ouvre et ferme le sien.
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
     * Nom de chaque type d'assurance, rangé par identifiant. Le contrat du groupe ne garde que
     * {@code typeAssuranceId} : les écrans retrouvent le nom du type dans cette table.
     *
     * @return table identifiant vers nom, lue dans {@code types_assurance}
     */
    @SuppressWarnings("unchecked")
    public Map<Long, String> nomsTypesAssurance() {
        return lire(em -> {
            List<Object[]> lignes = em.createNativeQuery("SELECT id, nom FROM types_assurance").getResultList();
            Map<Long, String> noms = new LinkedHashMap<>();
            for (Object[] ligne : lignes) {
                noms.put(((Number) ligne[0]).longValue(), (String) ligne[1]);
            }
            return noms;
        });
    }

    /**
     * Échéancier complet d'un contrat, du plus ancien au plus récent.
     *
     * @param contratId identifiant du contrat
     * @return les paiements du contrat, tous statuts confondus
     */
    public List<Paiement> findByContrat(Long contratId) {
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
    public List<Paiement> findByClient(Long clientId, String filtre) {
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(clientId, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(clientId, STATUTS_DUS);
            case FILTRE_ECHEANCES -> findEcheancesAVenir(clientId, JOURS_ECHEANCES);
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
    public List<Paiement> findAgent(String filtre, Long contratId) {
        if (contratId != null) {
            return findByContrat(contratId);
        }
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(null, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(null, STATUTS_DUS);
            case FILTRE_ECHEANCES -> findEcheancesAVenir(null, JOURS_ECHEANCES);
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
    public List<Paiement> findEcheancesAVenir(Long clientId, int jours) {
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
     * Charge un contrat avec son client, pour l'en-tête de l'échéancier agent
     * (lecture de contrat gardée ici pour ne pas dépendre d'un DAO de P3).
     *
     * @return le contrat, ou {@code null} s'il n'existe pas
     */
    public Contrat chargerContrat(Long contratId) {
        return lire(em -> em.createQuery(
                        "SELECT c FROM Contrat c JOIN FETCH c.client WHERE c.id = :id",
                        Contrat.class)
                .setParameter("id", contratId)
                .getResultStream()
                .findFirst()
                .orElse(null));
    }

    // ----- Écritures -----

    /**
     * Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée (une seule requête UPDATE).
     * Appelée en tâche de fond toutes les heures par {@code MarquageRetardsListener}, jamais par un
     * affichage : les écrans et les statistiques ne font que lire.
     *
     * @param aujourdHui date de référence (la date du jour en production)
     * @return le nombre de paiements passés en retard
     */
    public int marquerRetards(LocalDate aujourdHui) {
        return enTransaction(em -> em.createQuery(
                        "UPDATE Paiement p SET p.statut = :retard"
                                + " WHERE p.statut = :attente AND p.dateEcheance < :aujourdHui")
                .setParameter("retard", StatutPaiement.EN_RETARD)
                .setParameter("attente", StatutPaiement.EN_ATTENTE)
                .setParameter("aujourdHui", aujourdHui)
                .executeUpdate());
    }

    /**
     * Enregistre le règlement d'un paiement : passage à PAYE avec le mode et la date. La ligne est
     * verrouillée pendant la transaction : un règlement qui croise une résiliation attend sa fin,
     * relit alors le statut ANNULE et est refusé au lieu de l'écraser.
     *
     * @return le paiement réglé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    public Paiement payer(Long paiementId, ModePaiement mode, LocalDate datePaiement) {
        return enTransaction(em -> {
            Paiement paiement = trouver(em, paiementId);
            paiement.payer(mode, datePaiement);
            return paiement;
        });
    }

    /**
     * Annule une échéance encore due.
     *
     * @return le paiement annulé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    public Paiement annuler(Long paiementId) {
        return enTransaction(em -> {
            Paiement paiement = trouver(em, paiementId);
            paiement.annuler();
            return paiement;
        });
    }

    /**
     * Annule tous les paiements encore dus (EN_ATTENTE, EN_RETARD) d'un contrat. Méthode offerte
     * à P3 : elle s'exécute dans la transaction de résiliation de l'appelant, qui fait le commit.
     * Les paiements PAYE ne bougent pas. Un paiement en cours de règlement tient sa ligne verrouillée
     * ({@link #payer}) : la mise à jour attend son commit, puis PostgreSQL réévalue la condition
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
     * Génère les mensualités EN_ATTENTE d'un contrat (une par mois couvert), dans sa propre transaction.
     *
     * @param contrat contrat concerné (seul son identifiant est utilisé, le reste est relu en base)
     * @return les paiements créés, ou une liste vide si le contrat a déjà un échéancier
     * @throws IllegalArgumentException si le contrat n'existe pas
     * @throws IllegalStateException    si le contrat n'est pas ACTIF
     * @see #genererEcheances(EntityManager, Contrat)
     */
    public List<Paiement> genererEcheances(Contrat contrat) {
        return enTransaction(em -> genererEcheances(em, contrat));
    }

    /**
     * Génère les mensualités EN_ATTENTE d'un contrat dans la transaction de l'appelant
     * (utilisable par P3 à l'activation). Nombre : une par mois couvert
     * ({@link Paiement#nombreMensualites}), 12 pour un contrat d'un an, 3 pour trois mois.
     * Montants : la prime est annuelle, le client doit {@link Paiement#montantDu} sur la période,
     * découpé par {@link Paiement#calculerMensualites} ; la somme vaut exactement ce montant.
     * Échéance k (k = 0, 1, ...) : date de début du contrat plus k mois.
     * Garde anti-doublon : si le contrat a déjà une échéance qui n'est pas ANNULE (due ou payée),
     * rien n'est créé : les dates seraient les mêmes et la période facturée deux fois.
     * Garde de statut : seul un contrat ACTIF reçoit des échéances (voir
     * {@link #peutRecevoirEcheances(Contrat)}) ; l'activation passe le contrat à ACTIF avant l'appel.
     * La ligne du contrat est verrouillée jusqu'au commit : deux générations simultanées passent
     * l'une après l'autre, et la seconde voit les échéances de la première.
     *
     * @param em      gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param contrat contrat concerné
     * @return les paiements créés, ou une liste vide si rien n'a été généré
     * @throws IllegalArgumentException si le contrat n'existe pas
     * @throws IllegalStateException    si le contrat n'est pas ACTIF
     */
    public List<Paiement> genererEcheances(EntityManager em, Contrat contrat) {
        Contrat attache = em.find(Contrat.class, contrat.getId(), LockModeType.PESSIMISTIC_WRITE);
        if (attache == null) {
            throw new IllegalArgumentException("Élément introuvable.");
        }
        if (!peutRecevoirEcheances(attache)) {
            throw new IllegalStateException("Le contrat " + attache.getNumero()
                    + " n'est pas actif : aucune échéance ne peut être générée.");
        }
        Long existantes = em.createQuery("SELECT COUNT(p) FROM Paiement p"
                        + " WHERE p.contrat.id = :contratId AND p.statut <> :annule", Long.class)
                .setParameter("contratId", attache.getId())
                .setParameter("annule", StatutPaiement.ANNULE)
                .getSingleResult();
        List<Paiement> crees = new ArrayList<>();
        if (existantes > 0) {
            return crees;
        }
        int nbMois = Paiement.nombreMensualites(attache.getDateDebut(), attache.getDateFin());
        BigDecimal du = Paiement.montantDu(attache.getPrime(), nbMois);
        List<BigDecimal> montants = Paiement.calculerMensualites(du, nbMois);
        for (int k = 0; k < nbMois; k++) {
            Paiement echeance = new Paiement(montants.get(k), attache.getDateDebut().plusMonths(k), attache);
            em.persist(echeance);
            crees.add(echeance);
        }
        return crees;
    }

    /**
     * Dit si un contrat peut recevoir des échéances : seulement s'il est ACTIF. Un contrat en
     * attente n'est pas encore souscrit, un contrat suspendu, résilié ou expiré ne se facture pas :
     * lui créer des mensualités fausserait les sommes dues et les statistiques.
     *
     * @param contrat contrat à examiner
     * @return {@code true} si le contrat est ACTIF
     */
    public static boolean peutRecevoirEcheances(Contrat contrat) {
        return contrat.getStatut() == StatutContrat.ACTIF;
    }

    // ----- Calcul -----

    /**
     * Totaux d'une liste de paiements, pour le bas des tableaux.
     *
     * @return une table à trois clés : {@code paye} (somme des PAYE), {@code du} (somme des
     *         EN_ATTENTE et EN_RETARD), {@code total} (tout sauf ANNULE)
     */
    public static Map<String, BigDecimal> totaux(List<Paiement> paiements) {
        BigDecimal paye = BigDecimal.ZERO;
        BigDecimal du = BigDecimal.ZERO;
        for (Paiement p : paiements) {
            if (p.getStatut() == StatutPaiement.PAYE) {
                paye = paye.add(p.getMontant());
            } else if (p.getStatut().estDu()) {
                du = du.add(p.getMontant());
            }
        }
        Map<String, BigDecimal> totaux = new LinkedHashMap<>();
        totaux.put("paye", paye);
        totaux.put("du", du);
        totaux.put("total", paye.add(du));
        return totaux;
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

    /**
     * Paiement géré par {@code em}, ligne verrouillée jusqu'au commit, ou exception
     * « Élément introuvable. ».
     */
    private Paiement trouver(EntityManager em, Long paiementId) {
        Paiement paiement = em.find(Paiement.class, paiementId, LockModeType.PESSIMISTIC_WRITE);
        if (paiement == null) {
            throw new IllegalArgumentException("Élément introuvable.");
        }
        return paiement;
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

    /** Exécute une écriture dans une transaction : commit si tout va bien, rollback sinon. */
    private <R> R enTransaction(Function<EntityManager, R> ecriture) {
        EntityManager em = fournisseurEm.get();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            R resultat = ecriture.apply(em);
            tx.commit();
            return resultat;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
