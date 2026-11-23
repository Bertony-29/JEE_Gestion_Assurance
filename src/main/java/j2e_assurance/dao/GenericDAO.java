package j2e_assurance.dao;

import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * DAO générique fournissant les opérations CRUD communes (trouver, ajouter, modifier,
 * supprimer, trouverTous) aux DAO qui travaillent avec un EntityManager reçu du service.
 *
 * @param <T> le type de l'entité manipulée, comme Utilisateur, Role,...
 */
public abstract class GenericDAO<T> {
    /** EntityManager reçu du service, partagé avec les sous-classes pour leurs requêtes propres. */
    protected final EntityManager em;

    private final Class<T> entityClass;

    /**
     * Initialise le DAO avec un EntityManager et le type
     * de l'entité qu'il doit manipuler.
     *
     * @param em l'EntityManager utilisé pour accéder à la base
     * @param entityClass la classe de l'entité concernée
     */
    public GenericDAO(EntityManager em, Class<T> entityClass) {
        this.em = em;
        this.entityClass = entityClass;
    }

    /**
     * Recherche une entité à partir de son identifiant.
     *
     * @param id identifiant de l'entité recherchée
     * @return l'entité trouvée, ou null si elle n'existe pas
     */
    public T trouver(Long id){
        return em.find(entityClass, id);
    }

    /**
     * Ajoute une entité.
     *
     * @param entity l'entité ajoutée.
     */
    public void ajouter(T entity){
        em.persist(entity);
    }

    /**
     * Recherche une entité par son identifiant et la supprime si elle existe.
     *
     * @param id identifiant de l'entité à supprimer
     */
    public void supprimer(Long id){
        T entity = em.find(entityClass, id);

        if (entity != null){
            em.remove(entity);
        }
    }

    /**
     * Fusionne les modifications d'une entité avec le contexte de persistance.
     *
     * @param entity l'entité contenant les modifications
     * @return l'instance gérée par l'EntityManager
     */
    public T modifier(T entity){
        return em.merge(entity);
    }


    /**
     * Récupère toutes les entités du type associé au DAO.
     *
     * @return la liste des entités, éventuellement vide
     */
    public List<T> trouverTous(){
        String requete = "SELECT e FROM "+entityClass.getSimpleName()+" e";
        List<T> liste = em.createQuery(requete, entityClass).getResultList();
        return liste;
    }

}
