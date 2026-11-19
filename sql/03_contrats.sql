-- =====================================================================
-- 03_contrats.sql : module P3 (contrats)
-- PostgreSQL. Dépend de 01_utilisateurs.sql et 02_types_garanties.sql.
-- Rejouable : CREATE TABLE IF NOT EXISTS.
-- Conforme à l'entité Contrat (model.contrat).
-- =====================================================================

CREATE TABLE IF NOT EXISTS contrats (
    id                   BIGSERIAL     PRIMARY KEY,
    numero               VARCHAR(50)   NOT NULL UNIQUE,
    date_debut           DATE          NOT NULL,
    date_fin             DATE          NOT NULL,
    prime                NUMERIC(12,2) NOT NULL,
    statut               VARCHAR(20)   NOT NULL
        CHECK (statut IN ('EN_ATTENTE','ACTIF','SUSPENDU','EXPIRE','RESILIE')),
    client_id            BIGINT        NOT NULL REFERENCES utilisateurs (id),
    type_assurance_id    BIGINT        NOT NULL REFERENCES types_assurance (id),
    contrat_precedent_id BIGINT        UNIQUE REFERENCES contrats (id),
    version              BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_contrat_client ON contrats (client_id);
CREATE INDEX IF NOT EXISTS idx_contrat_type   ON contrats (type_assurance_id);
