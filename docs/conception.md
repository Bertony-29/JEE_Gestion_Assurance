# Conception : diagramme de classes et modèle des données

Ce document répond à la partie « conception » du sujet (section 5) : il donne le diagramme de classes et le
MCD (modèle conceptuel des données) de l'application, tels qu'ils sont réellement codés. Les diagrammes sont écrits
en Mermaid : GitHub les dessine directement dans la page, sans outil à installer.

Sources lues pour l'écrire :

- les 9 classes annotées `@Entity` dans `src/main/java/j2e_assurance/model/` (une entité est une classe Java dont
  chaque objet correspond à une ligne d'une table, grâce à Hibernate) ;
- les scripts `sql/01_utilisateurs.sql` à `sql/05_paiements.sql`, qui créent les tables, les clés et les contraintes ;
- le MCD proposé par Allan le 3 novembre 2026 (document « Organisation du groupe et MCD »), comparé à la fin.

L'architecture du code (paquets, chemin d'une requête, pattern Strategy) est décrite dans
[`architecture.md`](architecture.md).

## 1. Les 9 entités

| Entité (classe Java) | Table | Rôle en une phrase | Module |
|---|---|---|---|
| `Role` | `roles` | Profil d'accès : CLIENT, AGENT ou ADMIN (l'administrateur peut en créer d'autres). | P1 |
| `Utilisateur` | `utilisateurs` | Toute personne qui se connecte, avec son mot de passe haché et son rôle. | P1 |
| `TypeAssurance` | `types_assurance` | Catégorie d'assurance (Auto, Habitation...) : une ligne en base, pas une énumération. | P2 |
| `Garantie` | `garanties` | Couverture élémentaire (Vol, Incendie...) proposée par un ou plusieurs types. | P2 |
| `Contrat` | `contrats` | Entité centrale : un client souscrit un type d'assurance pour une période et une prime. | P3 |
| `Sinistre` | `sinistres` | Dommage déclaré par un client sur un de ses contrats, traité par un agent. | P4 |
| `PieceJustificative` | `pieces_justificatives` | Fichier joint à un sinistre (le fichier est sur disque, la table garde son chemin). | P4 |
| `CommentaireSinistre` | `commentaires_sinistres` | Note écrite sur un sinistre par un utilisateur (agent en général). | P4 |
| `Paiement` | `paiements` | Échéance d'un contrat : due, payée, en retard ou annulée. | P5 |

Deux tables d'association n'ont pas de classe propre : Hibernate les gère à travers une collection `@ManyToMany`
(relation « plusieurs à plusieurs ») :

- `type_assurance_garanties` : les garanties **proposées** par un type (champ `TypeAssurance.garanties`) ;
- `contrat_garanties` : les garanties **souscrites** dans un contrat (champ `Contrat.garanties`).

Le module P6 (espace client et assistant) n'a pas d'entité : il lit les données des autres modules, et l'historique de
la conversation avec l'assistant reste dans la session HTTP (classe `model/assistant/MessageConversation`, non
enregistrée en base).

## 2. Diagramme de classes

Seuls les attributs persistés sont montrés (pas les accesseurs `get`/`set`). Les méthodes listées sont les
opérations métier qui changent un statut. Toutes les associations sont **unidirectionnelles** : c'est l'objet
« enfant » qui connaît son « parent » (un `Sinistre` connaît son `Contrat`, mais un `Contrat` n'a pas de liste de
sinistres) ; les listes s'obtiennent par une requête dans le DAO.

```mermaid
classDiagram
    direction LR

    class Role {
        -Long id
        -String libelle
    }
    class Utilisateur {
        -Long id
        -String nom
        -String prenom
        -String email
        -String motDePasseHash
        -String numero
        -String adresse
        -LocalDateTime dateInscription
        -boolean actif
        -Role role
    }
    class TypeAssurance {
        -Long id
        -String nom
        -String description
        -BigDecimal prixBase
        -String code
        -boolean actif
        -Set~Garantie~ garanties
        +proposeGarantie(Garantie g) boolean
    }
    class Garantie {
        -Long id
        -String nom
        -String description
    }
    class Contrat {
        -Long id
        -String numero
        -LocalDate dateDebut
        -LocalDate dateFin
        -BigDecimal prime
        -StatutContrat statut
        -Utilisateur client
        -TypeAssurance typeAssurance
        -Set~Garantie~ garanties
        -Contrat contratPrecedent
        -long version
        +activer()
        +suspendre()
        +reprendre()
        +resilier()
        +expirer(LocalDate aujourdhui)
        +renouveler(String numero, LocalDate debut, LocalDate fin, BigDecimal prime) Contrat
        +ajouterGarantie(Garantie g)
        +retirerGarantie(Garantie g)
    }
    class Sinistre {
        -Long id
        -String numero
        -LocalDate dateSinistre
        -LocalDateTime dateDeclaration
        -String description
        -String typeSinistre
        -BigDecimal montantEstime
        -BigDecimal montantIndemnisation
        -StatutSinistre statut
        -Contrat contrat
    }
    class PieceJustificative {
        -Long id
        -String nomFichier
        -String cheminStockage
        -String typeMime
        -LocalDateTime dateAjout
        -Sinistre sinistre
    }
    class CommentaireSinistre {
        -Long id
        -String contenu
        -LocalDateTime dateCreation
        -Sinistre sinistre
        -Utilisateur auteur
    }
    class Paiement {
        -Long id
        -BigDecimal montant
        -LocalDate dateEcheance
        -LocalDate datePaiement
        -ModePaiement mode
        -StatutPaiement statut
        -Contrat contrat
        +payer(ModePaiement mode, LocalDate date)
        +annuler()
        +marquerEnRetardSi(LocalDate aujourdhui) boolean
    }

    class StatutContrat {
        <<enumeration>>
        EN_ATTENTE
        ACTIF
        SUSPENDU
        EXPIRE
        RESILIE
    }
    class StatutSinistre {
        <<enumeration>>
        DECLARE
        EN_ANALYSE
        ACCEPTE
        REFUSE
        INDEMNISE
    }
    class StatutPaiement {
        <<enumeration>>
        EN_ATTENTE
        PAYE
        EN_RETARD
        ANNULE
    }
    class ModePaiement {
        <<enumeration>>
        CB
        VIREMENT
        PRELEVEMENT
        CHEQUE
    }

    Utilisateur "0..*" --> "1" Role : role
    TypeAssurance "0..*" --> "0..*" Garantie : garanties proposees
    Contrat "0..*" --> "1" Utilisateur : client
    Contrat "0..*" --> "1" TypeAssurance : typeAssurance
    Contrat "0..*" --> "0..*" Garantie : garanties souscrites
    Contrat "0..1" --> "0..1" Contrat : contratPrecedent
    Sinistre "0..*" --> "1" Contrat : contrat
    PieceJustificative "0..*" --> "1" Sinistre : sinistre
    CommentaireSinistre "0..*" --> "1" Sinistre : sinistre
    CommentaireSinistre "0..*" --> "1" Utilisateur : auteur
    Paiement "0..*" --> "1" Contrat : contrat

    Contrat ..> StatutContrat
    Sinistre ..> StatutSinistre
    Paiement ..> StatutPaiement
    Paiement ..> ModePaiement
```

Remarques de lecture :

- `Utilisateur.numero` correspond à la colonne `telephone` (`@Column(name="telephone")`).
- `Contrat.version` sert au **verrou optimiste** (`@Version`) : si deux agents modifient le même contrat en même
  temps, le second enregistrement est refusé au lieu d'écraser le premier.
- `TypeAssurance.code` (AUTO, HABITATION...) est la clé stable qui choisit le calcul de prime (voir
  [`architecture.md`](architecture.md), pattern Strategy).
- Les énumérations sont enregistrées en texte (`@Enumerated(EnumType.STRING)`) ; les scripts SQL ajoutent une
  contrainte `CHECK` qui n'accepte que ces valeurs.

## 3. MCD (modèle des tables)

Notation : `PK` clé primaire, `FK` clé étrangère, `UK` valeur unique. Les tables d'association ont une clé primaire
composée de leurs deux clés étrangères.

```mermaid
erDiagram
    roles ||--o{ utilisateurs : "donne son role a"
    utilisateurs ||--o{ contrats : "souscrit"
    types_assurance ||--o{ contrats : "type de"
    types_assurance ||--o{ type_assurance_garanties : "propose"
    garanties ||--o{ type_assurance_garanties : "est proposee"
    contrats ||--o{ contrat_garanties : "inclut"
    garanties ||--o{ contrat_garanties : "est souscrite"
    contrats |o--o| contrats : "renouvelle"
    contrats ||--o{ sinistres : "concerne"
    contrats ||--o{ paiements : "echeances"
    sinistres ||--o{ pieces_justificatives : "justifie"
    sinistres ||--o{ commentaires_sinistres : "commente"
    utilisateurs ||--o{ commentaires_sinistres : "redige"

    roles {
        bigint id PK
        varchar libelle UK
    }
    utilisateurs {
        bigint id PK
        varchar nom
        varchar prenom
        varchar email UK
        varchar mot_de_passe_hash
        varchar telephone
        varchar adresse
        timestamp date_inscription
        boolean actif
        bigint role_id FK
    }
    types_assurance {
        bigint id PK
        varchar nom UK
        text description
        numeric prix_base
        boolean actif
        varchar code UK
    }
    garanties {
        bigint id PK
        varchar nom UK
        text description
    }
    type_assurance_garanties {
        bigint type_assurance_id PK, FK
        bigint garantie_id PK, FK
    }
    contrats {
        bigint id PK
        varchar numero UK
        date date_debut
        date date_fin
        numeric prime
        varchar statut
        bigint client_id FK
        bigint type_assurance_id FK
        bigint contrat_precedent_id FK, UK
        bigint version
    }
    contrat_garanties {
        bigint contrat_id PK, FK
        bigint garantie_id PK, FK
    }
    sinistres {
        bigint id PK
        varchar numero UK
        date date_sinistre
        timestamp date_declaration
        varchar description
        varchar type_sinistre
        numeric montant_estime
        numeric montant_indemnisation
        varchar statut
        bigint contrat_id FK
    }
    pieces_justificatives {
        bigint id PK
        varchar nom_fichier
        varchar chemin_stockage
        varchar type_mime
        timestamp date_ajout
        bigint sinistre_id FK
    }
    commentaires_sinistres {
        bigint id PK
        varchar contenu
        timestamp date_creation
        bigint sinistre_id FK
        bigint auteur_id FK
    }
    paiements {
        bigint id PK
        numeric montant
        date date_echeance
        date date_paiement
        varchar mode
        varchar statut
        bigint contrat_id FK
    }
```

### Les cardinalités en phrases

- Un **utilisateur** a exactement un **rôle** ; un rôle peut être porté par aucun ou plusieurs utilisateurs.
- Un **contrat** appartient à exactement un **client** (un utilisateur) et relève d'exactement un **type
  d'assurance** ; un client peut avoir zéro ou plusieurs contrats, un type peut servir à zéro ou plusieurs contrats.
- Un **type d'assurance** propose zéro ou plusieurs **garanties** ; une garantie peut être proposée par plusieurs
  types (table `type_assurance_garanties`).
- Un **contrat** inclut une ou plusieurs **garanties**, et une garantie peut figurer dans plusieurs contrats (table
  `contrat_garanties`). Règles métier : une garantie n'entre dans un contrat que si le type du contrat la propose
  (`Contrat.ajouterGarantie`, qui appelle `TypeAssurance.proposeGarantie`) ; un contrat garde toujours au moins une
  garantie (création sans garantie refusée, dernière garantie impossible à retirer, renouvellement refusé si aucune
  garantie de l'ancien contrat n'est encore proposée).
- Un **contrat** peut renouveler au plus un contrat précédent, et un contrat n'est renouvelé qu'une fois au plus
  (colonne `contrat_precedent_id` facultative et `UNIQUE`). Le renouvellement crée un nouveau contrat : l'ancien
  reste comme historique.
- Un **sinistre** concerne exactement un **contrat** ; un contrat a zéro ou plusieurs sinistres.
- Une **pièce justificative** et un **commentaire** concernent exactement un **sinistre** ; un sinistre en a zéro ou
  plusieurs. Un commentaire a exactement un **auteur** (un utilisateur).
- Un **paiement** concerne exactement un **contrat** ; un contrat a zéro ou plusieurs paiements (à l'activation,
  une échéance mensuelle par mois couvert, un mois commencé comptant entier : 12 pour un an, 3 pour trois mois ; la
  prime étant annuelle, leur somme vaut prime x nombre de mois / 12).

### Contraintes posées par les scripts SQL

| Table | Contrainte | Effet |
|---|---|---|
| `contrats` | `CHECK (prime > 0)`, `ck_contrat_periode CHECK (date_fin > date_debut)` | Pas de prime nulle ni de période à l'envers. |
| `contrats`, `sinistres`, `paiements` | `CHECK (statut IN (...))` | Seules les valeurs des énumérations Java sont acceptées. |
| `types_assurance` | `CHECK (prix_base >= 0)` | Pas de prix de base négatif. |
| `paiements` | `ck_paiement_montant`, `ck_paiement_mode`, `ck_paiement_coherence` | Montant positif ; mode connu ; un paiement `PAYE` a une date et un mode, les autres n'ont pas de date de paiement. |
| `pieces_justificatives`, `commentaires_sinistres` | `ON DELETE CASCADE` sur `sinistre_id` | Supprimer un sinistre supprime ses pièces et commentaires. |
| `type_assurance_garanties`, `contrat_garanties` | `ON DELETE CASCADE` côté type ou contrat, `RESTRICT` côté garantie (type) | Une garantie encore proposée par un type ne peut pas être supprimée. |

## 4. Machines à états

Une **machine à états** est la liste des statuts possibles et des passages autorisés entre eux. Chaque énumération
de statut porte une méthode `peutPasserA(...)` qui refuse tout passage non dessiné ci-dessous.

### Contrat (`StatutContrat`)

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : creation par un agent
    EN_ATTENTE --> ACTIF : activer (12 echeances creees)
    ACTIF --> SUSPENDU : suspendre
    SUSPENDU --> ACTIF : reprendre
    ACTIF --> RESILIE : resilier
    SUSPENDU --> RESILIE : resilier
    ACTIF --> EXPIRE : expirer (date de fin passee)
    RESILIE --> [*]
    EXPIRE --> [*]
```

Renouveler un contrat `ACTIF` ou `EXPIRE` ne change pas son statut : cela crée un **nouveau** contrat `EN_ATTENTE`,
relié à l'ancien par `contrat_precedent_id`. La résiliation annule les échéances non payées dans la même transaction.

### Sinistre (`StatutSinistre`)

```mermaid
stateDiagram-v2
    [*] --> DECLARE : declaration par le client
    DECLARE --> EN_ANALYSE : prise en charge par un agent
    EN_ANALYSE --> ACCEPTE
    EN_ANALYSE --> REFUSE
    ACCEPTE --> INDEMNISE : indemnisation (montant saisi)
    REFUSE --> [*]
    INDEMNISE --> [*]
```

### Paiement (`StatutPaiement`)

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : echeance creee
    EN_ATTENTE --> PAYE : payer
    EN_ATTENTE --> EN_RETARD : echeance depassee
    EN_RETARD --> PAYE : payer
    EN_ATTENTE --> ANNULE : annuler
    EN_RETARD --> ANNULE : annuler
    PAYE --> [*]
    ANNULE --> [*]
```

Le passage à `EN_RETARD` se fait à l'affichage de la liste des paiements (`Paiement.marquerEnRetardSi`).

## 5. Écarts avec le MCD d'Allan (3 novembre 2026)

Le MCD proposé par Allan comptait 11 tables : 9 entités, 2 tables d'association et une table `MESSAGE_IA`. Le code
le suit de près : mêmes entités, mêmes colonnes, mêmes cardinalités, mêmes statuts. Les écarts sont les suivants.

| Ce que prévoyait le MCD | Ce que fait le code | Pourquoi |
|---|---|---|
| Noms de tables au singulier (`UTILISATEUR`, `CONTRAT`...) | Noms au pluriel (`utilisateurs`, `contrats`...) | Convention de la base partagée créée sur Supabase dès le début ; tous les scripts et entités l'ont suivie. |
| Table d'association `TYPE_GARANTIE` | `type_assurance_garanties` | Nom plus explicite choisi par P2 dans `sql/02_types_garanties.sql`. |
| Table d'association `CONTRAT_GARANTIE` | `contrat_garanties` | Même convention au pluriel. |
| Table `MESSAGE_IA` (question, réponse, date, utilisateur), marquée « optionnelle » | Pas de table : l'historique de l'assistant reste dans la session HTTP (`MessageConversation`), effacé à la déconnexion | Table marquée optionnelle par le MCD ; l'historique ne sert qu'à la conversation en cours. |
| `TYPE_ASSURANCE` : nom, description, prix de base, actif | Colonne `code` en plus (`AUTO`, `HABITATION`...) | Clé stable pour choisir le calcul de prime propre à un type (pattern Strategy), même si le nom affiché change. |
| `CONTRAT` sans colonne technique | Colonne `version` en plus | Verrou optimiste : deux modifications simultanées d'un même contrat ne s'écrasent pas. |
| `#contrat_precedent_id` simple clé étrangère | Clé étrangère `UNIQUE` | Un contrat ne peut être renouvelé qu'une seule fois. |
| `UTILISATEUR.telephone` | Colonne `telephone`, attribut Java `numero` | Nom d'attribut choisi par P1 ; la colonne garde le nom du MCD. |
| Contraintes non détaillées | `CHECK` sur statuts, montants, période ; `ON DELETE CASCADE` ou `RESTRICT` sur les associations | Protéger les données même si une écriture contourne l'application. |
| Fichier `hibernate.cfg.xml` | `src/main/resources/META-INF/persistence.xml` | Configuration standard de Jakarta Persistence, lue par l'unique gestionnaire `JpaManager`. |
| MySQL ou PostgreSQL | PostgreSQL (Supabase en commun, base locale pour développer) | Choix du groupe. |
