package j2e_assurance.service.paiement;

import j2e_assurance.dao.paiement.PaiementDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Règles des paiements (module P5) : règlement, annulation, génération de l'échéancier, passage en
 * retard et totaux. Chaque écriture s'exécute dans une transaction (tout réussit ou rien n'est
 * écrit) ; les requêtes sont dans {@link PaiementDAO}, les changements de statut dans les méthodes
 * de {@link Paiement}, qui appliquent {@link StatutPaiement#peutPasserA(StatutPaiement)}.
 * Les servlets de paiement n'appellent que ce service.
 */
public class PaiementService {

    /** Fournit un EntityManager neuf à chaque appel (JPAUtil en production, base de test sinon). */
    private final Supplier<EntityManager> fournisseurEm;
    private final PaiementDAO paiementDAO;

    /**
     * Service branché sur la base de l'application ({@link JPAUtil#getEntityManager()}).
     */
    public PaiementService() {
        this.fournisseurEm = JPAUtil::getEntityManager;
        this.paiementDAO = new PaiementDAO();
    }

    /**
     * Service branché sur une autre base, par exemple la base locale des tests.
     *
     * @param emf fabrique d'EntityManager à utiliser
     */
    public PaiementService(EntityManagerFactory emf) {
        this.fournisseurEm = emf::createEntityManager;
        this.paiementDAO = new PaiementDAO(emf);
    }

    // ----- Lectures (déléguées au DAO) -----

    /**
     * @param id identifiant du paiement
     * @return le paiement (sans son contrat), ou {@code null} s'il n'existe pas
     */
    public Paiement trouverParId(Long id) {
        return paiementDAO.trouverParId(id);
    }

    /**
     * @param contratId identifiant du contrat
     * @return le contrat avec son client, son type et ses garanties, ou {@code null} s'il n'existe pas
     */
    public Contrat chargerContrat(Long contratId) {
        return paiementDAO.chargerContrat(contratId);
    }

    /**
     * @return nom de chaque type d'assurance, rangé par identifiant
     */
    public Map<Long, String> nomsTypesAssurance() {
        return paiementDAO.nomsTypesAssurance();
    }

    /**
     * @param clientId identifiant du client connecté
     * @param filtre   filtre de la liste ({@link PaiementDAO#FILTRES})
     * @return les paiements du client
     */
    public List<Paiement> trouverParClient(Long clientId, String filtre) {
        return paiementDAO.trouverParClient(clientId, filtre);
    }

    /**
     * @param filtre    filtre de la liste ({@link PaiementDAO#FILTRES})
     * @param contratId contrat de l'échéancier, ou {@code null} pour tous les paiements
     * @return les paiements de la liste de l'agent
     */
    public List<Paiement> trouverPourAgent(String filtre, Long contratId) {
        return paiementDAO.trouverPourAgent(filtre, contratId);
    }

    /**
     * @param paiementId identifiant du paiement
     * @param clientId   identifiant du client connecté
     * @return {@code true} si le paiement appartient à un contrat de ce client
     */
    public boolean appartientAuClient(Long paiementId, Long clientId) {
        return paiementDAO.appartientAuClient(paiementId, clientId);
    }

    // ----- Écritures -----

    /**
     * Enregistre le règlement d'un paiement : passage à PAYE avec le mode et la date. La ligne est
     * verrouillée pendant la transaction : un règlement qui croise une résiliation attend sa fin,
     * relit alors le statut ANNULE et est refusé au lieu de l'écraser.
     *
     * @param paiementId   identifiant du paiement
     * @param mode         mode de paiement
     * @param datePaiement date du règlement
     * @return le paiement réglé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    public Paiement payer(Long paiementId, ModePaiement mode, LocalDate datePaiement) {
        return enTransaction(em -> {
            Paiement paiement = trouverPourEcriture(em, paiementId);
            paiement.payer(mode, datePaiement);
            return paiement;
        });
    }

    /**
     * Annule une échéance encore due.
     *
     * @param paiementId identifiant du paiement
     * @return le paiement annulé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    public Paiement annuler(Long paiementId) {
        return enTransaction(em -> {
            Paiement paiement = trouverPourEcriture(em, paiementId);
            paiement.annuler();
            return paiement;
        });
    }

    /**
     * Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée (une seule requête UPDATE).
     * Appelée en tâche de fond toutes les heures par {@code MarquageRetardsListener}, jamais par un
     * affichage : les écrans et les statistiques ne font que lire.
     *
     * @param aujourdHui date de référence (la date du jour en production)
     * @return le nombre de paiements passés en retard
     */
    public int marquerRetards(LocalDate aujourdHui) {
        return enTransaction(em -> paiementDAO.marquerRetards(em, aujourdHui));
    }

    /**
     * Annule tous les paiements encore dus (EN_ATTENTE, EN_RETARD) d'un contrat résilié, dans la
     * transaction de résiliation de l'appelant ({@code ContratService}), qui fait le commit. Les
     * paiements PAYE ne bougent pas (voir {@link PaiementDAO#annulerNonPayes}).
     *
     * @param em        gestionnaire d'entités de l'appelant, transaction déjà ouverte
     * @param contratId identifiant du contrat résilié
     * @return le nombre de paiements annulés
     */
    public int annulerNonPayes(EntityManager em, Long contratId) {
        return paiementDAO.annulerNonPayes(em, contratId);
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
     * ({@code ContratService} à l'activation). Nombre : une par mois couvert
     * ({@link Paiement#nombreMensualites}), 12 pour un contrat d'un an, 3 pour trois mois.
     * Montants : la prime est annuelle, le client doit {@link Paiement#montantDu} sur la période,
     * découpé par {@link Paiement#calculerMensualites} ; la somme vaut exactement ce montant.
     * Échéance k (k = 0, 1, ...) : date de début du contrat plus k mois.
     * Garde anti-doublon : si le contrat a déjà une échéance qui n'est pas ANNULE (due ou payée),
     * rien n'est créé : les dates seraient les mêmes et la période facturée deux fois.
     * Garde de statut : seul un contrat ACTIF reçoit des échéances (un contrat résilié, expiré,
     * suspendu ou en attente est refusé, voir {@link #peutRecevoirEcheances(Contrat)}) ;
     * l'activation passe le contrat à ACTIF avant l'appel.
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
        Contrat attache = paiementDAO.trouverContratVerrouille(em, contrat.getId());
        if (attache == null) {
            throw new IllegalArgumentException("Élément introuvable.");
        }
        if (!peutRecevoirEcheances(attache)) {
            throw new IllegalStateException("Le contrat " + attache.getNumero()
                    + " n'est pas actif : aucune échéance ne peut être générée.");
        }
        List<Paiement> crees = new ArrayList<>();
        if (paiementDAO.compterEcheancesNonAnnulees(em, attache.getId()) > 0) {
            return crees;
        }
        int nbMois = Paiement.nombreMensualites(attache.getDateDebut(), attache.getDateFin());
        BigDecimal du = Paiement.montantDu(attache.getPrime(), nbMois);
        List<BigDecimal> montants = Paiement.calculerMensualites(du, nbMois);
        for (int k = 0; k < nbMois; k++) {
            Paiement echeance = new Paiement(montants.get(k), attache.getDateDebut().plusMonths(k), attache);
            paiementDAO.ajouter(em, echeance);
            crees.add(echeance);
        }
        return crees;
    }

    // ----- Règles sans base -----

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

    /**
     * Totaux d'une liste de paiements, pour le bas des tableaux.
     *
     * @param paiements paiements de la liste affichée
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

    /** Paiement verrouillé jusqu'au commit, ou exception « Élément introuvable. ». */
    private Paiement trouverPourEcriture(EntityManager em, Long paiementId) {
        Paiement paiement = paiementDAO.trouverVerrouille(em, paiementId);
        if (paiement == null) {
            throw new IllegalArgumentException("Élément introuvable.");
        }
        return paiement;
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
