package j2e_assurance.dao.utilisateur;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.utilisateur.Role;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

/**
 * Accès aux rôles.
 */
public class RoleDAO extends GenericDAO<Role> {
    private EntityManager entityManager;

    /**
     * @param entityManager gestionnaire d'entités de la requête en cours
     */
    public RoleDAO(EntityManager entityManager) {
        super(entityManager,Role.class);
        this.entityManager = entityManager;
    }

    /**
     * Recherche un rôle par son libellé exact.
     *
     * @param libelle libellé du rôle
     * @return le rôle, ou vide s'il n'existe pas
     */
    public Optional<Role> trouverParLibelle(String libelle) {

        if(libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle ne doit pas être vide.");
        }

        return entityManager.createQuery("Select r from Role r WHERE r.libelle = :libelle",Role.class)
                .setParameter("libelle", libelle)
                .getResultStream()
                .findFirst();
    }

    /**
     * Verrouille en écriture la ligne du rôle jusqu'à la fin de la transaction en cours (select ... for update) :
     * deux transactions qui la demandent passent l'une après l'autre.
     *
     * @param libelle libellé du rôle
     */
    public void verrouillerParLibelle(String libelle) {
        entityManager.createQuery("Select r from Role r WHERE r.libelle = :libelle", Role.class)
                .setParameter("libelle", libelle)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
    }

    /**
     * Tous les rôles triés par libellé.
     *
     * @return les rôles
     */
    public List<Role> listerTries() {
        return entityManager.createQuery("select r from Role r order by r.libelle", Role.class).getResultList();
    }

    /**
     * Chaque rôle avec son nombre d'utilisateurs, trié par libellé.
     *
     * @return des paires {@code [Role, Long]}
     */
    public List<Object[]> listerAvecNombreUtilisateurs() {
        return entityManager.createQuery("select r, count(u) from Role r left join Utilisateur u on u.role = r"
                + " group by r order by r.libelle", Object[].class).getResultList();
    }

    /**
     * Nombre d'utilisateurs portant un rôle.
     *
     * @param roleId identifiant du rôle
     * @return le nombre d'utilisateurs
     */
    public long compterUtilisateurs(Long roleId) {
        return entityManager.createQuery("select count(u) from Utilisateur u where u.role.id = :id", Long.class)
                .setParameter("id", roleId)
                .getSingleResult();
    }
}
