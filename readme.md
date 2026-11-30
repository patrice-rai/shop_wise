# ShopWise : API de gestion pour commerces de proximité

**Auteur : Patrice RAÏ** — alternant iSCOD, titre Expert en Ingénierie du Logiciel, novembre 2026

Backend Java 21 et Spring Boot 4 de l'étude de cas « ShopWise, conception avancée ». Le code de départ gérait un catalogue de produits. Ce dépôt y ajoute l'enregistrement des ventes, la sécurisation de l'API, un module de recommandation par apprentissage automatique et une suite de tests à trois niveaux.

| Question | Où lire la réponse |
|---|---|
| Q1. Architecture | [1. Architecture](#1-architecture) |
| Q2. Module Ventes | [2. Module Ventes](#2-module-ventes) et `bdd/` |
| Q3. Sécurité et erreurs | [3. Sécurité de l'API](#3-sécurité-de-lapi) |
| Q4. Recommandations | [4. Recommandations](#4-recommandations-par-apprentissage-automatique) |
| Q5. Tests | [5. Stratégie de tests](#5-stratégie-de-tests) et `couverture/` |

## Démarrer en deux minutes

Il faut Java 21 et Maven 3.9.

```bash
mvn spring-boot:run          # l'API écoute sur http://localhost:8080
mvn test                     # 97 tests, rapport de couverture dans target/site/jacoco
```

Trois comptes de démonstration sont créés au démarrage, ainsi que 10 produits et 8 ventes.

| Identifiant | Mot de passe | Rôle | Peut faire |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | tout, y compris supprimer un produit |
| `marie` | `marie123` | MERCHANT | gérer le catalogue, enregistrer et consulter les ventes |
| `client` | `client123` | USER | lire le catalogue et les recommandations |

Ces mots de passe ne servent qu'en local. Ailleurs, on les remplace par les variables d'environnement `SHOPWISE_ADMIN_PASSWORD`, `SHOPWISE_MERCHANT_PASSWORD`, `SHOPWISE_USER_PASSWORD`, et on fournit la clé de signature `SHOPWISE_JWT_SECRET`.

```bash
# 1. se connecter : la réponse contient accessToken
curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d '{"username": "marie", "password": "marie123"}'

# 2. enregistrer une vente avec le jeton reçu
curl -X POST localhost:8080/api/sales -H "Authorization: Bearer <jeton>" -H "Content-Type: application/json" \
     -d '{"lines": [{"productId": 1, "quantity": 1}, {"productId": 6, "quantity": 2}]}'

# 3. demander quoi proposer avec le produit 1
curl localhost:8080/api/recommendations/products/1 -H "Authorization: Bearer <jeton>"
```

### Toutes les adresses de l'API

| Méthode et adresse | Rôle demandé | Effet |
|---|---|---|
| `POST /api/auth/login` | aucun | échange identifiant et mot de passe contre un jeton |
| `GET /api/products`, `GET /api/products/{id}` | connecté | lire le catalogue |
| `POST /api/products`, `PUT /api/products/{id}` | ADMIN, MERCHANT | créer, modifier un produit |
| `DELETE /api/products/{id}` | ADMIN | supprimer un produit |
| `POST /api/sales` | ADMIN, MERCHANT | enregistrer une vente (US 1) |
| `GET /api/sales` | ADMIN, MERCHANT | lister les ventes, les plus récentes d'abord (US 2) |
| `GET /api/sales/{id}` | ADMIN, MERCHANT | détail d'une vente (US 3) |
| `GET /api/recommendations/products/{id}?limit=5` | connecté | produits à proposer avec celui-ci (US 7) |
| `GET /api/recommendations/best-sellers?limit=5` | connecté | meilleures ventes (US 7) |
| `POST /api/recommendations/retrain` | ADMIN | forcer un nouvel apprentissage |

---

## 1. Architecture

### 1.1 Le choix : un monolithe modulaire

ShopWise est une jeune entreprise avec une petite équipe et un premier client. L'application est donc **un seul programme déployable, découpé en modules aux frontières nettes**. On garde la simplicité d'exploitation d'un monolithe (une base, un déploiement, des transactions ordinaires) et on prépare le jour où un module devra vivre seul.

Des microservices dès maintenant coûteraient plus qu'ils ne rapportent : plusieurs déploiements, des appels réseau à sécuriser et à surveiller, des données à garder cohérentes entre services, pour un trafic qui ne le justifie pas encore.

### 1.2 Diagramme de composants

```mermaid
flowchart LR
    client["Client web ou mobile"]

    subgraph app["Application ShopWise (Spring Boot)"]
        direction LR
        subgraph sec["Sécurité"]
            filter["Filtre JWT<br/>règles par rôle"]
            auth["AuthController<br/>TokenService"]
        end
        subgraph cat["Catalogue"]
            pc["ProductController"] --> ps["ProductService"]
        end
        subgraph ven["Ventes"]
            sc["SaleController"] --> ss["SaleService"]
        end
        subgraph reco["Recommandations"]
            rc["RecommendationController"] --> rs["RecommendationService"]
            rs --> trainer["RecommendationTrainer<br/>(interface)"]
            rs --> ports["CatalogPort<br/>SalesHistoryPort<br/>(interfaces)"]
        end
        err["Gestionnaire d'erreurs<br/>format JSON unique"]
        repo["Dépôts JPA"]
    end

    db[("Base relationnelle")]

    client -->|HTTPS + jeton| filter
    client -->|identifiants| auth
    filter --> pc
    filter --> sc
    filter --> rc
    ss -->|lit les prix| ps
    ss -. "événement SaleCreatedEvent" .-> rs
    ports -->|adaptateurs JPA| repo
    ps --> repo
    ss --> repo
    auth --> repo
    repo --> db
    filter -. "401, 403" .-> err
```

### 1.3 Responsabilités et interactions

| Module | Paquets | Responsabilité | Dépend de |
|---|---|---|---|
| Catalogue | `controller`, `service`, `repository`, `mapper` (produits) | créer, lire, modifier, supprimer les produits | base |
| Ventes | `controller`, `service`, `entity` (`Sale`, `SaleLine`) | enregistrer une vente, calculer son total, la restituer | catalogue (prix et noms), base |
| Sécurité | `security` | authentifier, délivrer et vérifier les jetons, appliquer les rôles | base (comptes) |
| Recommandations | `recommendation`, `.engine`, `.port`, `.adapter` | apprendre à partir des ventes et du catalogue, répondre aux demandes | ses deux ports seulement |
| Erreurs | `exception` | transformer toute erreur en réponse JSON normalisée | aucun module métier |

Trois flux à retenir :

1. **Toute requête** passe d'abord par le filtre de sécurité. Sans jeton valide : 401. Avec un jeton mais sans le bon rôle : 403. Le contrôleur n'est jamais appelé dans ces deux cas.
2. **Enregistrer une vente** : le service lit chaque produit, recopie son nom et son prix dans la ligne, calcule le total, enregistre le tout dans une seule transaction, puis publie un événement.
3. **Le module de recommandation écoute cet événement** une fois la transaction validée, et marque son modèle comme périmé. Il réapprend à la demande suivante.

```mermaid
sequenceDiagram
    participant C as Client
    participant F as Filtre JWT
    participant S as SaleService
    participant B as Base
    participant R as RecommendationService

    C->>F: POST /api/sales (jeton)
    F->>S: rôle MERCHANT vérifié
    S->>B: lire les produits
    S->>B: enregistrer vente et lignes
    S-->>R: SaleCreatedEvent (après validation)
    S->>C: 201, vente avec son total
    Note over R: modèle marqué périmé
    C->>R: GET /api/recommendations/products/1
    R->>B: relire catalogue et ventes
    R->>C: recommandations à jour
```

### 1.4 Justification par les attributs de qualité

**Évolutivité**

- Le module de recommandation ne connaît ni JPA ni les entités : il ne voit que deux interfaces, `CatalogPort` et `SalesHistoryPort`. Brancher une nouvelle source de données (avis clients, stocks, fichier d'export) revient à écrire une nouvelle implémentation, sans toucher à l'algorithme (US 8).
- L'algorithme est lui-même derrière une interface, `RecommendationTrainer`. En changer ne modifie ni le service ni l'API.
- Les ventes préviennent les autres modules par un événement, sans les appeler. Les stocks ou la fidélité pourront s'y abonner sans modifier le module de ventes (principe ouvert/fermé).
- Le jour où le calcul des recommandations pèsera trop lourd, ce module est déjà isolé : on remplace ses deux adaptateurs par des appels HTTP ou un flux d'événements et il devient un service à part.
- L'API est sans état (pas de session, jeton vérifié à chaque requête) : on peut lancer plusieurs instances derrière un répartiteur de charge.

**Robustesse**

- Une vente est enregistrée dans une transaction : toutes ses lignes, ou rien.
- Le total n'est jamais reçu de l'extérieur, il est toujours recalculé.
- Les entrées sont validées avant d'atteindre le métier (`@Valid`), et les entités refusent elles-mêmes un état incohérent (quantité nulle, prix négatif).
- La base porte les contraintes d'intégrité (clés étrangères, colonnes obligatoires) : un produit vendu ne peut pas disparaître.
- Une erreur du module de recommandation ne peut pas faire échouer une vente : l'événement n'est traité qu'après la validation de la transaction.
- Tout est refusé par défaut dans la configuration de sécurité ; on n'ouvre que ce qui est listé.

**Testabilité**

- Injection par constructeur partout : chaque classe se teste avec de fausses dépendances, sans démarrer Spring.
- Le moteur de recommandation est du Java pur, sans base ni réseau : ses tests s'exécutent en quelques millisecondes.
- Les ports permettent de tester le service de recommandation avec deux simples listes en mémoire.
- L'horloge est injectée là où le temps compte (expiration des jetons, durée de vie du modèle) : on teste l'expiration sans attendre.

---

## 2. Module Ventes

### 2.1 Schéma de la base de données

Le schéma complet est dans [`bdd/schema-base-de-donnees.pdf`](bdd/schema-base-de-donnees.pdf) et le script de création dans [`bdd/script.sql`](bdd/script.sql).

```mermaid
erDiagram
    PRODUCTS ||--o{ SALE_LINES : "est vendu dans"
    SALES ||--|{ SALE_LINES : "contient"

    PRODUCTS {
        bigint id PK
        varchar name
        varchar description
        numeric price
        timestamp created_at
        timestamp updated_at
    }
    SALES {
        bigint id PK
        timestamp sold_at
        numeric total_amount
        varchar created_by
    }
    SALE_LINES {
        bigint id PK
        bigint sale_id FK
        bigint product_id FK
        varchar product_name
        int quantity
        numeric unit_price
        numeric line_total
    }
    APP_USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
    }
```

### 2.2 Choix de conception

| Choix | Raison |
|---|---|
| Deux tables, `SALES` et `SALE_LINES` | une vente contient plusieurs produits (US 1) : c'est la forme normalisée d'une relation « un à plusieurs » |
| `unit_price` et `product_name` recopiés dans la ligne | une vente est un fait passé : si le prix du catalogue change demain, la vente d'hier doit garder le prix payé |
| `total_amount` stocké, mais calculé par l'application | la liste des ventes (US 2) s'affiche sans recalcul ; un test vérifie que le total reste égal à la somme des lignes |
| `NUMERIC` et `BigDecimal` pour l'argent | pas d'erreur d'arrondi, contrairement aux nombres à virgule flottante |
| Prix unitaire facultatif dans la demande | par défaut on prend le prix du catalogue ; le commerçant peut saisir un prix remisé |
| Clé étrangère de la ligne vers le produit | supprimer un produit déjà vendu est refusé (réponse 409) plutôt que de casser l'historique |

### 2.3 Ce qui a été repris de l'existant

Le code d'origine suivait un découpage en couches (contrôleur, service avec interface, dépôt, DTO de requête et de réponse, mapper). Le module de ventes suit **exactement le même découpage et les mêmes conventions de nommage**, pour qu'un développeur qui connaît le catalogue se repère tout de suite. Les principes SOLID appliqués :

- **Responsabilité unique** : le contrôleur traduit HTTP, le service porte la règle métier, l'entité protège sa cohérence, le mapper traduit vers l'API.
- **Ouvert/fermé** : l'événement `SaleCreatedEvent` permet d'ajouter des réactions à une vente sans modifier `SaleServiceImpl`.
- **Substitution et inversion des dépendances** : le contrôleur dépend de l'interface `SaleService`, jamais de son implémentation.
- **Ségrégation des interfaces** : le module de recommandation reçoit deux petites interfaces dédiées au lieu des dépôts complets.

Exemple de réponse à `POST /api/sales` :

```json
{
  "id": 9,
  "soldAt": "2026-11-30T23:02:32.0525472",
  "createdBy": "marie",
  "totalAmount": 1099.79,
  "lines": [
    {"productId": 1, "productName": "iPhone 15", "quantity": 1, "unitPrice": 999.99, "lineTotal": 999.99},
    {"productId": 10, "productName": "Wireless Mouse", "quantity": 2, "unitPrice": 49.90, "lineTotal": 99.80}
  ]
}
```

---

## 3. Sécurité de l'API

### 3.1 Opérations sensibles identifiées

| Opération | Risque si elle reste ouverte | Protection |
|---|---|---|
| Créer, modifier un produit | fausser les prix du commerce | rôle ADMIN ou MERCHANT |
| Supprimer un produit | perte de données, irréversible | rôle ADMIN seulement |
| Enregistrer une vente | fausser le chiffre d'affaires | rôle ADMIN ou MERCHANT |
| Lire les ventes | divulguer le chiffre d'affaires | rôle ADMIN ou MERCHANT |
| Forcer un réapprentissage | calcul coûteux, déni de service | rôle ADMIN |
| Console H2 | accès direct à toute la base | désactivée |
| Tout le reste de `/api` | exposition du catalogue | être connecté |

### 3.2 Mécanisme retenu

**Authentification par jeton JWT signé, autorisation par rôle.**

1. Le client envoie identifiant et mot de passe à `POST /api/auth/login`.
2. Le serveur compare le mot de passe à l'empreinte BCrypt stockée, puis délivre un jeton signé (HS256) valable une heure, qui contient l'identifiant et le rôle.
3. Le client renvoie ce jeton dans l'en-tête `Authorization: Bearer …` à chaque requête.
4. Le filtre de Spring Security vérifie la signature et la date d'expiration, puis applique les règles par rôle de `SecurityConfig`.

### 3.3 Justification des choix

| Choix | Pourquoi |
|---|---|
| JWT plutôt que session | l'API sert un client web et une application mobile, et doit pouvoir tourner en plusieurs instances : un jeton vérifiable sans mémoire partagée convient aux deux |
| Module « serveur de ressources » de Spring Security | la vérification du jeton est faite par le composant standard et éprouvé du framework, pas par un filtre écrit à la main ; le jour où ShopWise adopte un fournisseur d'identité (OAuth2, OpenID Connect), seule la source de la clé change |
| HS256 (clé secrète partagée) | un seul service signe et vérifie : une clé symétrique suffit. Avec plusieurs services, on passerait à RS256, où seul l'émetteur détient la clé privée |
| Clé lue dans la configuration, 32 octets au minimum | l'application refuse de démarrer avec une clé trop courte ; la valeur du dépôt ne sert qu'au développement |
| BCrypt pour les mots de passe | empreinte lente et salée : une fuite de la table ne révèle pas les mots de passe |
| Durée de vie d'une heure | un jeton volé ne sert pas longtemps ; un jeton ne se révoque pas avant son expiration, c'est la contrepartie connue du choix « sans état » |
| Refus par défaut (`anyRequest().denyAll()`) | une adresse oubliée dans la configuration est fermée, pas ouverte |
| Protection CSRF désactivée | elle protège les sessions par cookie ; ici il n'y a ni cookie ni session |
| Même message pour « compte inconnu » et « mauvais mot de passe » | ne pas révéler quels comptes existent |

### 3.4 Erreurs normalisées (US 6)

Toutes les erreurs, y compris les 401 et 403 émis par les filtres de sécurité, sortent du même gestionnaire (`CustomExceptionHandler`) et ont la même forme :

```json
{
  "code": "FORBIDDEN",
  "message": "You do not have permission to perform this action",
  "status": 403,
  "path": "/api/products/1",
  "timestamp": "2026-11-30T22:02:32.573596900Z"
}
```

| Code HTTP | `code` | Quand |
|---|---|---|
| 400 | `VALIDATION_ERROR` | un champ est invalide ; le détail par champ est dans `details` |
| 400 | `MALFORMED_REQUEST` | le corps n'est pas du JSON lisible |
| 400 | `INVALID_PARAMETER` | un paramètre a une valeur impossible (identifiant non numérique, `limit` hors bornes) |
| 401 | `UNAUTHORIZED` | jeton absent, invalide ou expiré ; identifiants faux |
| 403 | `FORBIDDEN` | connecté, mais le rôle ne suffit pas |
| 404 | `NOT_FOUND` | produit, vente ou adresse inconnus |
| 405 | `METHOD_NOT_ALLOWED` | méthode HTTP non prévue à cette adresse |
| 409 | `CONFLICT` | l'opération contredit des données existantes (supprimer un produit déjà vendu) |
| 500 | `INTERNAL_ERROR` | erreur imprévue ; le détail reste dans les journaux, jamais dans la réponse |

Changement assumé par rapport au code d'origine : le 404 renvoyait un simple texte et le 400 un objet sans structure commune. Les adresses et les codes de succès n'ont pas changé.

---

## 4. Recommandations par apprentissage automatique

### 4.1 Périmètre

| | |
|---|---|
| Données exploitées | les ventes (quels produits sont dans le même ticket, en quelle quantité) et le catalogue (nom et description) |
| Recommandations produites | « souvent acheté avec ce produit », « produit similaire » pour un article sans historique, et les meilleures ventes |
| Usage visé | le commerçant sait quoi proposer en caisse ou mettre côte à côte en rayon |
| Hors périmètre | la recommandation par client : les ventes ne sont pas rattachées à un client, ce qui évite aussi de traiter des données personnelles |

### 4.2 L'algorithme : filtrage collaboratif entre produits, complété par le contenu

L'apprentissage est non supervisé : le modèle découvre seul, dans les tickets, quels produits vont ensemble. Il combine deux mesures de ressemblance entre deux produits *i* et *j*.

**a) Filtrage collaboratif (ce que disent les ventes).** On représente chaque produit par la liste des tickets où il apparaît. Deux produits sont proches si ces listes se recoupent. La mesure est le cosinus :

```
collaboratif(i, j) = nombre de tickets contenant i et j / √( tickets contenant i × tickets contenant j )
```

Le cosinus vaut 1 si les deux produits sont toujours vendus ensemble, 0 s'ils ne le sont jamais. Diviser par la racine évite qu'un produit très vendu paraisse proche de tout.

**b) Contenu (ce que disent les textes).** Le nom et la description de chaque produit deviennent un vecteur TF-IDF : un mot pèse lourd s'il est fréquent dans ce texte et rare dans les autres. La ressemblance est encore un cosinus, calculé avec Apache Commons Math.

**c) Mélange selon la quantité de données.**

```
note(i, j) = α × collaboratif(i, j) + (1 − α) × contenu(i, j)        avec α = n / (n + k)
```

*n* est le nombre de tickets contenant le produit *i* et *k* un réglage (3 par défaut, `shopwise.recommendation.smoothing`).

- Un produit jamais vendu (*n* = 0) a α = 0 : il est recommandé uniquement par ressemblance de texte. C'est la réponse au problème du **démarrage à froid**, crucial pour un petit commerce qui ajoute souvent des références.
- À *n* = *k* ventes, les deux sources pèsent autant.
- Plus le produit se vend, plus on fait confiance aux ventes réelles.

**Exemple chiffré sur les données de démonstration.** L'iPhone 15 figure dans 3 tickets, sa coque dans 2, et les deux ensemble dans 2.

- collaboratif = 2 / √(3 × 2) = 0,816
- contenu = 0,614 (la description de la coque contient « Apple iPhone 15 smartphone »)
- α = 3 / (3 + 3) = 0,5
- note = 0,5 × 0,816 + 0,5 × 0,614 = **0,715**

Réponse réelle de `GET /api/recommendations/products/1` :

| Rang | Produit | Note | Raison |
|---|---|---|---|
| 1 | iPhone 15 Case | 0,715 | souvent achetés ensemble |
| 2 | AirPods Pro | 0,462 | souvent achetés ensemble |
| 3 | USB-C Charger 30W | 0,209 | souvent achetés ensemble |
| 4 | Samsung Galaxy S24 | 0,138 | produit similaire (jamais vendus ensemble) |
| 5 | MacBook Pro 16" | 0,069 | produit similaire |

Chaque recommandation porte sa **raison**, pour que le commerçant comprenne pourquoi elle lui est faite.

### 4.3 Cycle de vie du modèle

- **Apprentissage** : `HybridRecommendationTrainer.train(catalogue, ventes)` rend un modèle figé, où chaque produit a déjà sa liste de voisins triée. Répondre à une requête est donc une simple lecture.
- **Réapprentissage** : après chaque vente validée (événement), quand le modèle a plus d'une minute (`shopwise.recommendation.model-ttl`, pour suivre les changements du catalogue), ou sur demande d'un administrateur.
- **Isolation** (US 8) : le moteur (`recommendation.engine`) est du Java pur ; il ne connaît ni Spring Data ni les entités.

### 4.4 Pourquoi cet algorithme

- Il **fonctionne avec très peu de données**, ce qui est la réalité d'une épicerie de quartier : quelques dizaines de tickets suffisent à produire des résultats sensés.
- Il est **explicable**, calculable à la main, donc vérifiable par des tests exacts.
- Il tourne **dans la JVM**, sans service ni infrastructure supplémentaire, en accord avec l'objectif « digitalisation à faible coût ».

Un réseau de neurones n'est pas retenu à ce stade : il demande beaucoup plus de données qu'un commerce n'en produit, il n'explique pas ses réponses, et il ferait moins bien qu'un filtrage collaboratif sur un si petit volume.

### 4.5 Limites connues et pistes d'amélioration

| Limite actuelle | Piste |
|---|---|
| Le modèle est recalculé en entier à chaque apprentissage, et garde une matrice produit × produit en mémoire : adapté à quelques milliers de produits | apprentissage incrémental ; ne garder que les *N* meilleurs voisins ; calcul distribué (Spark) pour une plateforme multi-commerces |
| Un seul modèle pour toute la base | un modèle par commerce, dès que la plateforme sera multi-commerces |
| Toutes les ventes pèsent autant, quelle que soit leur date | pondérer les ventes récentes pour suivre les saisons |
| Les quantités ne comptent que pour les meilleures ventes | les intégrer dans la matrice (retour implicite pondéré) |
| Le texte est comparé mot à mot | plongements sémantiques (embeddings) pour rapprocher « café » et « expresso » |
| Pas de recommandation par client | rattacher les ventes à une carte de fidélité, avec consentement (RGPD), puis factorisation de matrice ou modèle neuronal quand le volume le permettra |
| Pas de mesure de qualité en production | suivre le taux de recommandations suivies d'un achat ; évaluer hors ligne en cachant une partie des tickets (précision@k) |
| Le modèle vit dans la mémoire d'une instance | le partager (cache distribué) ou l'extraire dans un service dédié si l'on multiplie les instances |

---

## 5. Stratégie de tests

### 5.1 Trois niveaux

La suite suit la pyramide des tests : beaucoup de tests unitaires rapides, moins de tests d'intégration, et des tests d'API qui valident les récits utilisateur de bout en bout.

| Niveau | Ce qu'on vérifie | Outils | Classes | Tests |
|---|---|---|---|---|
| Unitaire | une règle métier isolée, sans Spring ni base | JUnit 5, Mockito, AssertJ | `ProductServiceImplTest`, `SaleServiceImplTest`, `TokenServiceTest`, `TfIdfVectorizerTest`, `HybridRecommendationTrainerTest`, `RecommendationServiceTest` | 49 |
| Intégration | les vraies requêtes SQL et le schéma, sur une base H2 | `@DataJpaTest` | `SaleRepositoryTest` | 5 |
| API | une requête HTTP qui traverse sécurité, validation, service et base | `@SpringBootTest`, MockMvc | `ProductApiNonRegressionTest`, `SaleApiTest`, `SecurityApiTest`, `RecommendationApiTest`, `AppApplicationTests` | 43 |

Chaque classe porte une étiquette JUnit (`unit`, `integration`, `api`, et `non-regression`), ce qui permet de n'en lancer qu'une partie.

### 5.2 Non-régression

Le code de départ n'avait qu'un test (le démarrage du contexte). **Avant d'ajouter les nouvelles fonctionnalités, le comportement du catalogue a été figé par des tests** :

- `ProductServiceImplTest` (8 tests) décrit le service d'origine : création, lecture, liste, modification, suppression, et les cas « introuvable ».
- `ProductApiNonRegressionTest` (7 tests) rejoue le cycle complet par HTTP : mêmes adresses, mêmes codes de succès (200, 201, 204), mêmes champs dans les réponses.

Ces tests restent verts après les évolutions. Les deux seuls changements de comportement sont voulus et demandés par l'énoncé : un jeton est désormais exigé, et les erreurs ont le format normalisé.

### 5.3 Correspondance avec les récits utilisateur

| Récit | Tests qui le prouvent |
|---|---|
| US 1 enregistrer une vente | `SaleApiTest.us1_*`, `SaleServiceImplTest` (total, prix par défaut, produit inconnu) |
| US 2 lister les ventes | `SaleApiTest.us2_*`, `SaleRepositoryTest.salesAreListedFromTheMostRecentToTheOldest` |
| US 3 détail d'une vente | `SaleApiTest.us3_*` |
| US 4 autorisation, 403 | `SecurityApiTest.us4_*` (6 tests) |
| US 5 authentification, 401 | `SecurityApiTest.us5_*` (8 tests : sans jeton, jeton invalide, jeton expiré, mauvais mot de passe), `TokenServiceTest` |
| US 6 erreurs normalisées | `SecurityApiTest.us6_*`, contrôles du format dans `SaleApiTest` |
| US 7 recommandations | `RecommendationApiTest.us7_*`, `HybridRecommendationTrainerTest` |
| US 8 module isolé | `RecommendationServiceTest`, qui fait tourner le module avec de fausses sources de données et sans Spring |

Les tests de sécurité ne prennent pas de raccourci : ils se connectent, reçoivent un vrai jeton signé et l'envoient dans l'en-tête.

### 5.4 Lancer les tests

```bash
mvn test                                    # tout : 97 tests
mvn test -Dgroups=unit                      # un seul niveau : unit, integration ou api
mvn test -Dgroups=non-regression            # seulement la non-régression du catalogue
mvn test -Dtest=SecurityApiTest             # une seule classe
```

### 5.5 Couverture

`mvn test` produit le rapport JaCoCo dans `target/site/jacoco/index.html`. Une copie est déposée dans [`couverture/backend/index.html`](couverture/backend/index.html).

| Mesure | Résultat |
|---|---|
| Lignes | 96,1 % |
| Branches | 90,6 % |
| Instructions | 97,2 % |

Il n'y a pas de rapport `couverture/frontend` : l'étude de cas porte uniquement sur le backend.

---

## 6. Docker

```bash
docker build -t shopwise-api .
docker run -p 8080:8080 -e SHOPWISE_JWT_SECRET="une-cle-d-au-moins-32-caracteres-ici" shopwise-api
```

L'image est construite en deux étapes : Maven compile dans la première, la seconde ne contient que le JRE et le jar, et l'application n'y tourne pas en administrateur.

## 7. Organisation du dépôt

```
bdd/
  schema-base-de-donnees.pdf     schéma de la base
  script.sql                     création des tables
couverture/backend/              rapport de couverture JaCoCo
src/main/java/com/shopwise/app/
  controller, service, repository, entity, dto, mapper     catalogue et ventes
  event/                         événement publié à chaque vente
  exception/                     format d'erreur unique
  security/                      connexion, jetons, règles d'accès
  recommendation/                API et service du module
    engine/                      apprentissage (Java pur)
    port/                        ce dont le module a besoin
    adapter/                     branchement sur la base
src/test/java/com/shopwise/app/  tests, rangés comme le code ; integration/ et api/ à part
Dockerfile
readme.md
declaration-usage-ia.md          déclaration d'usage de l'IA
```

## 8. Limites connues

- La base est une base H2 en mémoire, recréée à chaque démarrage : c'est celle du code d'origine. Le script `bdd/script.sql` est en SQL standard pour passer à PostgreSQL ; il resterait à ajouter le pilote et un outil de migration de schéma (Flyway).
- Un jeton ne peut pas être révoqué avant son expiration, et il n'y a pas de jeton de rafraîchissement.
- Il n'y a pas d'API de gestion des comptes : les trois comptes sont créés au démarrage.
- Les listes ne sont pas paginées.
- Les ventes ne sont pas rattachées à un commerce : le multi-commerces demandé à terme reste à concevoir.
