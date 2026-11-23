package j2e_assurance;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import j2e_assurance.repository.contrat.ContratRepository;
import j2e_assurance.repository.paiement.PaiementRepository;
import j2e_assurance.repository.sinistre.SinistreRepository;
import j2e_assurance.repository.typeassurance.TypeAssuranceRepository;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.support.BaseLocale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

/**
 * Le contexte Spring démarre sur la base locale : la fabrique JPA est créée avec {@code ddl-auto=validate} (les
 * entités correspondent aux tables) et les dépôts sont construits (requêtes {@code @Query} analysées au démarrage).
 * Ignoré sans base de test (voir {@link BaseLocale}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@BaseLocale
class DemarrageApplicationTest {

    @Autowired
    private ApplicationContext contexte;

    @Test
    void leContexteDemarreEtLesDepotsExistent() {
        assertNotNull(contexte.getBean(UtilisateurRepository.class));
        assertNotNull(contexte.getBean(TypeAssuranceRepository.class));
        assertNotNull(contexte.getBean(ContratRepository.class));
        assertNotNull(contexte.getBean(SinistreRepository.class));
        assertNotNull(contexte.getBean(PaiementRepository.class));
    }
}
