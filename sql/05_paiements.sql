-- =====================================================================
-- 05_paiements.sql : module P5 (paiements)
-- PostgreSQL. Dépend de la table contrats (P3).
--
-- Hibernate crée la table paiements au démarrage (hbm2ddl.auto=update).
-- Ce script, rejouable, ajoute ce qu'Hibernate ne pose pas : les règles
-- CHECK, les index et le jeu de démo. Si la table n'existe pas encore
-- (script lancé avant le premier démarrage), il la crée.
-- contrats.prime est une prime ANNUELLE.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Table, contraintes et index
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS paiements (
    id              BIGSERIAL PRIMARY KEY,
    montant         NUMERIC(12, 2) NOT NULL,
    date_echeance   DATE NOT NULL,
    date_paiement   DATE,
    mode            VARCHAR(20),
    statut          VARCHAR(20) NOT NULL DEFAULT 'EN_ATTENTE',
    contrat_id      BIGINT NOT NULL,

    CONSTRAINT fk_paiement_contrat
        FOREIGN KEY (contrat_id) REFERENCES contrats (id)
);

-- Les règles sont supprimées puis recréées : le script peut être rejoué.
ALTER TABLE paiements DROP CONSTRAINT IF EXISTS ck_paiement_montant;
ALTER TABLE paiements ADD CONSTRAINT ck_paiement_montant
    CHECK (montant > 0);

ALTER TABLE paiements DROP CONSTRAINT IF EXISTS ck_paiement_mode;
ALTER TABLE paiements ADD CONSTRAINT ck_paiement_mode
    CHECK (mode IS NULL OR mode IN ('CB', 'VIREMENT', 'PRELEVEMENT', 'CHEQUE'));

ALTER TABLE paiements DROP CONSTRAINT IF EXISTS ck_paiement_statut;
ALTER TABLE paiements ADD CONSTRAINT ck_paiement_statut
    CHECK (statut IN ('EN_ATTENTE', 'PAYE', 'EN_RETARD', 'ANNULE'));

-- Un paiement PAYE porte une date et un mode ; les autres n'ont pas de date de paiement.
ALTER TABLE paiements DROP CONSTRAINT IF EXISTS ck_paiement_coherence;
ALTER TABLE paiements ADD CONSTRAINT ck_paiement_coherence
    CHECK (
        (statut = 'PAYE'  AND date_paiement IS NOT NULL AND mode IS NOT NULL)
     OR (statut <> 'PAYE' AND date_paiement IS NULL)
    );

CREATE INDEX IF NOT EXISTS idx_paiement_contrat          ON paiements (contrat_id);
CREATE INDEX IF NOT EXISTS idx_paiement_statut_echeance  ON paiements (statut, date_echeance);

COMMENT ON TABLE  paiements               IS 'Échéances et paiements des contrats (module P5)';
COMMENT ON COLUMN paiements.date_echeance IS 'Date à laquelle le paiement est dû';
COMMENT ON COLUMN paiements.date_paiement IS 'Date du règlement effectif, renseignée seulement si statut = PAYE';
COMMENT ON COLUMN paiements.statut        IS 'EN_ATTENTE, PAYE, EN_RETARD ou ANNULE';

-- ---------------------------------------------------------------------
-- 2. Jeu de démo
--    12 échéances mensuelles (prime / 12) par contrat ACTIF, SUSPENDU ou
--    EXPIRE, à partir de date_debut. Le statut dépend de la date :
--      - échue depuis plus de 15 jours : PAYE (sauf une sur sept, EN_RETARD)
--      - échue depuis moins de 15 jours : EN_RETARD
--      - à venir : EN_ATTENTE
--    Rejouable : ne touche pas un contrat qui a déjà des paiements.
-- ---------------------------------------------------------------------
WITH echeances AS (
    SELECT
        c.id                                          AS contrat_id,
        -- la dernière mensualité absorbe l'écart d'arrondi (comme Paiement.calculerMensualites)
        CASE WHEN s.n = 11 THEN c.prime - 11 * ROUND(c.prime / 12.0, 2)
             ELSE ROUND(c.prime / 12.0, 2) END        AS montant,
        (c.date_debut + make_interval(months => s.n))::date AS date_echeance,
        s.n
    FROM contrats c
    CROSS JOIN generate_series(0, 11) AS s(n)
    WHERE c.statut IN ('ACTIF', 'SUSPENDU', 'EXPIRE')
      AND NOT EXISTS (SELECT 1 FROM paiements p WHERE p.contrat_id = c.id)
)
INSERT INTO paiements (montant, date_echeance, date_paiement, mode, statut, contrat_id)
SELECT
    e.montant,
    e.date_echeance,
    CASE WHEN e.date_echeance <= CURRENT_DATE - 15 AND e.n % 7 <> 3
         THEN e.date_echeance + (e.n % 5)
         ELSE NULL END                                               AS date_paiement,
    CASE WHEN e.date_echeance <= CURRENT_DATE - 15 AND e.n % 7 <> 3
         THEN (ARRAY['CB', 'VIREMENT', 'PRELEVEMENT'])[1 + e.n % 3]
         ELSE NULL END                                               AS mode,
    CASE
        WHEN e.date_echeance <= CURRENT_DATE - 15 AND e.n % 7 <> 3 THEN 'PAYE'
        WHEN e.date_echeance <  CURRENT_DATE                        THEN 'EN_RETARD'
        ELSE 'EN_ATTENTE'
    END                                                              AS statut,
    e.contrat_id
FROM echeances e
ORDER BY e.contrat_id, e.n;

-- ---------------------------------------------------------------------
-- 3. Contrôle après exécution
-- ---------------------------------------------------------------------
-- SELECT statut, COUNT(*) AS nb, SUM(montant) AS total
-- FROM paiements GROUP BY statut ORDER BY statut;
--
-- SELECT c.numero, p.date_echeance, p.montant, p.statut, p.mode, p.date_paiement
-- FROM paiements p JOIN contrats c ON c.id = p.contrat_id
-- ORDER BY c.numero, p.date_echeance;
