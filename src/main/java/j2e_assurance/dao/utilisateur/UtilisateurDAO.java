package j2e_assurance.dao.utilisateur;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

public class UtilisateurDAO extends GenericDAO<Utilisateur> {
    private EntityManager entityManager;

    public UtilisateurDAO(EntityManager entityManager){
        super(entityManager, Utilisateur.class);
        this.entityManager = entityManager;
    }

    public Optional<Utilisateur> trouverParEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email ne doit pas être vide.");
        }

        return entityManager.createQuery("Select u from Utilisateur u WHERE u.email = :email", Utilisateur.class)
                    .setParameter("email", email)
                    .getResultStream()
                    .findFirst();
    }

    public boolean emailExiste(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("L'email ne doit pas être vide.");
        }

        return (entityManager.createQuery("Select COUNT(u) from Utilisateur u WHERE u.email = :email", Long.class)
                .setParameter("email", email)
                .getSingleResult() > 0);
    }

    public List<Utilisateur> trouverParRole(String libelle){
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Le libelle du rôle ne doit pas être vide.");
        }

        return entityManager.createQuery("select u from Utilisateur u where u.role.libelle = :libelle", Utilisateur.class)
        .setParameter("libelle", libelle)
        .getResultList();

    }

    public List<Utilisateur> trouverTousActifs(){
        return entityManager.createQuery("select u from Utilisateur u where u.actif = true ", Utilisateur.class)
        .getResultList();
    }


}
