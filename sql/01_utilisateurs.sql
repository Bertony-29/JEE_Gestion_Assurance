-- =====================================================================
-- 01_utilisateurs.sql : module P1 (rôles et utilisateurs)
-- PostgreSQL. Premier script : aucune dépendance.
-- Rejouable : CREATE TABLE IF NOT EXISTS, insertion des rôles sans doublon.
-- Conforme aux entités Role et Utilisateur (model.utilisateur).
-- =====================================================================

CREATE TABLE IF NOT EXISTS roles (
    id      BIGSERIAL    PRIMARY KEY,
    libelle VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS utilisateurs (
    id                BIGSERIAL    PRIMARY KEY,
    nom               VARCHAR(255) NOT NULL,
    prenom            VARCHAR(255) NOT NULL,
    email             VARCHAR(255) NOT NULL UNIQUE,
    mot_de_passe_hash VARCHAR(255) NOT NULL,
    telephone         VARCHAR(255),
    adresse           VARCHAR(255),
    date_inscription  TIMESTAMP(6) NOT NULL,
    actif             BOOLEAN      NOT NULL,
    role_id           BIGINT       NOT NULL REFERENCES roles (id)
);

CREATE INDEX IF NOT EXISTS idx_utilisateur_role ON utilisateurs (role_id);

-- Les trois rôles de l'application (référentiel, pas une donnée de démonstration)
INSERT INTO roles (libelle) VALUES
    ('CLIENT'),
    ('AGENT'),
    ('ADMIN')
ON CONFLICT (libelle) DO NOTHING;
