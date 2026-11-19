package j2e_assurance.dao.typeassurance;

import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.persistence.BaseDeTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.codeUnique;
import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.compterAssociations;
import static j2e_assurance.dao.typeassurance.DonneesDeTestTypeAssurance.nomUnique;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture et écriture des types d'assurance et des garanties sur la base de test (script sql/02 joué).
 * Tout ce que les tests créent porte un nom préfixé TEST-P2- et est supprimé après chaque test.
 * Ignoré sans base de test (voir {@link BaseDeTest}).
 */
class TypeAssuranceDAOBaseTest extends BaseDeTest {

    @AfterEach
    void nettoyer() {
        try (EntityManager em = nouvelEntityManager()) {
            DonneesDeTestTypeAssurance.nettoyer(em);
        }
    }

    /** Écrit une garantie dans sa propre transaction et renvoie son identifiant. */
    private static Long creerGarantie(String nom) {
        try (EntityManager em = nouvelEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            Garantie garantie = new Garantie(nom, "Garantie de test");
            new GarantieDAO(em).ajouter(garantie);
            tx.commit();
            return garantie.getId();
        }
    }

    /** Écrit un type (avec ses garanties) dans sa propre transaction et renvoie son identifiant. */
    private static Long creerType(String nom, String code, boolean actif, Long... garantieIds) {
        try (EntityManager em = nouvelEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            TypeAssurance type = new TypeAssurance(nom, "Type de test", new BigDecimal("123.45"));
            type.setCode(code);
            type.setActif(actif);
            for (Long id : garantieIds) {
                type.ajouterGarantie(em.getReference(Garantie.class, id));
            }
            new TypeAssuranceDAO(em).ajouter(type);
            tx.commit();
            return type.getId();
        }
    }

    @Test
    void lesTypesActifsChargentLeursGaranties() {
        try (EntityManager em = nouvelEntityManager()) {
            List<TypeAssurance> actifs = new TypeAssuranceDAO(em).trouverActifs();
            assertNotNull(actifs);
            for (TypeAssurance type : actifs) {
                type.getGaranties().forEach(garantie -> assertNotNull(garantie.getNom()));
                assertEquals(type.getId(), new TypeAssuranceDAO(em).trouverParNom(type.getNom()).getId());
            }
        }
    }

    @Test
    void lesGarantiesSontRetrouveesParLeurNom() {
        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            for (Garantie garantie : dao.trouverToutesTriees()) {
                assertTrue(dao.nomExisteDeja(garantie.getNom()));
            }
        }
    }

    @Test
    void unTypeCreeAvecDeuxGarantiesRetrouveSonAssociation() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long g2 = creerGarantie(nomUnique("g2"));
        Long typeId = creerType(nomUnique("type"), codeUnique(), true, g1, g2);

        try (EntityManager em = nouvelEntityManager()) {
            TypeAssurance relu = new TypeAssuranceDAO(em).trouver(typeId);
            assertEquals(Set.of(g1, g2), relu.getGaranties().stream().map(Garantie::getId).collect(Collectors.toSet()));
            assertEquals(2, compterAssociations(em, typeId));
            Garantie premiere = em.find(Garantie.class, g1);
            assertTrue(relu.proposeGarantie(premiere));
            assertEquals(0, new BigDecimal("123.45").compareTo(relu.getPrixBase()));
            assertTrue(relu.isActif());
        }
    }

    @Test
    void trouverParNomEtParCodeRetrouventLeType() {
        String nom = nomUnique("type");
        String code = codeUnique();
        Long typeId = creerType(nom, code, true);

        try (EntityManager em = nouvelEntityManager()) {
            TypeAssuranceDAO dao = new TypeAssuranceDAO(em);
            assertEquals(typeId, dao.trouverParNom(nom).getId());
            assertEquals(typeId, dao.trouverParCode(code).getId());
            assertTrue(dao.nomExisteDeja(nom));
            assertNull(dao.trouverParNom(nom + "-absent"));
            assertNull(dao.trouverParCode("ABSENT_" + code));
            assertFalse(dao.nomExisteDeja(nom + "-absent"));
        }
    }

    @Test
    void nomPrisParUnAutreIgnoreLaCasseEtLeTypeExclu() {
        String nom = nomUnique("type");
        Long typeId = creerType(nom, null, true);

        try (EntityManager em = nouvelEntityManager()) {
            TypeAssuranceDAO dao = new TypeAssuranceDAO(em);
            assertTrue(dao.nomPrisParUnAutre(nom, null));
            assertTrue(dao.nomPrisParUnAutre(nom.toLowerCase(), null));
            assertTrue(dao.nomPrisParUnAutre(nom.toUpperCase(), -5L));
            assertFalse(dao.nomPrisParUnAutre(nom, typeId));
            assertFalse(dao.nomPrisParUnAutre(nom.toLowerCase(), typeId));
            assertFalse(dao.nomPrisParUnAutre(nom + "-autre", null));
        }
    }

    @Test
    void codePrisParUnAutreDistingueLeTypeExclu() {
        String code = codeUnique();
        Long typeId = creerType(nomUnique("type"), code, true);

        try (EntityManager em = nouvelEntityManager()) {
            TypeAssuranceDAO dao = new TypeAssuranceDAO(em);
            assertTrue(dao.codePrisParUnAutre(code, null));
            assertFalse(dao.codePrisParUnAutre(code, typeId));
            assertFalse(dao.codePrisParUnAutre(code + "_X", null));
        }
    }

    @Test
    void lesTypesActifsExcluentLesTypesDesactives() {
        Long actif = creerType(nomUnique("actif"), null, true);
        Long inactif = creerType(nomUnique("inactif"), null, false);

        try (EntityManager em = nouvelEntityManager()) {
            TypeAssuranceDAO dao = new TypeAssuranceDAO(em);
            Set<Long> idsActifs = dao.trouverActifs().stream().map(TypeAssurance::getId).collect(Collectors.toSet());
            assertTrue(idsActifs.contains(actif));
            assertFalse(idsActifs.contains(inactif));
            Set<Long> tous = dao.trouverTousTries().stream().map(TypeAssurance::getId).collect(Collectors.toSet());
            assertTrue(tous.contains(actif));
            assertTrue(tous.contains(inactif));
        }
    }

    @Test
    void uneModificationEstRelueApresValidation() {
        Long typeId = creerType(nomUnique("avant"), null, true);
        String nouveauNom = nomUnique("apres");

        try (EntityManager em = nouvelEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            TypeAssurance type = new TypeAssuranceDAO(em).trouver(typeId);
            type.setNom(nouveauNom);
            type.setActif(false);
            tx.commit();
        }
        try (EntityManager em = nouvelEntityManager()) {
            TypeAssurance relu = new TypeAssuranceDAO(em).trouver(typeId);
            assertEquals(nouveauNom, relu.getNom());
            assertFalse(relu.isActif());
        }
    }

    @Test
    void supprimerUnTypeRetireSesAssociationsMaisPasSesGaranties() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long typeId = creerType(nomUnique("type"), null, true, g1);

        try (EntityManager em = nouvelEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            new TypeAssuranceDAO(em).supprimer(typeId);
            tx.commit();
        }
        try (EntityManager em = nouvelEntityManager()) {
            assertNull(new TypeAssuranceDAO(em).trouver(typeId));
            assertEquals(0, compterAssociations(em, typeId));
            assertNotNull(new GarantieDAO(em).trouver(g1));
        }
    }

    @Test
    void trouverUneGarantieParNomEtParId() {
        String nom = nomUnique("garantie");
        Long id = creerGarantie(nom);

        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            assertEquals(id, dao.trouverParNom(nom).getId());
            assertNull(dao.trouverParNom(nom + "-absente"));
            assertEquals(nom, dao.trouver(id).getNom());
            assertTrue(dao.trouverToutesTriees().stream().anyMatch(g -> g.getId().equals(id)));
        }
    }

    @Test
    void nomPrisParUneAutreIgnoreLaCasseEtLaGarantieExclue() {
        String nom = nomUnique("garantie");
        Long id = creerGarantie(nom);

        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            assertTrue(dao.nomPrisParUneAutre(nom, null));
            assertTrue(dao.nomPrisParUneAutre(nom.toLowerCase(), null));
            assertTrue(dao.nomPrisParUneAutre(nom.toUpperCase(), -5L));
            assertFalse(dao.nomPrisParUneAutre(nom, id));
            assertFalse(dao.nomPrisParUneAutre(nom.toLowerCase(), id));
            assertFalse(dao.nomPrisParUneAutre(nom + "-autre", null));
        }
    }

    @Test
    void uneGarantieEstUtiliseeSeulementSiUnTypeLaPropose() {
        Long libre = creerGarantie(nomUnique("libre"));
        Long proposee = creerGarantie(nomUnique("proposee"));
        creerType(nomUnique("type"), null, true, proposee);

        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            assertFalse(dao.estUtilisee(libre));
            assertTrue(dao.estUtilisee(proposee));
        }
    }

    @Test
    void trouverParIdsIgnoreLesIdentifiantsInconnusEtAccepteLaListeVide() {
        Long g1 = creerGarantie(nomUnique("g1"));
        Long g2 = creerGarantie(nomUnique("g2"));

        try (EntityManager em = nouvelEntityManager()) {
            GarantieDAO dao = new GarantieDAO(em);
            assertTrue(dao.trouverParIds(List.of()).isEmpty());
            Set<Long> trouvees = dao.trouverParIds(List.of(g1, g2, Long.MAX_VALUE)).stream()
                    .map(Garantie::getId).collect(Collectors.toSet());
            assertEquals(Set.of(g1, g2), trouvees);
        }
    }
}
