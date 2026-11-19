-- =====================================================================
-- 04_sinistres.sql : module P4 (sinistres, pièces, commentaires)
-- PostgreSQL. Dépend de 01_utilisateurs.sql et 03_contrats.sql.
-- Rejouable : CREATE TABLE IF NOT EXISTS.
-- Conforme aux entités Sinistre, PieceJustificative et CommentaireSinistre
-- (model.sinistre).
-- =====================================================================

CREATE TABLE IF NOT EXISTS sinistres (
    id                    BIGSERIAL     PRIMARY KEY,
    numero                VARCHAR(255)  NOT NULL UNIQUE,
    date_sinistre         DATE          NOT NULL,
    date_declaration      TIMESTAMP(6)  NOT NULL,
    description           VARCHAR(2000) NOT NULL,
    type_sinistre         VARCHAR(255)  NOT NULL,
    montant_estime        NUMERIC(12,2) NOT NULL,
    montant_indemnisation NUMERIC(12,2),
    statut                VARCHAR(255)  NOT NULL
        CHECK (statut IN ('DECLARE','EN_ANALYSE','ACCEPTE','REFUSE','INDEMNISE')),
    contrat_id            BIGINT        NOT NULL REFERENCES contrats (id)
);

CREATE INDEX IF NOT EXISTS idx_sinistre_contrat ON sinistres (contrat_id);

CREATE TABLE IF NOT EXISTS pieces_justificatives (
    id              BIGSERIAL    PRIMARY KEY,
    nom_fichier     VARCHAR(255) NOT NULL,
    chemin_stockage VARCHAR(255) NOT NULL,
    type_mime       VARCHAR(255) NOT NULL,
    date_ajout      TIMESTAMP(6) NOT NULL,
    sinistre_id     BIGINT       NOT NULL REFERENCES sinistres (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_piece_sinistre ON pieces_justificatives (sinistre_id);

CREATE TABLE IF NOT EXISTS commentaires_sinistres (
    id            BIGSERIAL     PRIMARY KEY,
    contenu       VARCHAR(2000) NOT NULL,
    date_creation TIMESTAMP(6)  NOT NULL,
    sinistre_id   BIGINT        NOT NULL REFERENCES sinistres (id) ON DELETE CASCADE,
    auteur_id     BIGINT        NOT NULL REFERENCES utilisateurs (id)
);

CREATE INDEX IF NOT EXISTS idx_commentaire_sinistre ON commentaires_sinistres (sinistre_id);
