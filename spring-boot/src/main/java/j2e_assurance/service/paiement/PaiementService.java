package j2e_assurance.service.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.repository.paiement.PaiementRepository;
import j2e_assurance.util.ValidationUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles des paiements (module P5) : règlement, annulation, génération de l'échéancier et passage en retard. Chaque
 * écriture s'exécute dans une transaction (tout réussit ou rien n'est écrit) ; les requêtes sont dans
 * {@link PaiementRepository}, les changements de statut dans les méthodes de {@link Paiement}, qui appliquent
 * {@link StatutPaiement#peutPasserA(StatutPaiement)}. La génération des mensualités, l'annulation des impayés et les
 * totaux sont dans {@link EcheancierService}, partagé avec le service des contrats. Les contrôleurs de paiement
 * n'appellent que ce service.
 */
@Service
public class PaiementService {

    private final PaiementRepository paiements;
    private final EcheancierService echeancier;

    @PersistenceContext
    private EntityManager em;

    /**
     * @param paiements  requêtes des paiements
     * @param echeancier génération des mensualités d'un contrat
     */
    public PaiementService(PaiementRepository paiements, EcheancierService echeancier) {
        this.paiements = paiements;
        this.echeancier = echeancier;
    }

    // ----- Lectures (déléguées au repository) -----

    /**
     * @param id identifiant du paiement
     * @return le paiement, ou {@code null} s'il n'existe pas
     */
    public Paiement trouverParId(Long id) {
        return paiements.trouverParId(id);
    }

    /**
     * @param contratId identifiant du contrat
     * @return le contrat avec son client, ou {@code null} s'il n'existe pas
     */
    public Contrat chargerContrat(Long contratId) {
        return paiements.chargerContrat(contratId);
    }

    /**
     * @return nom de chaque type d'assurance, rangé par identifiant
     */
    public Map<Long, String> nomsTypesAssurance() {
        return paiements.nomsTypesAssurance();
    }

    /**
     * @param clientId identifiant du client connecté
     * @param filtre   filtre de la liste ({@link PaiementRepository#FILTRES})
     * @return les paiements du client
     */
    public List<Paiement> trouverParClient(Long clientId, String filtre) {
        return paiements.trouverParClient(clientId, filtre);
    }

    /**
     * @param filtre    filtre de la liste ({@link PaiementRepository#FILTRES})
     * @param contratId contrat de l'échéancier, ou {@code null} pour tous les paiements
     * @return les paiements de la liste de l'agent
     */
    public List<Paiement> trouverPourAgent(String filtre, Long contratId) {
        return paiements.trouverPourAgent(filtre, contratId);
    }

    /**
     * @param paiementId identifiant du paiement
     * @param clientId   identifiant du client connecté
     * @return {@code true} si le paiement appartient à un contrat de ce client
     */
    public boolean appartientAuClient(Long paiementId, Long clientId) {
        return paiements.appartientAuClient(paiementId, clientId);
    }

    /**
     * Lit le filtre d'une liste de paiements : une valeur de {@link PaiementRepository#FILTRES}, sinon le filtre par
     * défaut (valeur absente, vide ou inconnue).
     *
     * @param valeur valeur reçue dans la requête, ou {@code null}
     * @param defaut filtre à utiliser si la valeur n'est pas reconnue
     * @return le filtre retenu
     */
    public static String lireFiltre(String valeur, String defaut) {
        String filtre = ValidationUtil.dansListe(valeur, "filtre", new HashMap<>(), PaiementRepository.FILTRES);
        return filtre != null ? filtre : defaut;
    }

    // ----- Écritures -----

    /**
     * Enregistre le règlement d'un paiement : passage à PAYE avec le mode et la date. La ligne est verrouillée
     * pendant la transaction : un règlement qui croise une résiliation attend sa fin, relit alors le statut ANNULE et
     * est refusé au lieu de l'écraser.
     *
     * @param paiementId   identifiant du paiement
     * @param mode         mode de paiement
     * @param datePaiement date du règlement
     * @return le paiement réglé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    @Transactional
    public Paiement payer(Long paiementId, ModePaiement mode, LocalDate datePaiement) {
        Paiement paiement = trouverPourEcriture(paiementId);
        paiement.payer(mode, datePaiement);
        return paiement;
    }

    /**
     * Annule une échéance encore due.
     *
     * @param paiementId identifiant du paiement
     * @return le paiement annulé
     * @throws IllegalArgumentException si le paiement n'existe pas (« Élément introuvable. »)
     * @throws IllegalStateException    si le paiement est déjà PAYE ou ANNULE
     */
    @Transactional
    public Paiement annuler(Long paiementId) {
        Paiement paiement = trouverPourEcriture(paiementId);
        paiement.annuler();
        return paiement;
    }

    /**
     * Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée (une seule requête UPDATE). Appelée en
     * tâche de fond toutes les heures par {@link MarquageRetards}, jamais par un affichage : les écrans et les
     * statistiques ne font que lire.
     *
     * @param aujourdHui date de référence (la date du jour en production)
     * @return le nombre de paiements passés en retard
     */
    @Transactional
    public int marquerRetards(LocalDate aujourdHui) {
        return paiements.marquerRetards(aujourdHui);
    }

    /**
     * Génère les mensualités EN_ATTENTE d'un contrat (une par mois couvert), dans sa propre transaction. Les règles
     * (contrat ACTIF seulement, aucun second échéancier tant qu'une échéance due ou payée existe, ligne du contrat
     * verrouillée jusqu'au commit) sont celles de {@link EcheancierService#genererEcheances(Contrat)}.
     *
     * @param contrat contrat concerné (seul son identifiant est utilisé, le reste est relu en base)
     * @return les paiements créés, ou une liste vide si le contrat a déjà un échéancier
     * @throws IllegalArgumentException si le contrat n'existe pas
     * @throws IllegalStateException    si le contrat n'est pas ACTIF
     */
    @Transactional
    public List<Paiement> genererEcheances(Contrat contrat) {
        return echeancier.genererEcheances(contrat);
    }

    // ----- Outils internes -----

    /**
     * Paiement verrouillé jusqu'au commit, ou exception « Élément introuvable. ». L'EntityManager d'une requête web
     * reste ouvert d'un appel à l'autre et peut déjà tenir ce paiement, lu avant la pose du verrou (par exemple pour
     * contrôler la date saisie) : il est donc relu après le verrou, pour juger sur le statut validé en base.
     */
    private Paiement trouverPourEcriture(Long paiementId) {
        Paiement paiement = paiements.verrouiller(paiementId);
        if (paiement == null) {
            throw new IllegalArgumentException("Élément introuvable.");
        }
        em.refresh(paiement);
        return paiement;
    }
}
