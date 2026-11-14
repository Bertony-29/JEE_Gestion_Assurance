package j2e_assurance.service.contrat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import j2e_assurance.dao.contrat.ContratDAO;
import j2e_assurance.model.contrat.Contrat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Orchestre les cas d'utilisation du cycle de vie d'un contrat. */
public class ContratService {
    private final EntityManager entityManager;
    private final ContratDAO contratDAO;

    public ContratService(EntityManager entityManager) {
        this.entityManager = Objects.requireNonNull(entityManager);
        this.contratDAO = new ContratDAO(entityManager);
    }

    public Contrat creer(Contrat contrat) {
        Objects.requireNonNull(contrat, "Le contrat est obligatoire.");
        return dansTransaction(() -> {
            verifierNumeroDisponible(contrat.getNumero());
            contratDAO.ajouter(contrat);
            return contrat;
        });
    }

    public Contrat activer(Long contratId) { return changerStatut(contratId, Contrat::activer); }
    public Contrat suspendre(Long contratId) { return changerStatut(contratId, Contrat::suspendre); }
    public Contrat resilier(Long contratId) { return changerStatut(contratId, Contrat::resilier); }
    public Contrat expirer(Long contratId) { return changerStatut(contratId, Contrat::expirer); }

    public Contrat renouveler(Long contratId, String nouveauNumero,
                              LocalDate dateDebut, LocalDate dateFin, BigDecimal prime) {
        return dansTransaction(() -> {
            verifierNumeroDisponible(nouveauNumero);
            Contrat contratActuel = exigerContrat(contratId);
            Contrat renouvellement = contratActuel.renouveler(
                    nouveauNumero, dateDebut, dateFin, prime);
            contratDAO.ajouter(renouvellement);
            return renouvellement;
        });
    }

    public Contrat consulter(Long contratId) { return exigerContrat(contratId); }
    public List<Contrat> rechercher(String terme) { return contratDAO.rechercher(terme); }

    public List<Contrat> consulterParClient(Long clientId) {
        Objects.requireNonNull(clientId, "L'identifiant du client est obligatoire.");
        return contratDAO.trouverParClient(clientId);
    }

    private Contrat changerStatut(Long contratId, ActionContrat action) {
        return dansTransaction(() -> {
            Contrat contrat = exigerContrat(contratId);
            action.executer(contrat);
            return contrat;
        });
    }

    private Contrat exigerContrat(Long contratId) {
        Objects.requireNonNull(contratId, "L'identifiant du contrat est obligatoire.");
        Contrat contrat = contratDAO.trouver(contratId);
        if (contrat == null) throw new IllegalArgumentException("Contrat introuvable : " + contratId);
        return contrat;
    }

    private void verifierNumeroDisponible(String numero) {
        if (contratDAO.numeroExiste(numero)) {
            throw new IllegalArgumentException("Ce numéro de contrat existe déjà : " + numero);
        }
    }

    private <T> T dansTransaction(Operation<T> operation) {
        EntityTransaction transaction = entityManager.getTransaction();
        boolean transactionDemarreeIci = !transaction.isActive();
        if (transactionDemarreeIci) transaction.begin();
        try {
            T resultat = operation.executer();
            if (transactionDemarreeIci) transaction.commit();
            return resultat;
        } catch (RuntimeException exception) {
            if (transactionDemarreeIci && transaction.isActive()) transaction.rollback();
            throw exception;
        }
    }

    @FunctionalInterface private interface ActionContrat { void executer(Contrat contrat); }
    @FunctionalInterface private interface Operation<T> { T executer(); }
}
