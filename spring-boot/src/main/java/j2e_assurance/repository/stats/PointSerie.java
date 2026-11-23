package j2e_assurance.repository.stats;

import java.math.BigDecimal;

/**
 * Un point d'une série statistique : un libellé (un mois {@code 2026-01}, un statut, un nom de type)
 * et sa valeur. Une série est une {@code List<PointSerie>} tracée telle quelle par Chart.js.
 *
 * @param libelle libellé affiché sur l'axe ou dans la légende
 * @param valeur  valeur du point (nombre ou montant), jamais arrondie ici
 */
public record PointSerie(String libelle, BigDecimal valeur) {
}
