package j2e_assurance.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gère l'unique EntityManagerFactory de l'application web.
 * Le reste du code y accède par la façade {@code j2e_assurance.util.JPAUtil}.
 * Si la base n'est pas joignable au démarrage, une nouvelle tentative est faite
 * à la demande (au plus une toutes les {@value #DELAI_NOUVELLE_TENTATIVE_MS} ms).
 */
public final class JpaManager {
    /** Nom de l'unité de persistance déclarée dans persistence.xml. */
    public static final String PERSISTENCE_UNIT = "connexionSupabase";

    /** Délai minimal entre deux tentatives d'ouverture automatique, en millisecondes. */
    static final long DELAI_NOUVELLE_TENTATIVE_MS = 15_000L;

    private static final Logger JOURNAL = Logger.getLogger(JpaManager.class.getName());

    private static EntityManagerFactory entityManagerFactory;
    private static long derniereTentative;

    private JpaManager() {
    }

    /**
     * Ouvre la fabrique avec la configuration donnée (sans effet si elle est déjà ouverte).
     *
     * @param configuration adresse, utilisateur, mot de passe et mode hbm2ddl
     * @throws IllegalStateException si la base n'est pas joignable ou si le schéma ne concorde pas
     */
    public static synchronized void initialiser(DatabaseConfig configuration) {
        Objects.requireNonNull(configuration, "La configuration est obligatoire.");
        if (estDisponible()) {
            return;
        }
        derniereTentative = System.currentTimeMillis();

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

    /**
     * Crée un EntityManager neuf, à fermer par l'appelant.
     * Si la fabrique n'est pas ouverte, tente de l'ouvrir depuis l'environnement.
     *
     * @return un EntityManager neuf
     * @throws BaseIndisponibleException si la base n'est pas configurée ou pas joignable
     */
    public static synchronized EntityManager creerEntityManager() {
        if (!estDisponible()) {
            tenterOuverture();
        }
        return entityManagerFactory.createEntityManager();
    }

    /**
     * Indique si la fabrique est ouverte.
     *
     * @return vrai si la base est utilisable
     */
    public static synchronized boolean estDisponible() {
        return entityManagerFactory != null && entityManagerFactory.isOpen();
    }

    /** Ferme la fabrique (arrêt de l'application). */
    public static synchronized void fermer() {
        if (entityManagerFactory != null && entityManagerFactory.isOpen()) {
            entityManagerFactory.close();
        }
        entityManagerFactory = null;
        derniereTentative = 0L;
    }

    private static void tenterOuverture() {
        Optional<DatabaseConfig> configuration;
        try {
            configuration = DatabaseConfig.depuisEnvironnement();
        } catch (IllegalArgumentException exception) {
            throw new BaseIndisponibleException("Configuration de la base invalide : " + exception.getMessage());
        }
        if (configuration.isEmpty()) {
            throw new BaseIndisponibleException(
                    "La base de données n'est pas configurée (variable SUPABASE_DB_PASSWORD absente).");
        }
        if (System.currentTimeMillis() - derniereTentative < DELAI_NOUVELLE_TENTATIVE_MS) {
            throw new BaseIndisponibleException("La base de données est momentanément indisponible.");
        }
        try {
            initialiser(configuration.orElseThrow());
            JOURNAL.info("Connexion PostgreSQL ouverte : " + configuration.orElseThrow().descriptionSecurisee());
        } catch (RuntimeException exception) {
            JOURNAL.log(Level.WARNING, "Connexion PostgreSQL indisponible.", exception);
            throw new BaseIndisponibleException("La base de données est momentanément indisponible.", exception);
        }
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
