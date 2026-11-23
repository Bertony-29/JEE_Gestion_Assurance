package j2e_assurance.support;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat de test des paiements : prime annuelle 541,00, commencé il y a trois mois, valable un an, ACTIF, rattaché
 * au premier client et au premier type d'assurance du jeu de démonstration.
 */
public final class ContratDeTest {

    /** Prime annuelle du contrat de test. */
    public static final BigDecimal PRIME = new BigDecimal("541.00");

    private ContratDeTest() {
    }

    /**
     * Crée le contrat de test, l'écrit en base (flush) et le rend. À appeler dans une transaction ouverte.
     *
     * @param em gestionnaire d'entités rattaché à cette transaction
     * @return le contrat ACTIF créé
     */
    public static Contrat creer(EntityManager em) {
        Utilisateur client = em.createQuery(
                        "SELECT u FROM Utilisateur u WHERE u.role.libelle = 'CLIENT' ORDER BY u.id", Utilisateur.class)
                .setMaxResults(1).getSingleResult();
        Long typeId = ((Number) em.createNativeQuery("SELECT id FROM types_assurance ORDER BY id")
                .setMaxResults(1).getSingleResult()).longValue();
        Contrat contrat = new Contrat("TEST-M2-" + System.nanoTime() % 1_000_000_000L,
                LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), PRIME, client, typeId);
        contrat.activer();
        em.persist(contrat);
        em.flush();
        return contrat;
    }
}
