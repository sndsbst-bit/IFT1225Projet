# Boussole : plateforme de planification des études

IFT2255 Génie logiciel · Automne 2026 · Équipe 24 · Release : `phase-3`

Boussole aide une personne étudiante à préparer sa session avant de s'inscrire. Elle cherche les cours dans l'API Planifium, fournie par le cours ([guide d'utilisation](https://ift2255.udem.monuni.ca/guide-api/)), vérifie chaque ajout (préalables, conflits d'horaire, plafond de crédits, dates limites) et suit les demandes de projets supervisés.

## 1. Démarrer l'application

Il faut seulement Docker, avec Docker Compose. À la racine du dépôt :

```bash
docker compose up --build
```

Ouvrez ensuite **http://localhost:8080**. Le premier démarrage télécharge les dépendances et prend quelques minutes. Pour arrêter : `Ctrl+C`, puis `docker compose down` (ajoutez `-v` pour effacer aussi les données).

## 2. Lancer les tests dans le conteneur

```bash
docker compose run --rm --build tests
```

92 tests unitaires, sans base de données ni accès à Planifium.

## 3. Variables d'environnement

Aucune n'est obligatoire. Pour en changer une, copiez **`.env.example`** vers `.env`.

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `BOUSSOLE_PORT` | `8080` | Port sur votre poste |
| `BOUSSOLE_BD_MOT_DE_PASSE` | `boussole` | Mot de passe de PostgreSQL, à choisir avant le premier démarrage |
| `BOUSSOLE_DEMO` | `true` | Affiche les outils de démonstration |
| `BOUSSOLE_DATE` | `2027-01-08` | Date de départ de l'horloge en démonstration ; vide = date réelle |
| `BOUSSOLE_SESSION` | `H27` | Session planifiée |
| `PLANIFIUM_URL` | API publique | Adresse de Planifium |
| `PLANIFIUM_DELAI_MS` | `10000` | Délai d'attente de Planifium |

## 4. Essayer les six cas

La barre violette permet d'avancer d'un jour, de simuler une panne de Planifium et de tout réinitialiser. Le menu **Compte** change de personne (comptes fictifs, sans mot de passe).

| Cas | Déroulement normal | Chemin d'échec |
| --- | --- | --- |
| **1. Importer un relevé de notes** | Compte Camille Roy. Sous « Mon dossier », ouvrez « Importer un relevé », téléchargez le relevé de Camille, choisissez-le, cochez l'accord, puis Importer. | Importez sans cocher l'accord, ou avec le relevé d'Alex. La saisie manuelle marque le dossier « non vérifié ». |
| **2. Chercher un cours et voir son détail** (imposé) | Cherchez `ift 2255` ou `génie logiciel`, puis Voir le détail. | Cherchez `ZZZ9999`. Ou simulez une panne, puis cherchez un cours jamais consulté. |
| **3. Ajouter un cours à une session** (imposé) | Ajoutez `IFT2015`, section A. | Ajoutez `IFT3395` (préalables manquants), puis `IFT1800` section A (conflit avec IFT2015, sections B et C proposées). |
| **4. Valider un choix de cours** | Cliquez Confirmer le plan. Sous 12 crédits, acceptez la conséquence. | Annulez la fenêtre : le plan reste non confirmé. |
| **5. Retirer un cours d'une session** | Cliquez Retirer : le total et la progression changent. | Avancez jusqu'au 22 janvier 2027, puis Retirer : la conséquence doit être acceptée. |
| **6. Postuler à une offre encadrée** | Onglet Projets supervisés : demande sur « Outil d'aide à la correction ». Compte Prof. Lavoie : Accepter, puis Proposer une entente. Compte Camille : soumettre. Compte Conseil : Approuver. Le projet entre dans le plan. | Demande sur « Détection d'anomalies » (60 crédits requis). Ou demande sans réponse : avancez de 6 jours (rappel), puis de 2 autres (expiration). |

Faites l'import en premier : sans dossier, Planifium considère qu'aucun préalable n'est réussi.

## 5. Diagrammes

| Diagramme | Emplacement |
| --- | --- |
| **Séquences (D3)** : sources `.drawio`, images `.png` et `.svg` | `docs/sequences/` |
| C4 niveau 3 (B1), classes (B2), parcours de données (B4) | `docs/` |
| Diagrammes de la phase 1, dont le C4 niveaux 1 et 2 | `docs/diagrammes/` |

```bash
python3 docs/sequences/verifier_sequences.py   # chaque message existe-t-il dans le code ?
python3 docs/generer_classes.py                # régénère B2 à partir du code Java
```

## 6. Organisation du dépôt

```
.
├── Dockerfile, compose.yaml, .env.example
├── pom.xml
├── src/main/java/ca/umontreal/boussole/   un paquet par composant du C4 niveau 3
│   ├── web/             contrôleurs REST et objets présentés
│   ├── planification/   plans de session
│   ├── demandes/        cycle de vie des demandes et ententes
│   ├── catalogue/       cours, programme, offres, repères
│   ├── profil/, synchro/        dossier et import du relevé
│   ├── regles/          moteur de règles : une classe par règle
│   ├── planifium/, cache/       appel, copie datée, traduction
│   ├── echeances/, calendrier/, notification/
│   └── depots/          Spring Data JPA
├── src/main/resources/
│   ├── application.yml  règles, dates limites, comptes
│   └── static/          interface web et relevés d'essai
├── src/test/            tests unitaires (JUnit 5, Mockito, AssertJ)
├── docs/                diagrammes et rapports (D5, B3, phases 1 à 3)
└── prototype/           prototype de la phase 1, conservé pour référence
```

## 7. Limites connues

- Comptes, relevés, offres encadrées et dates limites sont fictifs. Les cours, horaires et programmes viennent de Planifium.
- Boussole n'inscrit pas aux cours : l'inscription se fait dans Synchro.
- Les intentions multi-sessions, les repères, les dérogations et la publication d'offres existent dans l'API et les tests, mais pas encore dans l'interface.

## 8. Équipe

Soundous Bestam, Ahmed Nassim Es-Snoussi, Victorio Nascimento.

L'usage des outils d'assistance est déclaré dans le rapport de phase 3 (`docs/rapport/`).
