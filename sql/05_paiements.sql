-- =====================================================================
-- 05_paiements.sql : module P5 (paiements)
-- PostgreSQL. Dépend de la table contrats (P3).
--
-- Hibernate crée la table paiements au démarrage (hbm2ddl.auto=update).
-- Ce script, rejouable, ajoute ce qu'Hibernate ne pose pas : les règles
-- CHECK et les index. Si la table n'existe pas encore
-- (script lancé avant le premier démarrage), il la crée.
-- contrats.prime est une prime ANNUELLE.
-- Les échéances sont créées par l'application à l'activation d'un
-- contrat ; les données de démonstration sont chargées à part.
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
-- 2. Contrôle après exécution
-- ---------------------------------------------------------------------
-- SELECT statut, COUNT(*) AS nb, SUM(montant) AS total
-- FROM paiements GROUP BY statut ORDER BY statut;
--
-- SELECT c.numero, p.date_echeance, p.montant, p.statut, p.mode, p.date_paiement
-- FROM paiements p JOIN contrats c ON c.id = p.contrat_id
-- ORDER BY c.numero, p.date_echeance;
