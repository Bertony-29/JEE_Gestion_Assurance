package j2e_assurance.service.typeassurance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import j2e_assurance.dto.typeassurance.FormulaireGarantie;
import j2e_assurance.dto.typeassurance.FormulaireTypeAssurance;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.repository.typeassurance.GarantieRepository;
import j2e_assurance.repository.typeassurance.TypeAssuranceRepository;
import j2e_assurance.service.typeassurance.TypeAssuranceService.Suppression;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Lecture de l'état SQL d'une erreur de base, qui choisit le message d'un refus, et traduction des refus de la base
 * (unicité, clé étrangère) par le service, avec des dépôts simulés : aucune base nécessaire.
 */
class TypeAssuranceServiceTest {

    private final TypeAssuranceRepository types = mock(TypeAssuranceRepository.class);
    private final GarantieRepository garanties = mock(GarantieRepository.class);
    private final PlatformTransactionManager gestionnaire = mock(PlatformTransactionManager.class);
    private final TypeAssuranceService service = new TypeAssuranceService(types, garanties, gestionnaire);

    private static DataIntegrityViolationException refus(String etatSql) {
        return new DataIntegrityViolationException("refus de la base", new SQLException("refus", etatSql));
    }

    private static FormulaireTypeAssurance formulaireType() {
        FormulaireTypeAssurance formulaire = new FormulaireTypeAssurance("Nouveau", "Description", "100", "NOUVEAU",
                new String[0]);
        assertEquals(0, formulaire.valider().size());
        return formulaire;
    }

    @Test
    void etatSqlTrouveLEtatDansLaChaineDesCauses() {
        Throwable erreur = new RuntimeException("jpa",
                new RuntimeException("hibernate", new SQLException("x", "23503")));
        assertEquals("23503", TypeAssuranceService.etatSql(erreur));
        assertEquals("23505", TypeAssuranceService.etatSql(new SQLException("x", "23505")));
    }

    @Test
    void etatSqlRenvoieNullSansSqlException() {
        assertNull(TypeAssuranceService.etatSql(new RuntimeException("a", new IllegalStateException("b"))));
        assertNull(TypeAssuranceService.etatSql(new RuntimeException("seul")));
        assertNull(TypeAssuranceService.etatSql(null));
    }

    @Test
    void etatSqlIgnoreUneSqlExceptionSansEtat() {
        assertNull(TypeAssuranceService.etatSql(new SQLException("sans état")));
    }

    @Test
    void uneViolationDUniciteALEcritureDUnTypeDonneUnMessageEtAnnuleLaTransaction() {
        when(types.saveAndFlush(any())).thenThrow(refus("23505"));
        Map<String, String> erreurs = new LinkedHashMap<>();

        assertNull(service.enregistrerType(null, formulaireType(), erreurs));

        assertEquals("Un type d'assurance porte déjà ce nom ou ce code.", erreurs.get("nom"));
        verify(gestionnaire).rollback(any());
        verify(gestionnaire, never()).commit(any());
    }

    @Test
    void uneAutreErreurDeBaseALEcritureDUnTypeEstRelancee() {
        DataIntegrityViolationException autre = refus("23502");
        when(types.saveAndFlush(any())).thenThrow(autre);
        Map<String, String> erreurs = new LinkedHashMap<>();

        assertSame(autre, assertThrows(DataIntegrityViolationException.class,
                () -> service.enregistrerType(null, formulaireType(), erreurs)));

        assertEquals(0, erreurs.size());
    }

    @Test
    void uneViolationDUniciteALEcritureDUneGarantieDonneUnMessage() {
        when(garanties.saveAndFlush(any())).thenThrow(refus("23505"));
        Map<String, String> erreurs = new LinkedHashMap<>();

        assertNull(service.enregistrerGarantie(null, new FormulaireGarantie("Vol", null), erreurs));

        assertEquals("Une garantie porte déjà ce nom.", erreurs.get("nom"));
        verify(gestionnaire).rollback(any());
    }

    @Test
    void uneViolationDeCleEtrangereRefuseLaSuppressionDUnType() {
        TypeAssurance type = new TypeAssurance("Auto", null, new BigDecimal("450.00"));
        when(types.findById(5L)).thenReturn(Optional.of(type));
        doThrow(refus("23503")).when(types).flush();

        assertEquals(Suppression.UTILISEE, service.supprimerType(5L));

        verify(gestionnaire).rollback(any());
        verify(gestionnaire, never()).commit(any());
    }

    @Test
    void uneViolationDeCleEtrangereRefuseLaSuppressionDUneGarantie() {
        when(garanties.findById(5L)).thenReturn(Optional.of(new Garantie("Vol", null)));
        doThrow(refus("23503")).when(garanties).flush();

        assertEquals(Suppression.UTILISEE, service.supprimerGarantie(5L));

        verify(gestionnaire).rollback(any());
    }

    @Test
    void uneCleRestrictRefuseLaSuppressionDUneGarantieProposeeParUnType() {
        when(garanties.findById(5L)).thenReturn(Optional.of(new Garantie("Vol", null)));
        doThrow(refus("23001")).when(garanties).flush();

        assertEquals(Suppression.UTILISEE, service.supprimerGarantie(5L));

        verify(gestionnaire).rollback(any());
    }

    @Test
    void uneAutreErreurALaSuppressionEstRelancee() {
        when(garanties.findById(5L)).thenReturn(Optional.of(new Garantie("Vol", null)));
        doThrow(refus("40001")).when(garanties).flush();

        assertThrows(DataIntegrityViolationException.class, () -> service.supprimerGarantie(5L));
    }

    @Test
    void supprimerUneDonneeInconnueNeSupprimeRien() {
        when(types.findById(9L)).thenReturn(Optional.empty());
        when(garanties.findById(9L)).thenReturn(Optional.empty());

        assertEquals(Suppression.INTROUVABLE, service.supprimerType(9L));
        assertEquals(Suppression.INTROUVABLE, service.supprimerGarantie(9L));

        verify(types, never()).delete(any());
        verify(garanties, never()).delete(any());
    }
}
