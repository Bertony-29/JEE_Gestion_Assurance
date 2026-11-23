package j2e_assurance.repository.utilisateur;

import j2e_assurance.model.utilisateur.Utilisateur;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Locale;

/**
 * Implémentation de {@link UtilisateurRepositoryCustom} : requête JPQL de la version J2EE, conditions ajoutées
 * selon les paramètres fournis.
 */
public class UtilisateurRepositoryImpl implements UtilisateurRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Utilisateur> rechercher(String texte, String libelle) {
        StringBuilder jpql = new StringBuilder("select u from Utilisateur u join fetch u.role r where 1 = 1");
        if (texte != null) {
            jpql.append(" and (lower(u.nom) like :motif or lower(u.prenom) like :motif or lower(u.email) like :motif)");
        }
        if (libelle != null) {
            jpql.append(" and r.libelle = :libelle");
        }
        jpql.append(" order by u.nom, u.prenom, u.id");
        TypedQuery<Utilisateur> requete = entityManager.createQuery(jpql.toString(), Utilisateur.class);
        if (texte != null) {
            requete.setParameter("motif", "%" + echapper(texte.toLowerCase(Locale.ROOT)) + "%");
        }
        if (libelle != null) {
            requete.setParameter("libelle", libelle);
        }
        return requete.getResultList();
    }

    /** Neutralise les jokers de LIKE saisis par l'utilisateur (échappement par défaut de PostgreSQL). */
    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
