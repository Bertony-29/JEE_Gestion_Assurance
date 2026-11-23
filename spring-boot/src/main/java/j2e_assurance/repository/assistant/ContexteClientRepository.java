package j2e_assurance.repository.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.GarantieInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecture du contexte d'un client pour l'accueil de l'espace client et pour l'assistant.
 * Requêtes JPQL en lecture seule sur les entités des modules utilisateurs, contrats, sinistres,
 * paiements et garanties. Toutes les requêtes sont filtrées par l'identifiant du client, qui vient
 * de la session : un client ne reçoit jamais les données d'un autre.
 *
 * Classe {@code @Repository} qui reçoit l'{@link EntityManager} partagé de Spring. Le chargement se fait dans une
 * transaction en lecture seule (ou dans celle de l'appelant), car il lit des associations paresseuses (garanties
 * d'un contrat) ; le contexte renvoyé ne contient que des valeurs simples.
 */
@Repository
@Transactional(readOnly = true)
public class ContexteClientRepository {

    /** Nombre de sinistres repris dans le contexte. */
    public static final int NB_SINISTRES = 10;
    /** Nombre d'échéances à venir reprises dans le contexte. */
    public static final int NB_ECHEANCES = 5;

    @PersistenceContext
    private EntityManager em;

    /**
     * Charge le contexte du client à la date du jour.
     *
     * @param clientId identifiant du client connecté (pris dans la session)
     * @return le contexte, ou null si l'utilisateur n'existe pas
     */
    public ContexteClient charger(Long clientId) {
        return charger(clientId, LocalDate.now());
    }

    /**
     * Charge le contexte du client à une date donnée (sert au calcul des retards).
     *
     * @param clientId    identifiant du client connecté
     * @param aujourdhui  date de référence
     * @return le contexte, ou null si l'utilisateur n'existe pas
     */
    public ContexteClient charger(Long clientId, LocalDate aujourdhui) {
        Utilisateur client = em.find(Utilisateur.class, clientId);
        if (client == null) {
            return null;
        }
        return new ContexteClient(clientId, client.getPrenom(), client.getNom(),
                contrats(em, clientId), sinistres(em, clientId),
                prochainesEcheances(em, clientId, aujourdhui), retards(em, clientId, aujourdhui),
                catalogue(em));
    }

    private static List<ContratInfo> contrats(EntityManager em, Long clientId) {
        List<Contrat> contrats = em.createQuery(
                        "SELECT c FROM Contrat c JOIN FETCH c.typeAssurance WHERE c.client.id = :client "
                                + "ORDER BY c.dateDebut DESC, c.id DESC", Contrat.class)
                .setParameter("client", clientId)
                .getResultList();
        return contrats.stream()
                .map(c -> new ContratInfo(c.getNumero(), c.getTypeAssurance().getNom(), c.getStatut(),
                        c.getDateDebut(), c.getDateFin(), c.getPrime(),
                        c.getGaranties().stream()
                                .sorted(Comparator.comparing(Garantie::getNom))
                                .map(ContexteClientRepository::garantie)
                                .toList()))
                .toList();
    }

    private static List<SinistreInfo> sinistres(EntityManager em, Long clientId) {
        return em.createQuery(
                        "SELECT s FROM Sinistre s JOIN FETCH s.contrat c WHERE c.client.id = :client "
                                + "ORDER BY s.dateDeclaration DESC, s.id DESC", Sinistre.class)
                .setParameter("client", clientId)
                .setMaxResults(NB_SINISTRES)
                .getResultList().stream()
                .map(s -> new SinistreInfo(s.getNumero(), s.getContrat().getNumero(), s.getTypeSinistreLibelle(),
                        s.getStatut(), s.getDateSinistre(), s.getDateDeclaration(), s.getMontantEstime(),
                        s.getMontantIndemnisation()))
                .toList();
    }

    private static List<EcheanceInfo> prochainesEcheances(EntityManager em, Long clientId, LocalDate jour) {
        return em.createQuery(
                        "SELECT p FROM Paiement p JOIN FETCH p.contrat c WHERE c.client.id = :client "
                                + "AND p.statut = :attente AND p.dateEcheance >= :jour "
                                + "ORDER BY p.dateEcheance, p.id", Paiement.class)
                .setParameter("client", clientId)
                .setParameter("attente", StatutPaiement.EN_ATTENTE)
                .setParameter("jour", jour)
                .setMaxResults(NB_ECHEANCES)
                .getResultList().stream()
                .map(ContexteClientRepository::echeance)
                .toList();
    }

    private static List<EcheanceInfo> retards(EntityManager em, Long clientId, LocalDate jour) {
        return em.createQuery(
                        "SELECT p FROM Paiement p JOIN FETCH p.contrat c WHERE c.client.id = :client "
                                + "AND (p.statut = :retard OR (p.statut = :attente AND p.dateEcheance < :jour)) "
                                + "ORDER BY p.dateEcheance, p.id", Paiement.class)
                .setParameter("client", clientId)
                .setParameter("retard", StatutPaiement.EN_RETARD)
                .setParameter("attente", StatutPaiement.EN_ATTENTE)
                .setParameter("jour", jour)
                .getResultList().stream()
                .map(ContexteClientRepository::echeance)
                .toList();
    }

    private static List<GarantieInfo> catalogue(EntityManager em) {
        return em.createQuery("SELECT g FROM Garantie g ORDER BY g.nom", Garantie.class)
                .getResultList().stream()
                .map(ContexteClientRepository::garantie)
                .toList();
    }

    private static GarantieInfo garantie(Garantie g) {
        return new GarantieInfo(g.getNom(), g.getDescription());
    }

    private static EcheanceInfo echeance(Paiement p) {
        return new EcheanceInfo(p.getContrat().getNumero(), p.getDateEcheance(), p.getMontant());
    }
}
