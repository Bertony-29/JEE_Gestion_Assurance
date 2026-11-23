package j2e_assurance.service.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.GarantieInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.StatutSinistre;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Contextes de client construits à la main pour les tests de l'assistant (sans base de données).
 */
final class ContexteExemple {

    static final String CONTRAT_AUTO = "CTR-AUTO-100";
    static final String CONTRAT_HABITATION = "CTR-HAB-200";
    static final String CONTRAT_EXPIRE = "CTR-SANTE-300";
    static final String SINISTRE_RECENT = "SIN-NEW-2";
    static final String SINISTRE_ANCIEN = "SIN-OLD-1";

    static final GarantieInfo RESPONSABILITE = new GarantieInfo("Responsabilité civile", "Dommages causés aux tiers");
    static final GarantieInfo BRIS_DE_GLACE = new GarantieInfo("Bris de glace", "Remplacement du pare-brise");
    static final GarantieInfo INCENDIE = new GarantieInfo("Incendie", "Dégâts causés par le feu");

    private ContexteExemple() {
    }

    /** Client avec deux contrats actifs (Auto, Habitation), un expiré, deux sinistres, une échéance et un retard. */
    static ContexteClient complet() {
        ContratInfo auto = new ContratInfo(CONTRAT_AUTO, "Automobile", StatutContrat.ACTIF,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), new BigDecimal("480.00"),
                List.of(BRIS_DE_GLACE, RESPONSABILITE));
        ContratInfo habitation = new ContratInfo(CONTRAT_HABITATION, "Habitation", StatutContrat.ACTIF,
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 2, 28), new BigDecimal("230.00"),
                List.of(INCENDIE));
        ContratInfo expire = new ContratInfo(CONTRAT_EXPIRE, "Santé", StatutContrat.EXPIRE,
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), new BigDecimal("600.00"), List.of());
        SinistreInfo recent = new SinistreInfo(SINISTRE_RECENT, CONTRAT_AUTO, "Collision", StatutSinistre.EN_ANALYSE,
                LocalDate.of(2026, 10, 20), LocalDateTime.of(2026, 10, 22, 9, 30), new BigDecimal("1200.00"), null);
        SinistreInfo ancien = new SinistreInfo(SINISTRE_ANCIEN, CONTRAT_HABITATION, "Dégâts des eaux",
                StatutSinistre.INDEMNISE, LocalDate.of(2026, 5, 2), LocalDateTime.of(2026, 5, 4, 14, 0),
                new BigDecimal("4200.00"), new BigDecimal("3800.00"));
        EcheanceInfo avenir = new EcheanceInfo(CONTRAT_AUTO, LocalDate.of(2027, 1, 15), new BigDecimal("40.00"));
        EcheanceInfo retard = new EcheanceInfo(CONTRAT_HABITATION, LocalDate.of(2026, 10, 1), new BigDecimal("19.17"));
        return new ContexteClient(1L, "Sophie", "Martin", List.of(auto, habitation, expire),
                List.of(recent, ancien), List.of(avenir), List.of(retard),
                List.of(BRIS_DE_GLACE, INCENDIE, RESPONSABILITE));
    }

    /** Client sans contrat, sans sinistre, sans échéance, avec un catalogue vide. */
    static ContexteClient vide() {
        return new ContexteClient(2L, "Lucas", "Bernard", List.of(), List.of(), List.of(), List.of(), List.of());
    }
}
