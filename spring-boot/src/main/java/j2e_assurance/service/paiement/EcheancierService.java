package j2e_assurance.service.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Échéancier des contrats : génération des mensualités et annulation des impayés. Ces opérations sont appelées par
 * le service des contrats <strong>dans sa transaction</strong> (activation, résiliation) : sans transaction en
 * cours, elles échouent plutôt que d'en ouvrir une qui validerait seule.
 */
@Service
public class EcheancierService {

    private static final List<StatutPaiement> STATUTS_DUS =
            List.of(StatutPaiement.EN_ATTENTE, StatutPaiement.EN_RETARD);

    @PersistenceContext
    private EntityManager em;

    /**
     * Génère les mensualités EN_ATTENTE d'un contrat dans la transaction de l'appelant (à l'activation). Nombre :
     * une par mois couvert ({@link Paiement#nombreMensualites}), 12 pour un contrat d'un an, 3 pour trois mois.
     * Montants : la prime est annuelle, le client doit {@link Paiement#montantDu} sur la période, découpé par
     * {@link Paiement#calculerMensualites} ; la somme vaut exactement ce montant. Échéance k (k = 0, 1, ...) : date
     * de début du contrat plus k mois.
     *
     * <p>Garde anti-doublon : si le contrat a déjà une échéance qui n'est pas ANNULE (due ou payée), rien n'est
     * créé : les dates seraient les mêmes et la période facturée deux fois. Garde de statut : seul un contrat ACTIF
     * reçoit des échéances (voir {@link #peutRecevoirEcheances(Contrat)}) ; l'activation passe le contrat à ACTIF
     * avant l'appel. La ligne du contrat est verrouillée jusqu'au commit : deux générations simultanées passent
     * l'une après l'autre, et la seconde voit les échéances de la première.</p>
     *
     * @param contrat contrat concerné (seul son identifiant sert à le retrouver, le reste est relu en base)
     * @return les paiements créés, ou une liste vide si rien n'a été généré
     * @throws IllegalArgumentException si le contrat n'existe pas
     * @throws IllegalStateException    si le contrat n'est pas ACTIF
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Paiement> genererEcheances(Contrat contrat) {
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
     * Annule tous les paiements encore dus (EN_ATTENTE, EN_RETARD) d'un contrat, dans la transaction de résiliation
     * de l'appelant, qui fait le commit. Les paiements PAYE ne bougent pas. Un paiement en cours de règlement tient
     * sa ligne verrouillée : la mise à jour attend son commit, puis PostgreSQL réévalue la condition sur le statut et
     * laisse le PAYE intact ; un PAYE ne peut donc pas remplacer un ANNULE.
     *
     * @param contratId identifiant du contrat résilié
     * @return le nombre de paiements annulés
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int annulerNonPayes(Long contratId) {
        return em.createQuery("UPDATE Paiement p SET p.statut = :annule"
                        + " WHERE p.contrat.id = :contratId AND p.statut IN :dus")
                .setParameter("annule", StatutPaiement.ANNULE)
                .setParameter("contratId", contratId)
                .setParameter("dus", STATUTS_DUS)
                .executeUpdate();
    }

    /**
     * Dit si un contrat peut recevoir des échéances : seulement s'il est ACTIF. Un contrat en attente n'est pas
     * encore souscrit, un contrat suspendu, résilié ou expiré ne se facture pas : lui créer des mensualités
     * fausserait les sommes dues et les statistiques.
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
     * @param paiements paiements à additionner
     * @return une table à trois clés : {@code paye} (somme des PAYE), {@code du} (somme des EN_ATTENTE et
     *         EN_RETARD), {@code total} (tout sauf ANNULE)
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
}
