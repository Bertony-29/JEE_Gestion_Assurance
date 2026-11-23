package j2e_assurance.repository.stats;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests sans base de {@link TableauDeBord#enJson(List)} : le JSON écrit dans la page doit rester
 * lisible par {@code JSON.parse}, même si un libellé contient un guillemet.
 */
class StatsJsonTest {

    @Test
    void enJsonEchappeUnGuillemet() {
        String json = TableauDeBord.enJson(List.of(new PointSerie("Auto \"Plus\"", new BigDecimal("12.5"))));
        assertEquals("[{\"libelle\":\"Auto \\\"Plus\\\"\",\"valeur\":12.5}]", json);
    }
}
