package j2e_assurance.util;

import j2e_assurance.persistence.JpaManager;
import jakarta.persistence.EntityManager;

/**
 * Point d'accès unique à JPA pour tout le code de l'application.
 * Façade de {@link JpaManager}, qui porte l'unique EntityManagerFactory.
 * Usage : un EntityManager par requête, fermé en {@code finally} (ou try-with-resources).
 */
public final class JPAUtil {

    private JPAUtil() {
    }

    /**
     * Crée un EntityManager neuf, à fermer par l'appelant.
     *
     * @return un EntityManager neuf
     * @throws j2e_assurance.persistence.BaseIndisponibleException si la base n'est pas joignable
     */
    public static EntityManager getEntityManager() {
        return JpaManager.creerEntityManager();
    }

    /**
     * Indique si la base est actuellement utilisable.
     *
     * @return vrai si l'EntityManagerFactory est ouverte
     */
    public static boolean estDisponible() {
        return JpaManager.estDisponible();
    }
}
