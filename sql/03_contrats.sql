-- =====================================================================
-- 03_contrats.sql : module P3 (contrats)
-- PostgreSQL. Dépend de 01_utilisateurs.sql et 02_types_garanties.sql.
-- Rejouable : CREATE TABLE IF NOT EXISTS.
-- Conforme aux entités Contrat (model.contrat) : table contrats et table
-- d'association contrat_garanties (garanties choisies parmi celles du type).
-- =====================================================================

CREATE TABLE IF NOT EXISTS contrats (
    id                   BIGSERIAL     PRIMARY KEY,
    numero               VARCHAR(50)   NOT NULL UNIQUE,
    date_debut           DATE          NOT NULL,
    date_fin             DATE          NOT NULL,
    prime                NUMERIC(12,2) NOT NULL CHECK (prime > 0),
    statut               VARCHAR(20)   NOT NULL
        CHECK (statut IN ('EN_ATTENTE','ACTIF','SUSPENDU','EXPIRE','RESILIE')),
    client_id            BIGINT        NOT NULL REFERENCES utilisateurs (id),
    type_assurance_id    BIGINT        NOT NULL REFERENCES types_assurance (id),
    contrat_precedent_id BIGINT        UNIQUE REFERENCES contrats (id),
    version              BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_contrat_periode CHECK (date_fin > date_debut)
);

CREATE INDEX IF NOT EXISTS idx_contrat_client ON contrats (client_id);
CREATE INDEX IF NOT EXISTS idx_contrat_type   ON contrats (type_assurance_id);

CREATE TABLE IF NOT EXISTS contrat_garanties (
    contrat_id  BIGINT NOT NULL REFERENCES contrats (id) ON DELETE CASCADE,
    garantie_id BIGINT NOT NULL REFERENCES garanties (id),
    PRIMARY KEY (contrat_id, garantie_id)
);

CREATE INDEX IF NOT EXISTS idx_contrat_garanties_garantie ON contrat_garanties (garantie_id);
