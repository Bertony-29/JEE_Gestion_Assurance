package j2e_assurance.dao.utilisateur;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.utilisateur.Role;
import jakarta.persistence.EntityManager;

import java.util.Optional;

public class RoleDAO extends GenericDAO<Role> {
    private EntityManager entityManager;

    public RoleDAO(EntityManager entityManager) {
        super(entityManager,Role.class);
        this.entityManager = entityManager;
    }

    public Optional<Role> trouverParLibelle(String libelle) {

        if(libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle ne doit pas être vide.");
        }

        return entityManager.createQuery("Select r from Role r WHERE r.libelle = :libelle",Role.class)
                .setParameter("libelle", libelle)
                .getResultStream()
                .findFirst();
    }
}
