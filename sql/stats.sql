-- =====================================================================
-- stats.sql : requêtes d'agrégation du tableau de bord (module P5)
-- PostgreSQL. Lecture seule sur utilisateurs, roles, contrats,
-- types_assurance, sinistres, paiements (sauf F9, qui met à jour paiements).
--
-- Chaque requête porte un code (C = clients, K = contrats, F = financier).
-- Elles seront encapsulées dans StatsDAO (em.createNativeQuery) et
-- alimenteront les graphiques Chart.js de la page /statistiques.
--
-- Tables du groupe au pluriel ; roles.libelle vaut 'CLIENT', 'AGENT', 'ADMIN' ;
-- contrats.prime est annuelle ; sinistres n'a pas de date d'indemnisation (on
-- utilise date_declaration comme approximation pour la série mensuelle).
-- =====================================================================


-- =====================================================================
-- CLIENTS
-- =====================================================================

-- C1. Nombre total de clients, actifs et inactifs
SELECT
    COUNT(*)                                   AS total_clients,
    COUNT(*) FILTER (WHERE u.actif)            AS clients_actifs,
    COUNT(*) FILTER (WHERE NOT u.actif)        AS clients_inactifs
FROM utilisateurs u
JOIN roles r ON r.id = u.role_id
WHERE r.libelle = 'CLIENT';

-- C2. Nouveaux clients par mois, 12 derniers mois (courbe)
--     Les mois sans inscription sont renvoyés avec 0 grâce à generate_series.
WITH mois AS (
    SELECT generate_series(
        date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
        date_trunc('month', CURRENT_DATE),
        INTERVAL '1 month'
    )::date AS debut_mois
)
SELECT
    to_char(m.debut_mois, 'YYYY-MM')           AS mois,
    COUNT(u.id)                                AS nouveaux_clients
FROM mois m
LEFT JOIN utilisateurs u
       ON date_trunc('month', u.date_inscription) = m.debut_mois
      AND u.role_id = (SELECT id FROM roles WHERE libelle = 'CLIENT')
GROUP BY m.debut_mois
ORDER BY m.debut_mois;

-- C3. Clients ayant au moins un contrat actif
SELECT COUNT(DISTINCT c.client_id) AS clients_avec_contrat_actif
FROM contrats c
WHERE c.statut = 'ACTIF';

-- C4. Top 5 des clients par primes annuelles (contrats actifs)
SELECT
    u.id, u.nom, u.prenom,
    COUNT(c.id)      AS nb_contrats,
    SUM(c.prime)     AS primes_annuelles
FROM contrats c
JOIN utilisateurs u ON u.id = c.client_id
WHERE c.statut = 'ACTIF'
GROUP BY u.id, u.nom, u.prenom
ORDER BY primes_annuelles DESC
LIMIT 5;


-- =====================================================================
-- CONTRATS
-- =====================================================================

-- K1. Répartition des contrats par statut (camembert)
SELECT statut, COUNT(*) AS nb
FROM contrats
GROUP BY statut
ORDER BY statut;

-- K2. Répartition des contrats par type d'assurance (barres)
SELECT
    t.nom                                      AS type_assurance,
    COUNT(c.id)                                AS nb_contrats,
    COUNT(c.id) FILTER (WHERE c.statut = 'ACTIF') AS nb_actifs
FROM types_assurance t
LEFT JOIN contrats c ON c.type_assurance_id = t.id
GROUP BY t.id, t.nom
ORDER BY nb_contrats DESC, t.nom;

-- K3. Nouveaux contrats par mois, 12 derniers mois (courbe, sur date_debut)
WITH mois AS (
    SELECT generate_series(
        date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
        date_trunc('month', CURRENT_DATE),
        INTERVAL '1 month'
    )::date AS debut_mois
)
SELECT
    to_char(m.debut_mois, 'YYYY-MM')           AS mois,
    COUNT(c.id)                                AS nouveaux_contrats
FROM mois m
LEFT JOIN contrats c ON date_trunc('month', c.date_debut) = m.debut_mois
GROUP BY m.debut_mois
ORDER BY m.debut_mois;

-- K4. Prime moyenne, minimale et maximale par type d'assurance
SELECT
    t.nom                                      AS type_assurance,
    ROUND(AVG(c.prime), 2)                     AS prime_moyenne,
    MIN(c.prime)                               AS prime_min,
    MAX(c.prime)                               AS prime_max
FROM contrats c
JOIN types_assurance t ON t.id = c.type_assurance_id
GROUP BY t.id, t.nom
ORDER BY t.nom;

-- K5. Renouvellements : contrats issus d'un contrat précédent, et contrats expirés
--     Taux de renouvellement = renouvellements / expirés (à calculer côté Java si expirés = 0)
SELECT
    COUNT(*) FILTER (WHERE contrat_precedent_id IS NOT NULL) AS renouvellements,
    COUNT(*) FILTER (WHERE statut = 'EXPIRE')                AS contrats_expires
FROM contrats;

-- K6. Contrats arrivant à échéance dans les 30 jours (liste utile à l'agent)
SELECT c.id, c.numero, c.date_fin, c.prime, u.nom, u.prenom
FROM contrats c
JOIN utilisateurs u ON u.id = c.client_id
WHERE c.statut = 'ACTIF'
  AND c.date_fin BETWEEN CURRENT_DATE AND CURRENT_DATE + 30
ORDER BY c.date_fin;


-- =====================================================================
-- FINANCIER
-- =====================================================================

-- F1. Primes annuelles attendues (contrats actifs) : chiffre d'affaires théorique
SELECT COALESCE(SUM(prime), 0) AS primes_annuelles_attendues
FROM contrats
WHERE statut = 'ACTIF';

-- F2. Montants et nombres de paiements par statut (barres + compteurs)
SELECT
    statut,
    COUNT(*)                                   AS nb,
    COALESCE(SUM(montant), 0)                  AS total
FROM paiements
GROUP BY statut
ORDER BY statut;

-- F3. Encaissé par mois, 12 derniers mois (courbe, sur date_paiement, statut PAYE)
WITH mois AS (
    SELECT generate_series(
        date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
        date_trunc('month', CURRENT_DATE),
        INTERVAL '1 month'
    )::date AS debut_mois
)
SELECT
    to_char(m.debut_mois, 'YYYY-MM')           AS mois,
    COALESCE(SUM(p.montant), 0)                AS encaisse
FROM mois m
LEFT JOIN paiements p
       ON p.statut = 'PAYE'
      AND date_trunc('month', p.date_paiement) = m.debut_mois
GROUP BY m.debut_mois
ORDER BY m.debut_mois;

-- F4. Taux de recouvrement sur les échéances échues
--     = payé / (payé + en retard), sur les paiements dont la date d'échéance est passée
SELECT
    COALESCE(SUM(montant) FILTER (WHERE statut = 'PAYE'), 0)      AS paye,
    COALESCE(SUM(montant) FILTER (WHERE statut = 'EN_RETARD'), 0) AS en_retard,
    CASE
        WHEN SUM(montant) FILTER (WHERE statut IN ('PAYE', 'EN_RETARD')) > 0
        THEN ROUND(
            100.0 * SUM(montant) FILTER (WHERE statut = 'PAYE')
                  / SUM(montant) FILTER (WHERE statut IN ('PAYE', 'EN_RETARD')), 1)
        ELSE NULL
    END                                                             AS taux_recouvrement_pct
FROM paiements
WHERE date_echeance < CURRENT_DATE
  AND statut IN ('PAYE', 'EN_RETARD');

-- F5. Indemnisations versées (sinistres INDEMNISE) : total et nombre
SELECT
    COUNT(*)                                   AS nb_sinistres_indemnises,
    COALESCE(SUM(montant_indemnisation), 0)    AS total_indemnise
FROM sinistres
WHERE statut = 'INDEMNISE';

-- F6. Indemnisations par mois, 12 derniers mois (sur date_declaration, faute de date d'indemnisation)
WITH mois AS (
    SELECT generate_series(
        date_trunc('month', CURRENT_DATE) - INTERVAL '11 months',
        date_trunc('month', CURRENT_DATE),
        INTERVAL '1 month'
    )::date AS debut_mois
)
SELECT
    to_char(m.debut_mois, 'YYYY-MM')           AS mois,
    COALESCE(SUM(s.montant_indemnisation), 0)  AS indemnise
FROM mois m
LEFT JOIN sinistres s
       ON s.statut = 'INDEMNISE'
      AND date_trunc('month', s.date_declaration) = m.debut_mois
GROUP BY m.debut_mois
ORDER BY m.debut_mois;

-- F7. Résultat technique = encaissé (PAYE) moins indemnisé (INDEMNISE), toutes périodes
SELECT
    (SELECT COALESCE(SUM(montant), 0) FROM paiements WHERE statut = 'PAYE')                 AS encaisse,
    (SELECT COALESCE(SUM(montant_indemnisation), 0) FROM sinistres WHERE statut = 'INDEMNISE') AS indemnise,
    (SELECT COALESCE(SUM(montant), 0) FROM paiements WHERE statut = 'PAYE')
  - (SELECT COALESCE(SUM(montant_indemnisation), 0) FROM sinistres WHERE statut = 'INDEMNISE') AS resultat;

-- F8. Paiements en retard par client (liste de relance pour l'agent)
SELECT
    u.id AS client_id, u.nom, u.prenom, u.email,
    COUNT(p.id)                                AS nb_en_retard,
    SUM(p.montant)                             AS montant_en_retard,
    MIN(p.date_echeance)                       AS plus_ancienne_echeance
FROM paiements p
JOIN contrats c     ON c.id = p.contrat_id
JOIN utilisateurs u ON u.id = c.client_id
WHERE p.statut = 'EN_RETARD'
GROUP BY u.id, u.nom, u.prenom, u.email
ORDER BY montant_en_retard DESC;

-- F9. Mise à jour des retards (à exécuter avant d'afficher les listes et les stats)
--     Passe EN_RETARD tout paiement EN_ATTENTE dont l'échéance est dépassée.
-- UPDATE paiements
-- SET statut = 'EN_RETARD'
-- WHERE statut = 'EN_ATTENTE' AND date_echeance < CURRENT_DATE;


-- =====================================================================
-- COMPLÉMENTS DEMANDÉS PAR LE SUJET (section 2.8) ET INDICATEURS ADMIN
-- =====================================================================

-- C5. Répartition des clients par type d'assurance (sujet 2.8, statistiques clients)
--     Un client est compté une fois par type pour lequel il a au moins un contrat.
SELECT
    t.nom                                      AS type_assurance,
    COUNT(DISTINCT c.client_id)                AS nb_clients
FROM types_assurance t
LEFT JOIN contrats c ON c.type_assurance_id = t.id
GROUP BY t.id, t.nom
ORDER BY t.nom;

-- C6. Nouveaux clients sur les 30 derniers jours (compteur)
SELECT COUNT(*) AS nouveaux_clients_30j
FROM utilisateurs u
JOIN roles r ON r.id = u.role_id
WHERE r.libelle = 'CLIENT'
  AND u.date_inscription >= CURRENT_DATE - 30;

-- K7. Compteurs demandés par le sujet : contrats actifs, expirés, résiliés
SELECT
    COUNT(*) FILTER (WHERE statut = 'ACTIF')   AS actifs,
    COUNT(*) FILTER (WHERE statut = 'EXPIRE')  AS expires,
    COUNT(*) FILTER (WHERE statut = 'RESILIE') AS resilies
FROM contrats;

-- I1. Taux de résiliation (indicateur admin)
--     = contrats commencés dans les 12 mois et aujourd'hui RESILIE / contrats commencés dans les 12 mois
SELECT
    COUNT(*) FILTER (WHERE statut = 'RESILIE') AS resilies,
    COUNT(*)                                   AS commences_12_mois,
    CASE WHEN COUNT(*) > 0
         THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut = 'RESILIE') / COUNT(*), 1)
         ELSE NULL END                          AS taux_resiliation_pct
FROM contrats
WHERE date_debut >= CURRENT_DATE - INTERVAL '12 months';

-- I2. Taux de paiements en retard = EN_RETARD / (EN_ATTENTE + EN_RETARD + PAYE)
SELECT
    COUNT(*) FILTER (WHERE statut = 'EN_RETARD')                          AS en_retard,
    COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')) AS total_non_annules,
    CASE WHEN COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')) > 0
         THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut = 'EN_RETARD')
                    / COUNT(*) FILTER (WHERE statut IN ('EN_ATTENTE', 'EN_RETARD', 'PAYE')), 1)
         ELSE NULL END                                                     AS taux_retard_pct
FROM paiements;

-- I3. Taux d'acceptation des sinistres = (ACCEPTE + INDEMNISE) / (ACCEPTE + INDEMNISE + REFUSE)
SELECT
    COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE'))           AS acceptes,
    COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')) AS tranches,
    CASE WHEN COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')) > 0
         THEN ROUND(100.0 * COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE'))
                    / COUNT(*) FILTER (WHERE statut IN ('ACCEPTE', 'INDEMNISE', 'REFUSE')), 1)
         ELSE NULL END                                                    AS taux_acceptation_pct
FROM sinistres;

-- I4. Ratio sinistres / primes sur 12 mois = indemnisations / encaissé
--     Au-dessus de 100 %, la compagnie verse plus qu'elle n'encaisse.
SELECT
    i.indemnise,
    e.encaisse,
    CASE WHEN e.encaisse > 0 THEN ROUND(100.0 * i.indemnise / e.encaisse, 1) ELSE NULL END AS ratio_pct
FROM (SELECT COALESCE(SUM(montant_indemnisation), 0) AS indemnise
      FROM sinistres
      WHERE statut = 'INDEMNISE'
        AND date_declaration >= CURRENT_DATE - INTERVAL '12 months') i,
     (SELECT COALESCE(SUM(montant), 0) AS encaisse
      FROM paiements
      WHERE statut = 'PAYE'
        AND date_paiement >= CURRENT_DATE - INTERVAL '12 months') e;
