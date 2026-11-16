-- =====================================================================
-- Module P2 : types d'assurance + garanties (PostgreSQL / Supabase)
-- À exécuter dans Supabase > SQL Editor.
-- =====================================================================

CREATE TABLE IF NOT EXISTS garanties (
    id          BIGSERIAL     PRIMARY KEY,
    nom         VARCHAR(100)  NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS types_assurance (
    id          BIGSERIAL      PRIMARY KEY,
    nom         VARCHAR(100)   NOT NULL UNIQUE,
    description TEXT,
    prix_base   NUMERIC(10, 2) NOT NULL CHECK (prix_base >= 0),
    actif       BOOLEAN        NOT NULL DEFAULT TRUE
);

-- Garanties proposées par chaque type d'assurance
CREATE TABLE IF NOT EXISTS type_assurance_garanties (
    type_assurance_id BIGINT NOT NULL REFERENCES types_assurance (id) ON DELETE CASCADE,
    garantie_id       BIGINT NOT NULL REFERENCES garanties (id)      ON DELETE RESTRICT,
    PRIMARY KEY (type_assurance_id, garantie_id)
);

-- ---------------------------------------------------------------------
-- Données de démo
-- ---------------------------------------------------------------------
INSERT INTO garanties (nom, description) VALUES
    ('Responsabilité civile', 'Dommages causés à des tiers'),
    ('Vol',                   'Vol ou tentative de vol du bien assuré'),
    ('Incendie',              'Dommages causés par un incendie ou une explosion'),
    ('Dégâts des eaux',       'Fuites, infiltrations et débordements'),
    ('Bris de glace',         'Pare-brise, vitres et fenêtres'),
    ('Assistance 24h/24',     'Dépannage, remorquage, rapatriement'),
    ('Hospitalisation',       'Prise en charge des frais d''hospitalisation'),
    ('Soins courants',        'Consultations, pharmacie, analyses'),
    ('Décès',                 'Versement d''un capital aux bénéficiaires')
ON CONFLICT (nom) DO NOTHING;

INSERT INTO types_assurance (nom, description, prix_base) VALUES
    ('Auto',       'Assurance des véhicules terrestres à moteur', 450.00),
    ('Habitation', 'Assurance du logement et de son contenu',     220.00),
    ('Santé',      'Complémentaire santé',                         600.00),
    ('Vie',        'Épargne et prévoyance décès',                  300.00)
ON CONFLICT (nom) DO NOTHING;

-- Association type <-> garanties (par les noms, pour ne pas dépendre des id)
INSERT INTO type_assurance_garanties (type_assurance_id, garantie_id)
SELECT t.id, g.id
FROM types_assurance t
JOIN garanties g ON (t.nom, g.nom) IN (
    ('Auto',       'Responsabilité civile'),
    ('Auto',       'Vol'),
    ('Auto',       'Incendie'),
    ('Auto',       'Bris de glace'),
    ('Auto',       'Assistance 24h/24'),
    ('Habitation', 'Responsabilité civile'),
    ('Habitation', 'Vol'),
    ('Habitation', 'Incendie'),
    ('Habitation', 'Dégâts des eaux'),
    ('Habitation', 'Bris de glace'),
    ('Santé',      'Hospitalisation'),
    ('Santé',      'Soins courants'),
    ('Vie',        'Décès')
)
ON CONFLICT DO NOTHING;
