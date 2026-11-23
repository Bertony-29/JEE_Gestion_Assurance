package j2e_assurance.repository.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import java.util.List;

/**
 * Requêtes des utilisateurs dont les conditions dépendent des paramètres (construites à l'exécution).
 */
public interface UtilisateurRepositoryCustom {

    /**
     * Recherche par texte (nom, prénom ou email, sans casse) et par rôle, triée par nom puis prénom.
     *
     * @param texte   texte cherché, ou {@code null} pour tous
     * @param libelle libellé du rôle, ou {@code null} pour tous les rôles
     * @return les utilisateurs correspondants, avec leur rôle chargé
     */
    List<Utilisateur> rechercher(String texte, String libelle);
}
