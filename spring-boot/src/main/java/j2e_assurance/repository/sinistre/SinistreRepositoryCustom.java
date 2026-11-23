package j2e_assurance.repository.sinistre;

import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import java.util.List;

/**
 * Requêtes des sinistres dont les conditions dépendent des paramètres (construites à l'exécution).
 */
public interface SinistreRepositoryCustom {

    /**
     * Recherche des sinistres, du plus récent au plus ancien, avec contrat et client chargés. Chaque critère null
     * est ignoré.
     *
     * @param clientId  client propriétaire du contrat
     * @param statut    statut recherché
     * @param contratId contrat concerné
     * @param terme     partie du numéro du sinistre ou du nom du client (nom, prénom ou « prénom nom »), sans
     *                  distinction de casse, comme la recherche des contrats
     * @return les sinistres, éventuellement aucun
     */
    List<Sinistre> rechercher(Long clientId, StatutSinistre statut, Long contratId, String terme);
}
