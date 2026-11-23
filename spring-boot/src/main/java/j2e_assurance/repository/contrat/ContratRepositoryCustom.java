package j2e_assurance.repository.contrat;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import java.util.List;

/**
 * Requêtes des contrats dont les conditions dépendent des paramètres (construites à l'exécution).
 */
public interface ContratRepositoryCustom {

    /**
     * Recherche multicritère ; chaque critère null ou vide est ignoré.
     *
     * @param terme    morceau du numéro, du nom ou du prénom du client
     * @param statut   statut exact
     * @param typeId   identifiant du type d'assurance
     * @param clientId identifiant du client
     * @return les contrats trouvés (client et type chargés), les plus récents d'abord
     */
    List<Contrat> rechercher(String terme, StatutContrat statut, Long typeId, Long clientId);
}
