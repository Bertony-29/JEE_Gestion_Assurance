package j2e_assurance.repository.sinistre;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux sinistres (requêtes JPQL de la version J2EE). Le CRUD vient de {@link JpaRepository} ; la recherche
 * multicritère {@link SinistreRepositoryCustom#rechercher} est dans le fragment personnalisé.
 */
public interface SinistreRepository extends JpaRepository<Sinistre, Long>, SinistreRepositoryCustom {

    /**
     * Recherche un sinistre par son numéro.
     *
     * @param numero numéro du sinistre
     * @return le sinistre, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT s FROM Sinistre s WHERE s.numero = :numero")
    Sinistre trouverParNumero(@Param("numero") String numero);

    /**
     * Sinistres d'un client, du plus récent au plus ancien.
     *
     * @param clientId identifiant du client
     * @return les sinistres
     */
    @Query("SELECT s FROM Sinistre s WHERE s.contrat.client.id = :clientId ORDER BY s.dateDeclaration DESC, s.id DESC")
    List<Sinistre> trouverParClient(@Param("clientId") Long clientId);

    /**
     * Sinistres ayant un statut donné, du plus récent au plus ancien.
     *
     * @param statut statut recherché
     * @return les sinistres
     */
    @Query("SELECT s FROM Sinistre s WHERE s.statut = :statut ORDER BY s.dateDeclaration DESC, s.id DESC")
    List<Sinistre> trouverParStatut(@Param("statut") StatutSinistre statut);

    /**
     * Sinistres rattachés à un contrat, du plus récent au plus ancien.
     *
     * @param contratId identifiant du contrat
     * @return les sinistres
     */
    @Query("SELECT s FROM Sinistre s WHERE s.contrat.id = :contratId ORDER BY s.dateDeclaration DESC, s.id DESC")
    List<Sinistre> trouverParContrat(@Param("contratId") Long contratId);

    /**
     * Charge un sinistre avec son contrat et le client du contrat.
     *
     * @param id identifiant du sinistre
     * @return le sinistre, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT s FROM Sinistre s JOIN FETCH s.contrat c JOIN FETCH c.client WHERE s.id = :id")
    Sinistre trouverDetail(@Param("id") Long id);

    /**
     * Contrats actifs d'un client, sur lesquels il peut déclarer un sinistre.
     *
     * @param clientId identifiant du client
     * @return les contrats actifs, triés par numéro
     */
    default List<Contrat> contratsActifsDuClient(Long clientId) {
        return chercherContratsActifs(clientId, StatutContrat.ACTIF);
    }

    /**
     * Requête de {@link #contratsActifsDuClient(Long)}.
     *
     * @param clientId identifiant du client
     * @param statut   statut des contrats retenus
     * @return les contrats du client ayant ce statut, triés par numéro
     */
    @Query("SELECT c FROM Contrat c WHERE c.client.id = :clientId AND c.statut = :statut ORDER BY c.numero")
    List<Contrat> chercherContratsActifs(@Param("clientId") Long clientId,
                                         @Param("statut") StatutContrat statut);

    /**
     * Charge un contrat avec son client.
     *
     * @param contratId identifiant du contrat
     * @return le contrat, ou {@code null} s'il n'existe pas
     */
    @Query("SELECT c FROM Contrat c JOIN FETCH c.client WHERE c.id = :id")
    Contrat trouverContrat(@Param("id") Long contratId);
}
