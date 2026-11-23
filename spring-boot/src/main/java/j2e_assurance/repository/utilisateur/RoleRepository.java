package j2e_assurance.repository.utilisateur;

import j2e_assurance.model.utilisateur.Role;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Accès aux rôles (requêtes JPQL de la version J2EE).
 */
public interface RoleRepository extends JpaRepository<Role, Long> {

    /**
     * Recherche un rôle par son libellé exact.
     *
     * @param libelle libellé du rôle
     * @return le rôle, ou vide s'il n'existe pas
     * @throws IllegalArgumentException si le libellé est vide
     */
    default Optional<Role> trouverParLibelle(String libelle) {
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle ne doit pas être vide.");
        }
        return chercherParLibelle(libelle);
    }

    /**
     * Requête de {@link #trouverParLibelle(String)}.
     *
     * @param libelle libellé du rôle
     * @return le rôle, ou vide
     */
    @Query("select r from Role r where r.libelle = :libelle")
    Optional<Role> chercherParLibelle(@Param("libelle") String libelle);

    /**
     * Verrouille en écriture la ligne du rôle jusqu'à la fin de la transaction en cours (select ... for update) :
     * deux transactions qui la demandent passent l'une après l'autre. À appeler dans une transaction.
     *
     * @param libelle libellé du rôle
     * @return le rôle verrouillé (liste vide s'il n'existe pas)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Role r where r.libelle = :libelle")
    List<Role> verrouillerParLibelle(@Param("libelle") String libelle);

    /**
     * Tous les rôles triés par libellé.
     *
     * @return les rôles
     */
    @Query("select r from Role r order by r.libelle")
    List<Role> listerTries();

    /**
     * Chaque rôle avec son nombre d'utilisateurs, trié par libellé.
     *
     * @return des paires {@code [Role, Long]}
     */
    @Query("select r, count(u) from Role r left join Utilisateur u on u.role = r group by r order by r.libelle")
    List<Object[]> listerAvecNombreUtilisateurs();

    /**
     * Nombre d'utilisateurs portant un rôle.
     *
     * @param roleId identifiant du rôle
     * @return le nombre d'utilisateurs
     */
    @Query("select count(u) from Utilisateur u where u.role.id = :id")
    long compterUtilisateurs(@Param("id") Long roleId);
}
