package j2e_assurance.dao.typeassurance;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Outils communs aux tests avec base des types d'assurance et des garanties : noms uniques
 * préfixés {@value #PREFIXE} et nettoyage de tout ce que les tests ont créé.
 * Les données existantes ne sont jamais touchées : seules les lignes dont le nom commence
 * par le préfixe (sans tenir compte de la casse) sont supprimées.
 */
public final class DonneesDeTestTypeAssurance {

    /** Préfixe de tout nom créé par un test. */
    public static final String PREFIXE = "TEST-P2-";

    private static final AtomicInteger COMPTEUR = new AtomicInteger();

    private DonneesDeTestTypeAssurance() {
    }

    /**
     * Nom unique (préfixe, horodatage, numéro d'ordre) d'au plus 100 caractères.
     *
     * @param etiquette mot court qui dit à quoi sert la donnée
     * @return le nom
     */
    public static String nomUnique(String etiquette) {
        return PREFIXE + System.currentTimeMillis() + "-" + COMPTEUR.incrementAndGet() + "-" + etiquette;
    }

    /**
     * Code unique en majuscules (forme acceptée par le formulaire) d'au plus 30 caractères.
     *
     * @return le code
     */
    public static String codeUnique() {
        return "TESTP2_" + System.currentTimeMillis() + "_" + COMPTEUR.incrementAndGet();
    }

    /**
     * Supprime les types puis les garanties créés par les tests (les associations partent avec les types).
     *
     * @param em EntityManager ouvert, fermé par l'appelant
     */
    public static void nettoyer(EntityManager em) {
        EntityTransaction tx = em.getTransaction();
        tx.begin();
        try {
            em.createNativeQuery("DELETE FROM types_assurance WHERE nom ILIKE :motif")
                    .setParameter("motif", PREFIXE + "%")
                    .executeUpdate();
            em.createNativeQuery("DELETE FROM garanties WHERE nom ILIKE :motif")
                    .setParameter("motif", PREFIXE + "%")
                    .executeUpdate();
            tx.commit();
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        }
    }

    /**
     * Nombre de lignes d'association pour un type, lues directement en base.
     *
     * @param em EntityManager ouvert, fermé par l'appelant
     * @param typeId identifiant du type
     * @return le nombre d'associations type et garantie
     */
    public static long compterAssociations(EntityManager em, Long typeId) {
        Number nb = (Number) em.createNativeQuery(
                        "SELECT COUNT(*) FROM type_assurance_garanties WHERE type_assurance_id = :id")
                .setParameter("id", typeId)
                .getSingleResult();
        return nb.longValue();
    }

    /**
     * Nombre de types portant ce nom (sans tenir compte de la casse), lu directement en base.
     *
     * @param em EntityManager ouvert, fermé par l'appelant
     * @param nom nom recherché
     * @return le nombre de types
     */
    public static long compterTypesParNom(EntityManager em, String nom) {
        Number nb = (Number) em.createNativeQuery("SELECT COUNT(*) FROM types_assurance WHERE LOWER(nom) = LOWER(:nom)")
                .setParameter("nom", nom)
                .getSingleResult();
        return nb.longValue();
    }
}
