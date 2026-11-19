package j2e_assurance.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Objects;

/** Gère l'unique EntityManagerFactory de l'application web. */
public final class JpaManager {
    private static final String PERSISTENCE_UNIT = "connexionSupabase";

    private static EntityManagerFactory entityManagerFactory;

    private JpaManager() {
    }

    public static synchronized void initialiser(DatabaseConfig configuration) {
        Objects.requireNonNull(configuration, "La configuration est obligatoire.");
        if (estDisponible()) {
            return;
        }

        EntityManagerFactory nouvelleFactory = null;
        try {
            nouvelleFactory = Persistence.createEntityManagerFactory(
                    PERSISTENCE_UNIT, configuration.proprietesJpa());
            verifierConnexion(nouvelleFactory);
            entityManagerFactory = nouvelleFactory;
        } catch (RuntimeException exception) {
            if (nouvelleFactory != null && nouvelleFactory.isOpen()) {
                nouvelleFactory.close();
            }
            throw new IllegalStateException("Impossible d'initialiser la connexion PostgreSQL.", exception);
        }
    }

    public static synchronized EntityManager creerEntityManager() {
        if (!estDisponible()) {
            throw new IllegalStateException("La connexion JPA n'est pas initialisée.");
        }
        return entityManagerFactory.createEntityManager();
    }

    public static synchronized boolean estDisponible() {
        return entityManagerFactory != null && entityManagerFactory.isOpen();
    }

    public static synchronized void fermer() {
        if (entityManagerFactory != null && entityManagerFactory.isOpen()) {
            entityManagerFactory.close();
        }
        entityManagerFactory = null;
    }

    private static void verifierConnexion(EntityManagerFactory factory) {
        try (EntityManager entityManager = factory.createEntityManager()) {
            Object resultat = entityManager.createNativeQuery("SELECT 1").getSingleResult();
            if (!(resultat instanceof Number nombre) || nombre.intValue() != 1) {
                throw new IllegalStateException("La requête de contrôle PostgreSQL a échoué.");
            }
        }
    }
}
