package j2e_assurance.util;

import j2e_assurance.persistence.JpaManager;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Point d'accès unique à JPA pour tout le code de l'application.
 * Façade de {@link JpaManager}, qui porte l'unique EntityManagerFactory.
 * Usage : un EntityManager par opération, fermé à la fin ; {@link #lire(Function)} et
 * {@link #ecrire(Function)} le font pour l'appelant (ouverture, transaction, annulation, fermeture).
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

    /**
     * Exécute une lecture sur un EntityManager neuf, fermé à la fin.
     *
     * @param lecture travail à faire avec l'EntityManager
     * @param <R>     type du résultat
     * @return le résultat de la lecture
     */
    public static <R> R lire(Function<EntityManager, R> lecture) {
        return lire(JPAUtil::getEntityManager, lecture);
    }

    /**
     * Exécute une lecture sur un EntityManager pris à une autre source (par exemple la base des tests).
     *
     * @param fournisseur fournit un EntityManager neuf
     * @param lecture     travail à faire avec l'EntityManager
     * @param <R>         type du résultat
     * @return le résultat de la lecture
     */
    public static <R> R lire(Supplier<EntityManager> fournisseur, Function<EntityManager, R> lecture) {
        try (EntityManager em = fournisseur.get()) {
            return lecture.apply(em);
        }
    }

    /**
     * Exécute une écriture dans une transaction : validée si tout va bien ; si une exception sort,
     * la transaction est annulée (si elle est encore active) et l'exception relancée telle quelle.
     * L'EntityManager est fermé dans tous les cas. Une traduction d'erreur propre à un service
     * (adresse déjà prise, clé étrangère) se fait chez l'appelant, autour de cet appel.
     *
     * @param ecriture travail à faire avec l'EntityManager
     * @param <R>      type du résultat
     * @return le résultat de l'écriture
     */
    public static <R> R ecrire(Function<EntityManager, R> ecriture) {
        return ecrire(JPAUtil::getEntityManager, ecriture);
    }

    /**
     * Comme {@link #ecrire(Function)}, sur un EntityManager pris à une autre source.
     *
     * @param fournisseur fournit un EntityManager neuf
     * @param ecriture    travail à faire avec l'EntityManager
     * @param <R>         type du résultat
     * @return le résultat de l'écriture
     */
    public static <R> R ecrire(Supplier<EntityManager> fournisseur, Function<EntityManager, R> ecriture) {
        try (EntityManager em = fournisseur.get()) {
            EntityTransaction transaction = em.getTransaction();
            try {
                transaction.begin();
                R resultat = ecriture.apply(em);
                transaction.commit();
                return resultat;
            } catch (RuntimeException e) {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
                throw e;
            }
        }
    }
}
