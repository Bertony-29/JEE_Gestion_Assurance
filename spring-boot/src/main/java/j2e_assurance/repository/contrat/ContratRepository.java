package j2e_assurance.repository.contrat;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.utilisateur.Utilisateur;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux contrats. Les lectures chargent d'emblée le client et le type (et les garanties pour le détail) afin
 * que les vues n'aient rien à charger ensuite. Le CRUD vient de {@link JpaRepository} ; la recherche multicritère
 * {@link ContratRepositoryCustom#rechercher} est dans le fragment personnalisé.
 */
public interface ContratRepository extends JpaRepository<Contrat, Long>, ContratRepositoryCustom {

    /**
     * Contrat avec son client, son type et ses garanties.
     *
     * @param id identifiant du contrat
     * @return le contrat, ou vide s'il n'existe pas
     */
    @Query("SELECT DISTINCT c FROM Contrat c JOIN FETCH c.client JOIN FETCH c.typeAssurance"
            + " LEFT JOIN FETCH c.garanties WHERE c.id = :id")
    Optional<Contrat> trouverDetail(@Param("id") Long id);

    /**
     * Contrat d'un client donné (contrôle de propriété dans la requête).
     *
     * @param id       identifiant du contrat
     * @param clientId identifiant du client connecté
     * @return le contrat, ou vide s'il n'existe pas ou appartient à un autre client
     */
    @Query("SELECT DISTINCT c FROM Contrat c JOIN FETCH c.client JOIN FETCH c.typeAssurance"
            + " LEFT JOIN FETCH c.garanties WHERE c.id = :id AND c.client.id = :clientId")
    Optional<Contrat> trouverDetailPourClient(@Param("id") Long id, @Param("clientId") Long clientId);

    /**
     * Contrats d'un client.
     *
     * @param clientId identifiant du client
     * @return ses contrats, les plus récents d'abord
     */
    default List<Contrat> trouverParClient(Long clientId) {
        return rechercher(null, null, null, clientId);
    }

    /**
     * Contrat qui en renouvelle un autre.
     *
     * @param contratId identifiant d'un contrat
     * @return le contrat qui le renouvelle, ou vide s'il n'a pas été renouvelé
     */
    @Query("SELECT c FROM Contrat c WHERE c.contratPrecedent.id = :id")
    Optional<Contrat> trouverRenouvellement(@Param("id") Long contratId);

    /**
     * Indique si un numéro de contrat est déjà pris (casse ignorée).
     *
     * @param numero numéro à tester
     * @return {@code true} si un contrat porte déjà ce numéro
     */
    default boolean numeroExiste(String numero) {
        return compterParNumero(numero.trim().toUpperCase(Locale.ROOT)) > 0;
    }

    /**
     * Nombre de contrats portant un numéro.
     *
     * @param numero numéro en majuscules, sans espaces autour
     * @return le nombre de contrats
     */
    @Query("SELECT COUNT(c) FROM Contrat c WHERE UPPER(c.numero) = :numero")
    long compterParNumero(@Param("numero") String numero);

    /**
     * Comptes clients actifs (choix du client à la création d'un contrat).
     *
     * @return les comptes actifs de rôle CLIENT, triés par nom puis prénom
     */
    @Query("SELECT u FROM Utilisateur u JOIN FETCH u.role r"
            + " WHERE u.actif = true AND r.libelle = 'CLIENT' ORDER BY u.nom, u.prenom")
    List<Utilisateur> clientsActifs();

    /**
     * Compte client actif.
     *
     * @param clientId identifiant saisi
     * @return le compte s'il est actif et de rôle CLIENT, sinon vide
     */
    @Query("SELECT u FROM Utilisateur u JOIN FETCH u.role r"
            + " WHERE u.id = :id AND u.actif = true AND r.libelle = 'CLIENT'")
    Optional<Utilisateur> trouverClientActif(@Param("id") Long clientId);
}
