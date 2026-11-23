package j2e_assurance.repository.paiement;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.Paiement;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accès aux paiements (module P5) : lectures pour les écrans client et agent, marquage des retards et verrou de
 * ligne. Les listes chargent le contrat et le client par {@code JOIN FETCH}. Les filtres de liste
 * ({@link PaiementRepositoryCustom#trouverParClient}, {@code trouverPourAgent}, {@code trouverEcheancesAVenir})
 * sont dans le fragment personnalisé, ainsi que les constantes {@code FILTRE_*}.
 *
 * <p>Les opérations qui ouvraient leur propre transaction dans la version J2EE (règlement, annulation,
 * génération) sont dans les services : ce dépôt ne fait que les requêtes.</p>
 */
public interface PaiementRepository extends JpaRepository<Paiement, Long>, PaiementRepositoryCustom {

    /**
     * Paiement par son identifiant (sans son contrat).
     *
     * @param id identifiant du paiement
     * @return le paiement, ou {@code null} s'il n'existe pas
     */
    default Paiement trouverParId(Long id) {
        return findById(id).orElse(null);
    }

    /**
     * Échéancier complet d'un contrat, du plus ancien au plus récent.
     *
     * @param contratId identifiant du contrat
     * @return les paiements du contrat, tous statuts confondus (contrat et client chargés)
     */
    @Query("SELECT p FROM Paiement p JOIN FETCH p.contrat c JOIN FETCH c.client"
            + " WHERE c.id = :contratId ORDER BY p.dateEcheance, p.id")
    List<Paiement> trouverParContrat(@Param("contratId") Long contratId);

    /**
     * Indique si un paiement porte sur un contrat du client donné (contrôle de propriété avant qu'un client ne
     * règle une échéance).
     *
     * @param paiementId identifiant du paiement
     * @param clientId   identifiant du client
     * @return {@code true} si le paiement existe et appartient au client
     */
    default boolean appartientAuClient(Long paiementId, Long clientId) {
        return compterDuClient(paiementId, clientId) > 0;
    }

    /**
     * Nombre de paiements portant cet identifiant sur un contrat du client (0 ou 1).
     *
     * @param paiementId identifiant du paiement
     * @param clientId   identifiant du client
     * @return le nombre de paiements
     */
    @Query("SELECT COUNT(p) FROM Paiement p WHERE p.id = :id AND p.contrat.client.id = :clientId")
    long compterDuClient(@Param("id") Long paiementId, @Param("clientId") Long clientId);

    /**
     * Charge un contrat avec son client, pour l'en-tête de l'échéancier agent.
     *
     * @param contratId identifiant du contrat
     * @return le contrat, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT c FROM Contrat c JOIN FETCH c.client WHERE c.id = :id")
    Contrat chargerContrat(@Param("id") Long contratId);

    /**
     * Nom de chaque type d'assurance, rangé par identifiant. Le contrat ne garde que l'identifiant du type : les
     * écrans retrouvent le nom du type dans cette table.
     *
     * @return table identifiant vers nom, lue dans {@code types_assurance}
     */
    default Map<Long, String> nomsTypesAssurance() {
        Map<Long, String> noms = new LinkedHashMap<>();
        for (Object[] ligne : lireNomsTypesAssurance()) {
            noms.put(((Number) ligne[0]).longValue(), (String) ligne[1]);
        }
        return noms;
    }

    /**
     * Requête native de {@link #nomsTypesAssurance()}.
     *
     * @return des lignes {@code [identifiant, nom]}
     */
    @Query(value = "SELECT id, nom FROM types_assurance", nativeQuery = true)
    List<Object[]> lireNomsTypesAssurance();

    /**
     * Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée (une seule requête UPDATE). Appelée en
     * tâche de fond toutes les heures, jamais par un affichage : les écrans et les statistiques ne font que lire.
     *
     * @param aujourdHui date de référence (la date du jour en production)
     * @return le nombre de paiements passés en retard
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Paiement p SET p.statut = j2e_assurance.model.paiement.StatutPaiement.EN_RETARD"
            + " WHERE p.statut = j2e_assurance.model.paiement.StatutPaiement.EN_ATTENTE"
            + " AND p.dateEcheance < :aujourdHui")
    int marquerRetards(@Param("aujourdHui") LocalDate aujourdHui);

    /**
     * Lit un paiement en verrouillant sa ligne jusqu'à la fin de la transaction en cours (select ... for update) :
     * un règlement qui croise une résiliation attend sa fin, relit alors le statut ANNULE et est refusé au lieu de
     * l'écraser. À appeler dans une transaction.
     *
     * @param id identifiant du paiement
     * @return le paiement verrouillé, ou {@code null} s'il n'existe pas
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Paiement p WHERE p.id = :id")
    Paiement verrouiller(@Param("id") Long id);
}
