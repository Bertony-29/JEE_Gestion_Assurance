package j2e_assurance.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import j2e_assurance.dao.RoleDAO;
import j2e_assurance.dao.UtilisateurDAO;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

public class AuthService {

    private AuthService as;

    public void inscrire(String email, String motDePasse, String nom, String prenom, String numero, String adresse) {
        if (email == null || email.isBlank())
            throw new IllegalArgumentException("Le email est obligatoire !!");
        if (motDePasse == null || motDePasse.isBlank())
            throw new IllegalArgumentException("Le mot de passe est obligatoire !!");
        if (nom == null || nom.isBlank())
            throw new IllegalArgumentException("Le nom est obligatoire !!");
        if (prenom == null || prenom.isBlank())
            throw new IllegalArgumentException("Le prenom est obligatoire !!");
        if (numero == null || numero.isBlank())
            numero = null;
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
                throw new IllegalArgumentException("L'email est déja utilisé !!");
            et.begin();
            Role role = rdao.trouverParLibelle("CLIENT")
                    .orElseThrow(() -> new IllegalStateException("Le rôle CLIENT n'existe pas !!"));
            Utilisateur utilisateur = new Utilisateur(nom,prenom);
            utilisateur.setEmail(email);
            utilisateur.setMotDePasseHash(motDePasseHash);
            utilisateur.setNumero(numero);
            utilisateur.setAdresse(adresse);
            utilisateur.setRole(role);

            entityManager.persist(utilisateur);
            et.commit();
        } catch (RuntimeException e) {
            System.err.println("Erreur lors de la creation du profil !!");
            e.printStackTrace();
            if (et.isActive())
                et.rollback();
            throw e;
        } finally {
            entityManager.close();
        }

    }

    public Utilisateur authentifier(String email, String password){}
    public void changerMotDePasse(String motDePasse){}
}
