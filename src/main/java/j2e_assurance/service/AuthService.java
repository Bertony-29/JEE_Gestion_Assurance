package j2e_assurance.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import j2e_assurance.dao.utilisateur.RoleDAO;
import j2e_assurance.dao.utilisateur.UtilisateurDAO;
import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.exceptions.EmailDejaUtiliseException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

public class AuthService {


    public void inscrire(String email, String motDePasse, String nom, String prenom, String telephone, String adresse) {
        if (email == null || email.isBlank())
            throw new IllegalArgumentException("Le email est obligatoire !!");
        if (motDePasse == null || motDePasse.isBlank())
            throw new IllegalArgumentException("Le mot de passe est obligatoire !!");
        if (nom == null || nom.isBlank())
            throw new IllegalArgumentException("Le nom est obligatoire !!");
        if (prenom == null || prenom.isBlank())
            throw new IllegalArgumentException("Le prenom est obligatoire !!");
        if (telephone == null || telephone.isBlank())
            telephone = null;
        if (adresse == null || adresse.isBlank())
            adresse = null;


        EntityManager entityManager = JPAUtil.getEntityManager();
         String motDePasseHash = BCrypt.withDefaults()
                .hashToString(12, motDePasse.toCharArray());
         EntityTransaction et = entityManager.getTransaction();

        try {
            UtilisateurDAO udao = new UtilisateurDAO(entityManager);
            RoleDAO rdao = new RoleDAO(entityManager);
            if (udao.emailExiste(email))
                throw new EmailDejaUtiliseException("L'email est déja utilisé !!");
            et.begin();
            Role role = rdao.trouverParLibelle("CLIENT")
                    .orElseThrow(() -> new IllegalStateException("Le rôle CLIENT n'existe pas !!"));
            Utilisateur utilisateur = new Utilisateur(nom,prenom);
            utilisateur.setEmail(email);
            utilisateur.setMotDePasseHash(motDePasseHash);
            utilisateur.setNumero(telephone);
            utilisateur.setAdresse(adresse);
            utilisateur.setRole(role);

            entityManager.persist(utilisateur);
            et.commit();
        } catch (EmailDejaUtiliseException e) {
            System.err.println("Erreur lors de la creation du profil !!");
            e.printStackTrace();
            if (et.isActive())
                et.rollback();
            throw e;
        } finally {
            entityManager.close();
        }

    }

    public Utilisateur authentifier(String email, String motDePasse) throws AuthentificationException{
        if (email == null || email.isBlank())
            throw new IllegalArgumentException("Le email est obligatoire !!");
        if (motDePasse == null || motDePasse.isBlank())
            throw new IllegalArgumentException("Le mot de passe est obligatoire !!");

        EntityManager entityManager = JPAUtil.getEntityManager();
        try {
            UtilisateurDAO udao = new UtilisateurDAO(entityManager);
            Utilisateur utilisateur = udao.trouverParEmail(email)
                    .orElseThrow(() -> new AuthentificationException("Probleme d'authentification"));
            String motDePasseHash = utilisateur.getMotDePasseHash();
            BCrypt.Result resultat = BCrypt.verifyer()
                    .verify(motDePasse.toCharArray(), motDePasseHash);
            boolean valide = resultat.verified;
            if (!valide)
                throw new AuthentificationException("Probleme d'authentification");

            if (utilisateur.isActif()){
                return utilisateur;
            } else {
                throw new AuthentificationException("Probleme d'authentification");
            }

        } finally {
            entityManager.close();
        }
    }

    public void modifierMotDePasse(long utilisateurId,
    String ancienMotDePasse, String nouveauMotDePasse) {

            if (ancienMotDePasse == null || ancienMotDePasse.isBlank()
                    || nouveauMotDePasse == null || nouveauMotDePasse.isBlank()) {
                throw new IllegalArgumentException("Tous les champs sont obligatoires.");
            }

            if (nouveauMotDePasse.length() < 8) {
                throw new IllegalArgumentException(
                        "Le nouveau mot de passe doit contenir au moins 8 caractères."
                );
            }

            EntityManager em = JPAUtil.getEntityManager();
            EntityTransaction transaction = em.getTransaction();

            try {
                transaction.begin();

                UtilisateurDAO utilisateurDAO = new UtilisateurDAO(em);
                Utilisateur utilisateur = utilisateurDAO.trouver(utilisateurId);

                if (utilisateur == null) {
                    throw new IllegalArgumentException("Utilisateur introuvable.");
                }

                BCrypt.Result resultat = BCrypt.verifyer().verify(
                        ancienMotDePasse.toCharArray(),
                        utilisateur.getMotDePasseHash()
                );

                if (!resultat.verified) {
                    throw new IllegalArgumentException("Ancien mot de passe incorrect.");
                }

                String nouveauHash = BCrypt.withDefaults()
                        .hashToString(12, nouveauMotDePasse.toCharArray());

                utilisateur.setMotDePasseHash(nouveauHash);

                transaction.commit();

            } catch (RuntimeException e) {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
                throw e;

            } finally {
                em.close();
            }
    }
}
