# Spécifications fonctionnelles et techniques

> **Projet** : _life-control_ (nom actuel : **Bullet** ; « Sélène », ancien nom de code, subsiste dans l'image Docker de dev — voir §1.3)
> **Plateforme** : Android (smartphone)
> **Version du document** : 0.1 — 24/11/2026
> **Statut** : brouillon à valider

---

## Sommaire

1. [Présentation](#1-présentation)
2. [Glossaire](#2-glossaire)
3. [Utilisateurs cibles](#3-utilisateurs-cibles)
4. [Périmètre et lotissement](#4-périmètre-et-lotissement)
5. [Spécifications fonctionnelles](#5-spécifications-fonctionnelles)
6. [Règles de gestion](#6-règles-de-gestion)
7. [Badges](#7-badges)
8. [Contenus éditoriaux](#8-contenus-éditoriaux)
9. [Exigences non fonctionnelles](#9-exigences-non-fonctionnelles)
10. [Spécifications techniques](#10-spécifications-techniques)
11. [Modèle de données](#11-modèle-de-données)
12. [Stratégie de tests](#12-stratégie-de-tests)
13. [Questions ouvertes](#13-questions-ouvertes)
14. [État de l'implémentation](#14-état-de-limplémentation)

---

## 1. Présentation

### 1.1 Vision

Une application mobile **bienveillante et ludique** pour reprendre le contrôle de sa vie, **à la carte** :
arrêter ou limiter des comportements que l'on veut réduire (cigarette, alcool, viande…) et installer des
habitudes positives (sport, lecture, alimentation végane…).

Le cœur de l'application est un **journal quotidien** inspiré du bullet-journal : chaque jour, on note ses
réussites ou ses écarts. L'application en tire une **vue d'ensemble** sur la période de son choix
(semaine, mois, trimestre, année), des **statistiques**, et récompense les progrès par des **badges**
dont on voit la progression à l'avance.

### 1.2 Principes directeurs

| Principe | Traduction concrète |
|---|---|
| **Bienveillance** | Un écart n'est jamais présenté comme un échec définitif. Pas de message culpabilisant, pas de badge perdu. On valorise la reprise après un craquage. |
| **À la carte** | Autant d'habitudes que voulu, chacune avec son propre objectif, son mode de suivi et ses rappels. |
| **Rapidité de saisie** | Noter sa journée doit prendre moins de 10 secondes (1 tap par habitude depuis l'accueil). |
| **Vue d'ensemble** | Toujours pouvoir prendre du recul : calendrier, carte de chaleur, période sélectionnable. |
| **Ludique et illustré** | Illustrations, animations de célébration, badges à collectionner. |
| **Documenté** | Chaque habitude du catalogue est accompagnée d'une fiche : bénéfices, conseils, ressources d'aide. |
| **Vie privée** | Données de santé sensibles : tout reste sur le téléphone, aucun compte requis. |

### 1.3 Nom de l'application

Le nom définitif reste à trouver. Critères : court, positif, prononçable en français et en anglais,
disponible sur le Play Store et non déposé comme marque (vérification INPI / EUIPO à faire).

Retenu pour le moment : **Bullet** (clin d'œil au bullet journal). Autres pistes : **Sélène** (ancien nom de code), **Reprise**, **Pacte**, **Pilote**, **Libre**, **Élan**, **Cap**, **Reprise**, **Petits Pas**,
**Tenir**, **Kairos**, **Boussole**.

---

## 2. Glossaire

| Terme | Définition |
|---|---|
| **Habitude** | Un comportement suivi par l'utilisateur. Elle a un **sens** (arrêter, limiter ou commencer). |
| **Sens** | `ARRÊTER` (objectif zéro), `LIMITER` (ne pas dépasser un seuil), `COMMENCER` (atteindre un minimum). |
| **Mode de suivi** | `SUCCÈS/ÉCHEC` (binaire : fait / pas fait, tenu / craqué), `NOMBRE` (on compte : cigarettes si craquage, verres d'eau, repas végétariens, pages…), `DURÉE` (minutes). Choisi pour chaque habitude, modifiable à tout moment. |
| **Variante de suivi** | Façon de suivre proposée par un modèle du catalogue, qui pré-remplit sens, mode, unité et seuil (ex. « Manger végétarien » : journées végétariennes, repas végétariens comptés, ou repas avec viande comptés). |
| **Objectif** | La cible associée à une habitude : seuil + fréquence (ex. « ≤ 2 verres par jour », « 30 min de sport 3 fois par semaine »). |
| **Entrée** | Ce que l'utilisateur note pour une habitude un jour donné (statut et/ou valeur, note, humeur). |
| **Jour réussi** | Jour où l'objectif est atteint selon les règles du §6. |
| **Écart / craquage** | Jour où l'objectif n'est pas atteint. |
| **Jour neutre** | Jour non planifié par l'objectif ou mis en pause : il ne compte ni comme réussite ni comme écart. |
| **Série** | Nombre de périodes (jours ou semaines) réussies consécutives. |
| **Badge** | Récompense débloquée en atteignant une condition ; peut avoir plusieurs niveaux. |
| **Fiche** | Contenu éditorial documentant une habitude du catalogue. |

---

## 3. Utilisateurs cibles

| Persona | Besoin principal |
|---|---|
| **Claire, 34 ans, fumeuse depuis 15 ans** | Arrêter la cigarette, voir l'argent économisé et les bénéfices santé, être aidée au moment des envies. |
| **Thomas, 28 ans** | Réduire l'alcool le week-end (≤ 3 verres) sans forcément arrêter ; voir sa tendance sur un trimestre. |
| **Inès, 22 ans** | Commencer le sport 3 fois par semaine et lire 20 pages par jour ; aime collectionner les badges. |
| **Marc, 45 ans** | Passer progressivement au végétarien puis au végan ; veut des conseils et recettes pour démarrer. |

Hypothèses : utilisateurs non techniques, usage quotidien bref (1 à 2 ouvertures par jour), sensibles à la
confidentialité.

---

## 4. Périmètre et lotissement

### 4.1 MVP (V1)

- Onboarding et choix des premières habitudes
- Catalogue d'habitudes prédéfinies + création d'habitudes personnalisées
- Saisie quotidienne (aujourd'hui et jours passés)
- Calendrier mensuel par habitude et vue globale
- Vue d'ensemble sur période sélectionnable avec statistiques et carte de chaleur
- Badges avec progression visible
- Fiches documentées pour les habitudes du catalogue, numéros d'aide
- Rappels par notification
- Export / import des données (JSON)
- Thème clair / sombre, français (anglais préparé)

### 4.2 V2 (pistes)

- Bouton « SOS envie » (exercice de respiration, minuteur, rappel de ses motivations)
- Widget écran d'accueil (saisie rapide + série en cours)
- Journées joker (pause maladie / vacances)
- Chronologie des bénéfices santé (tabac, alcool)
- Verrouillage biométrique de l'application
- Traduction anglaise complète
- Défis thématiques (Dry January, Mois sans tabac, Veganuary)
- Synchronisation chiffrée multi-appareils (optionnelle)
- Intégration Health Connect (import automatique des séances de sport, pas)

### 4.3 Hors périmètre

- Version iOS / web
- Fonctions sociales (amis, classements publics)
- Suivi médical ou conseil thérapeutique personnalisé : l'application **n'est pas un dispositif médical**

---

## 5. Spécifications fonctionnelles

Les identifiants `F-xx` servent de référence pour le développement et les tests.

### 5.1 Navigation générale

Barre de navigation inférieure à 5 onglets :

| Onglet | Contenu |
|---|---|
| **Aujourd'hui** | Liste des habitudes du jour, saisie rapide, séries en cours, prochain badge proche |
| **À faire** | Liste de tâches indépendante des objectifs ; chaque tâche cochée augmente la chance d'une meilleure carte du jour |
| **Calendrier** | Calendrier mensuel (toutes habitudes ou une habitude), vue d'ensemble par période |
| **Récompenses** | Deux onglets : Badges (débloqués et en cours) et Cartes à collectionner (avec l'échange et le don de cartes, F-18c) |
| **Découvrir** | Catalogue, fiches documentées, ressources d'aide |

Accès aux **Paramètres** via l'icône en haut de l'écran Aujourd'hui.

### 5.2 Onboarding — F-01

1. 3 écrans illustrés présentant le concept (journal, vue d'ensemble, badges). Bouton « Passer ».
2. Choix des premières habitudes dans le catalogue (multi-sélection, par catégories « Arrêter / Limiter » et « Commencer »), ou « Créer la mienne ».
3. Pour chaque habitude choisie : configuration rapide de l'objectif (valeurs par défaut proposées).
4. Proposition d'activer les rappels (demande de permission `POST_NOTIFICATIONS`).
5. Arrivée sur l'écran Aujourd'hui.

Critères d'acceptation :
- L'onboarding se complète en moins de 2 minutes avec les valeurs par défaut.
- L'onboarding n'est affiché qu'au premier lancement (rejouable depuis les paramètres).
- Aucun compte, aucune adresse e-mail n'est demandée.

### 5.3 Gestion des habitudes

#### F-02 — Ajouter une habitude depuis le catalogue

Le catalogue propose des modèles pré-remplis (nom, icône, couleur, sens, mode de suivi, unité, objectif
par défaut, fiche associée). Exemples :

| Arrêter / Limiter | Commencer |
|---|---|
| Cigarette | Sport |
| Alcool | Lecture |
| Sucre / sodas | Alimentation végane |
| — | Manger végétarien (voir ci-dessous) |
| Réseaux sociaux (temps d'écran) | Méditation |
| Café | Boire de l'eau |
| Grignotage | Marche (pas quotidiens) |
| Jeux d'argent | Se coucher à heure fixe |
| Achats compulsifs | Écriture / journal intime |
| Cannabis | Apprendre une langue |
| Se ronger les ongles | Gratitude (3 choses positives) |
| Jeux vidéo (excès) | Cuisiner maison |

**Variantes de suivi.** Quand un modèle peut se suivre de plusieurs façons, le formulaire de création
propose d'abord « Comment veux-tu suivre ? ». Choisir une variante pré-remplit sens, mode, unité, seuil
et fréquence (le nom et l'icône aussi, s'ils n'ont pas été modifiés). Tout reste ajustable ensuite.
La première variante correspond aux réglages par défaut du modèle (utilisés par l'accueil).

| Modèle | Variantes |
|---|---|
| Manger végétarien | Journées végétariennes (Commencer, succès/échec) · Compter mes repas végétariens (Commencer, nombre, ≥ 1 par jour) · Compter mes repas avec viande (Limiter, nombre, ≤ 1 par jour) |
| Cigarette | Compter mes cigarettes (Arrêter, nombre) · Journées sans tabac (Arrêter, succès/échec) |
| Alcool | Compter mes verres (Limiter, nombre) · Journées sans alcool (Arrêter, succès/échec) |
| Sucreries, Grignotage, Cannabis | Journées sans… (succès/échec) · Compter (Arrêter, nombre) |
| Journée végane | Journées véganes · Compter mes repas véganes (≥ 1 par jour) |
| Lecture | Compter mes pages · Lire chaque jour (succès/échec) |
| Sport | Compter mes minutes · Séance faite ou non (succès/échec) |

**Végétarien et viande : un seul modèle.** Arrêter la viande et devenir végétarien sont le même objectif
vu de deux côtés ; deux modèles distincts (« Viande », Arrêter, et « Journée végétarienne », Commencer)
prêtaient à confusion. Ils sont réunis dans **« Manger végétarien »**, dont les variantes couvrent les
deux approches. Les habitudes créées avec l'ancien modèle « Viande » (identifiant `meat`) sont rattachées
à `vegetarian` (migration de base v4 → v5 et import de sauvegarde) sans changer leur nom, leur mode ni
leur historique.

#### F-03 — Créer une habitude personnalisée

Formulaire :

| Champ | Type | Obligatoire | Remarque |
|---|---|---|---|
| Nom | Texte (1–40 car.) | Oui | |
| Sens | Arrêter / Limiter / Commencer | Oui | |
| Mode de suivi | Succès-Échec / Nombre / Durée | Oui | `LIMITER` impose Nombre ou Durée |
| Unité | Texte (ex. « verres », « repas végétariens ») | Si Nombre | |
| Seuil | Nombre | Si Limiter ou Commencer + Nombre/Durée | max pour Limiter (ex. ≤ 1 repas avec viande), min pour Commencer (ex. ≥ 1 repas végétarien, ≥ 6 verres d'eau) |
| Fréquence | Tous les jours / N fois par semaine / Certains jours | Oui | |
| Icône | Choix dans une bibliothèque | Oui | valeur par défaut |
| Couleur | Palette de 12 couleurs | Oui | valeur par défaut |
| Date de début | Date | Oui | par défaut aujourd'hui |
| Coût unitaire | Montant (€) | Non | permet le calcul des économies (Arrêter / Limiter) |
| Consommation de référence | Nombre par jour | Non | ex. 15 cigarettes/jour avant l'arrêt, pour calculer les économies |
| Ma motivation | Texte libre | Non | affiché dans la fiche de l'habitude et en cas d'écart |

#### F-04 — Modifier une habitude

Tous les champs sont modifiables. Un changement d'**objectif** (seuil, fréquence) ne s'applique qu'à
partir de la date du changement : l'historique reste évalué avec l'ancien objectif (voir RG-08).

#### F-05 — Archiver / supprimer une habitude

- **Archiver** : l'habitude disparaît de l'écran Aujourd'hui mais son historique reste consultable et
  compte dans les statistiques des périodes passées. Désarchivable.
- **Supprimer** : suppression définitive de l'habitude et de ses entrées après confirmation explicite
  (« Tapez SUPPRIMER » ou double confirmation). Les badges déjà débloqués sont conservés.

#### F-06 — Réordonner les habitudes

Glisser-déposer sur l'écran Aujourd'hui.

### 5.4 Saisie quotidienne — écran Aujourd'hui

#### F-07 — Saisie rapide

Chaque habitude planifiée ce jour est une carte affichant : icône, nom, objectif, série en cours,
état du jour.

| Mode | Interaction |
|---|---|
| Succès/Échec, sens Commencer | Tap = « Fait ✓ ». Re-tap = annuler. |
| Succès/Échec, sens Arrêter | Deux boutons : « Tenu 💪 » / « Craqué ». |
| Nombre | Boutons `−` / `+` (pas configurable) + saisie directe au tap long. |
| Durée | Saisie en minutes, raccourcis (+10, +15, +30). |

Retour visuel immédiat : la carte change de couleur selon le statut calculé (réussi / écart / en cours).
Une **animation de célébration** se joue quand l'objectif du jour est atteint ou qu'un badge est débloqué.

#### F-08 — Détail d'une entrée

Au tap sur la carte (hors boutons) : feuille de détail permettant d'ajouter
- une **note** libre (500 car. max),
- une **humeur** (échelle de 5 émojis),
- en cas d'écart, un **déclencheur** (stress, soirée, ennui, fatigue, social, autre — liste personnalisable).

#### F-09 — Saisie rétroactive

Navigation jour par jour (flèches / swipe) ou depuis le calendrier : on peut remplir ou corriger
n'importe quel jour passé depuis la date de début de l'habitude. Impossible de saisir un jour futur.

#### F-10 — Message après un écart

Après un « Craqué » ou un dépassement de seuil, affichage d'un message bienveillant (rotation parmi une
liste), rappel de la motivation saisie par l'utilisateur et, pour les addictions, lien vers la fiche et
les ressources d'aide.

#### F-11 — Résumé du jour

En haut de l'écran : « 3 / 4 objectifs tenus aujourd'hui », progression vers le badge le plus proche
(« Encore 2 jours pour débloquer _Une semaine sans tabac_ »).

#### F-11b — Liste « À faire »

Onglet à part « À faire » : liste simple de tâches texte (200 caractères max.), **indépendante des objectifs**,
que l'utilisateur ajoute, coche et archive.

- **Cocher** une tâche enregistre le jour logique courant (RG-02) comme date de réalisation ; décocher l'efface.
  Une tâche faite reste affichée, barrée, jusqu'à son archivage.
- **Archiver** retire une tâche de la liste (une à une ou « Archiver les faites »). Les archives se
  consultent dans un panneau : restaurer ou supprimer définitivement.
- **Coup de pouce pour la carte du jour** (F-18b) : chaque tâche cochée aujourd'hui ajoute 10 % de chance
  (50 % max.) que la carte du jour monte d'un cran de rareté. Seules comptent les tâches cochées avant le
  tirage ; l'en-tête de l'onglet affiche la chance acquise et prévient quand la carte est déjà tirée.
- Les tâches font partie de l'export / import (§10.7).
- Historique : la v0.4.0 proposait des objectifs « tâches » (valeur calculée depuis la liste). Ils sont
  retirés ; la migration v6 → v7 (et l'import d'une sauvegarde v0.4.0) les convertit en objectifs « Nombre »
  classiques en enregistrant le compte de chaque jour comme saisie.

### 5.5 Calendrier et vue d'ensemble

#### F-12 — Calendrier mensuel

- Sélecteur : « Toutes les habitudes » ou une habitude précise.
- Une habitude : chaque jour est coloré selon son statut (réussi / écart / neutre / non renseigné / futur).
  En mode Nombre/Durée, la valeur est affichée en petit.
- Toutes les habitudes : chaque jour affiche des pastilles de couleur (une par habitude planifiée)
  ou un remplissage proportionnel au taux de réussite du jour.
- Tap sur un jour → détail et modification des entrées de ce jour.

#### F-13 — Sélection de période

Périodes prédéfinies : **Semaine**, **Mois**, **Trimestre**, **Année**, **Depuis le début**, et
**Personnalisée** (sélecteur de dates). Navigation vers la période précédente / suivante.

#### F-14 — Vue d'ensemble d'une période

Pour la période choisie :

- **Carte de chaleur** (style « contributions ») : une case par jour, intensité = taux de réussite
  du jour toutes habitudes confondues, ou statut pour une habitude.
- **Indicateurs** par habitude :
  - taux de réussite (%),
  - nombre de jours réussis / écarts / non renseignés,
  - série en cours et meilleure série,
  - total et moyenne (Nombre / Durée) sur la période choisie — ex. « 42 h de sport », « 1 250 pages », « 38 repas végétariens », « 12 repas avec viande »,
  - économies réalisées (si coût renseigné) — ex. « 312 € économisés, 2 080 cigarettes non fumées »,
  - comparaison avec la période précédente (↑ / ↓ en %).
- **Graphiques** : évolution de la valeur (courbe ou barres par jour / semaine / mois selon la longueur de la période).
- **Analyse des écarts** : répartition des déclencheurs, jours de la semaine les plus difficiles.

#### F-15 — Partage d'une vue

Génération d'une image (carte de chaleur + chiffres clés) partageable via la feuille de partage Android.
Aucune donnée n'est envoyée sans action explicite de l'utilisateur.

### 5.6 Badges — F-16 à F-18

- **F-16** — Écran collection : grille des badges, débloqués en couleur, verrouillés en silhouette.
  Filtres : tous / débloqués / en cours / par habitude.
- **F-17** — Progression visible : chaque badge non débloqué affiche une barre de progression et le
  texte de la condition (« 12 / 30 jours »). Tri par « plus proche du déblocage ».
- **F-18** — Déblocage : animation plein écran, illustration, date d'obtention ; possibilité de partager.

Le détail du système de badges est en §7.

#### F-18b — Cartes à collectionner

- **Une carte par jour, quoi qu'il arrive.** Elle tombe dès que toutes les habitudes du jour sont renseignées ;
  si la journée reste incomplète, la carte de la veille est attribuée à la prochaine ouverture, avec le bilan final
  (non renseigné = non tenu). Les habitudes « N fois par semaine » non réalisées aujourd'hui ne bloquent pas ;
  les habitudes en mode passif sont comptées tenues. Une seule carte par jour (identifiant `day-AAAA-MM-JJ`).
- **Rareté = taux de réussite du jour** : 100 % → légendaire, au moins 50 % → rare, sinon commune.
  Puis, avec une chance de 10 % par tâche « À faire » cochée ce jour-là avant le tirage (50 % max., F-11b),
  la carte monte d'un cran (commune → rare, rare → légendaire). Tirage fixé une fois pour toutes à l'attribution.
- **Générée en direct** depuis Wikipédia (fr) au moment de la récompense (`CardGenerator`, 3 à 4 requêtes HTTPS) :
  1. thème tiré au prorata de son nombre de sujets (`assets/cards/themes.json` : titres d'articles seulement),
     puis 12 sujets pas encore obtenus ; thème épuisé → articles liés à l'un de ses sujets (paquet sans fin) ;
  2. une requête groupée : introduction, description, image principale libre, identifiant Wikidata et
     consultations sur 30 jours ; la rareté choisit la tranche de popularité (légendaire : le sixième le plus
     consulté, rare : jusqu'à la moitié, commune : la seconde moitié) ;
  3. licence et auteur de l'image vérifiés sur Wikimedia Commons (licences libres uniquement) ;
  4. téléchargement de la vignette, réduite à 640 px et gardée dans le stockage privé (consultable hors ligne).
- Thèmes : espace, planète, nature, corps humain, sciences, grands personnages, **personnalités d'aujourd'hui**,
  **pop culture**, **histoire** (événements et périodes), art et monuments, **transports** (≈ 300 sujets).
- Hors connexion : la carte est gagnée (rareté fixée) mais reste « à tirer » ; nouvel essai au retour dans
  l'application ou d'un appui sur la tuile.
- Révélation : le dos s'agite pendant le tirage en direct, puis la carte se retourne ; confettis pour les rares et
  légendaires. Fiche : image, accroche, introduction, popularité, « Lire sur Wikipédia », crédits (auteur et
  licence de l'image, texte CC BY-SA 4.0). Collection dans l'onglet Récompenses › Cartes, filtre par thème.
- Version de débogage : Paramètres › Débogage › « Tirer une carte » (commune / rare / légendaire) et « Oublier mes cartes ».

#### F-18c — Échange et don de cartes

**Échanger une carte contre une carte**, ou **en offrir une**, avec une personne à côté de soi, par **QR codes
croisés** : chacun scanne l'écran de l'autre. Aucun réseau, aucun compte, aucun serveur ni Google Play Services ;
seule la caméra est demandée (permission `CAMERA`, au moment du premier scan). La proximité physique est garantie
par le geste lui-même.

- **Entrée** : bouton « Échanger ou offrir une carte » dans l'onglet Récompenses › Cartes (dès qu'on a au moins une
  carte tirée). Trois choix : « Proposer un échange » ou « Offrir une carte » (A), « Scanner un code » (B).
- **Déroulé en 3 scans** (le même pour un échange et pour un don) :
  1. A choisit la carte qu'il propose, ou qu'il offre → son écran affiche le QR **offre**.
  2. B scanne l'offre et voit la carte de A :
     - échange : il choisit sa carte en retour, ou « Ne rien donner en retour » (il la demande en cadeau) ;
     - don : il n'a rien à choisir, « Accepter le cadeau ».
     Son écran affiche le QR **acceptation**.
  3. A scanne l'acceptation et voit ce qu'il reçoit : la carte de B (« Échanger »), ou rien (« Donner » ; l'écran
     rappelle que c'est un don). **A donne sa carte et reçoit celle de B s'il y en a une** ; son écran affiche le
     QR **confirmation**.
  4. B scanne la confirmation : **B reçoit la carte de A et donne la sienne s'il en a proposé une**.
- **Lors d'un échange, personne ne donne sa carte avant d'avoir reçu celle de l'autre.** Abandon avant l'étape 3 :
  rien ne change. Abandon entre 3 et 4 : B garde sa carte. A garde le QR de confirmation affiché tant qu'il ne l'a
  pas fermé ; en quittant, il est prévenu que, sans ce scan, l'autre ne recevra pas sa carte.
- **Don volontaire** : que A l'ait proposé (« Offrir une carte ») ou que B demande une carte sans rien donner en
  retour (A peut refuser), A perd sa carte sans contrepartie ; c'est voulu et clairement affiché. Même pour un don,
  la carte quitte A avant d'arriver chez B : un même QR scanné par plusieurs personnes ne crée pas de copies.
- **Règles** :
  - seules les cartes tirées se donnent (pas les cartes « à tirer ») ;
  - pas de doublon : on ne peut pas recevoir une carte qu'on possède déjà (même identifiant Wikidata ou
    même titre). B est prévenu au scan de l'offre ; A au scan de l'acceptation, et B peut alors choisir une
    autre carte ;
  - rareté libre : on peut échanger une commune contre une légendaire, la carte garde sa rareté d'origine ;
  - chaque échange a un identifiant de session aléatoire : un QR d'un autre échange (ou rejoué) est refusé.
- **Contenu des QR** : `BULLET-TRADE:` suivi d'un JSON compact en Base64 (URL), versionné (`v`) :
  type (`offer` / `accept` / `confirm`), session, indicateur de don (`g`), et pour chaque carte uniquement
  **identifiant Wikidata, titre, rareté et thème** (≈ 150 octets, QR petit et facile à lire d'un écran à l'autre).
  Pas de carte de B dans l'acceptation et la confirmation : rien en retour. **Aucune donnée du journal** : ni date,
  ni taux de réussite de la journée qui a fait gagner la carte.
- **Carte reçue** : nouvel identifiant `trade-<uuid>`, origine « Obtenue par échange », datée du jour de
  l'échange. Son contenu (introduction, image, crédits) est récupéré sur Wikipédia à partir de son titre, comme
  un tirage ; hors connexion, elle reste « à tirer » jusqu'au retour en ligne.
- **Carte donnée** : elle quitte la collection, mais sa ligne est gardée comme trace (statut `TRADED`, image
  effacée). Une carte du jour donnée n'est donc jamais réattribuée, et la trace suit l'export / import.
- Pas d'anti-triche (impossible sans tiers de confiance) : l'application est bienveillante.

#### F-18d — Widget d'écran d'accueil

- Format 2 × 2 : uniquement le logotype, un anneau d'avancement « 3/5 » et « objectifs tenus aujourd'hui »
  (comptés comme sur l'écran « Aujourd'hui »).
- Discret : aucun nom d'habitude ni détail, l'application pouvant être verrouillée (empreinte).
- Un appui ouvre l'application (et son écran de verrouillage s'il est activé).
- Mis à jour à chaque saisie tant que l'application tourne, et toutes les 30 minutes par le système
  (changement de jour).

### 5.7 Découvrir — fiches et aide

- **F-19** — Catalogue navigable par catégorie (Santé, Alimentation, Bien-être, Esprit, Argent, Écrans).
- **F-20** — Fiche d'une habitude (voir structure en §8) accessible depuis le catalogue et depuis
  l'habitude suivie.
- **F-21** — Page « Besoin d'aide ? » : numéros et sites des services d'aide, accessible depuis toutes les
  fiches d'addiction, depuis l'écran post-écart et depuis les paramètres. Appel en un tap (`ACTION_DIAL`).
- **F-22** _(V2)_ — Bouton « SOS envie » : respiration guidée (cohérence cardiaque 5 min), minuteur
  « l'envie passe en quelques minutes », rappel de la motivation, distraction proposée.

### 5.8 Rappels — F-23

- Rappels par habitude : heure(s) et jours de la semaine.
- Rappel global optionnel du soir : « Comment s'est passée ta journée ? » uniquement s'il reste des
  habitudes non renseignées.
- Actions directes dans la notification pour les habitudes Succès/Échec (« Fait », « Tenu »).
- Respect du mode Ne pas déranger ; aucun rappel si la permission est refusée (message explicatif dans les paramètres).

### 5.9 Paramètres — F-24

- Profil : prénom (facultatif, pour personnaliser les messages), devise.
- **Heure de début de journée** (par défaut 04:00) : une saisie à 1 h du matin compte pour la veille.
- Premier jour de la semaine (lundi par défaut).
- Comportement des jours non renseignés pour les habitudes « Arrêter » (voir RG-04).
- Thème : clair / sombre / système ; couleurs dynamiques Material You on/off.
- Rappels globaux.
- **Export** des données (fichier JSON via le sélecteur de fichiers Android) et **import** (avec aperçu
  et confirmation, remplace ou fusionne).
- Supprimer toutes les données.
- À propos, mentions légales, avertissement médical, licences open source.

---

## 6. Règles de gestion

| Id | Règle |
|---|---|
| **RG-01** | Une habitude a au plus **une entrée par jour**. |
| **RG-02** | Le **jour logique** d'une saisie est calculé avec l'heure de début de journée (F-24) dans le fuseau horaire local de l'appareil. Les dates sont stockées en `LocalDate` (sans heure). |
| **RG-03** | **Statut d'un jour** pour une habitude planifiée ce jour-là :<br>• `ARRÊTER` + Succès/Échec : réussi si « Tenu », écart si « Craqué ».<br>• `ARRÊTER` + Nombre : réussi si valeur = 0, écart sinon.<br>• `LIMITER` : réussi si valeur ≤ seuil, écart sinon.<br>• `COMMENCER` + Succès/Échec : réussi si « Fait ».<br>• `COMMENCER` + Nombre/Durée : réussi si valeur ≥ seuil.<br>• Sans entrée : « non renseigné » (voir RG-04). |
| **RG-04** | Pour `COMMENCER`, un jour passé non renseigné est considéré comme **non réussi** dans les statistiques mais affiché en gris (pas en rouge). Pour `ARRÊTER` / `LIMITER`, un paramètre permet de choisir : _(a)_ non renseigné = non renseigné (défaut), _(b)_ « mode passif » : un jour passé non renseigné est considéré comme réussi (l'utilisateur ne note que ses écarts). |
| **RG-05** | Fréquence **« certains jours »** : les jours non sélectionnés sont **neutres** (ne cassent pas la série, ne comptent pas dans le taux). Une entrée saisie un jour neutre est conservée et compte dans les totaux. |
| **RG-06** | Fréquence **« N fois par semaine »** : l'évaluation se fait par semaine (selon le premier jour de semaine choisi). Une semaine est réussie si le nombre de jours réussis ≥ N. La série est exprimée en **semaines**. La semaine en cours n'est jamais comptée comme ratée tant qu'elle n'est pas terminée. |
| **RG-07** | **Série en cours** : nombre de périodes réussies consécutives se terminant aujourd'hui, ou hier si aujourd'hui n'est pas encore renseigné (la série n'est pas « cassée » avant la fin de la journée). Les jours neutres et les jours de pause sont ignorés. |
| **RG-08** | **Versionnement de l'objectif** : chaque modification de seuil ou de fréquence crée une nouvelle version d'objectif valable à partir du jour de la modification. Chaque jour est évalué avec la version en vigueur ce jour-là. |
| **RG-09** | **Taux de réussite** d'une période = jours (ou semaines) réussis / jours (ou semaines) évalués, en excluant jours neutres, pauses, jours futurs et jours antérieurs à la date de début. |
| **RG-10** | **Économies** (Arrêter / Limiter, si coût et consommation de référence renseignés) = Σ sur les jours évalués de (consommation de référence − consommation réelle) × coût unitaire, avec un minimum de 0 par jour. En mode Succès/Échec, un jour réussi vaut une consommation de 0, un écart vaut la consommation de référence. |
| **RG-11** | Un badge débloqué est **définitif**, même si les entrées qui l'ont déclenché sont ensuite modifiées ou supprimées. |
| **RG-12** | _(V2)_ **Jours joker / pause** : l'utilisateur peut marquer un jour ou une plage comme « pause » (maladie, vacances) ; ces jours sont neutres. Limite : 4 jours de pause par tranche de 30 jours et par habitude, pour garder la valeur des séries. |
| **RG-13** | Aucune saisie possible pour une date future ou antérieure à la date de début de l'habitude. |
| **RG-14** | Les montants sont affichés dans la devise choisie, sans conversion. |

---

## 7. Badges

### 7.1 Principes

- Les badges sont **définis dans le code** (catalogue versionné), pas créés par l'utilisateur.
- Un badge peut être **global** (toutes habitudes) ou **par habitude** (débloqué séparément pour chaque habitude suivie).
- Un badge peut avoir des **niveaux** (bronze → argent → or → platine) ; chaque niveau est un palier.
- Chaque badge expose une fonction de **progression** `courant / cible` utilisée pour la barre de progression (F-17).
- Les badges valorisent aussi la **persévérance après un écart** pour rester bienveillants.

### 7.2 Catalogue initial

| Badge | Portée | Condition / paliers |
|---|---|---|
| **Premier pas** | Global | Première entrée saisie |
| **Série** | Par habitude | Série de 3 / 7 / 21 / 30 / 66 / 100 / 365 jours (ou 4 / 12 / 26 / 52 semaines en hebdo) |
| **Mois parfait** | Par habitude | 100 % de réussite sur un mois civil complet |
| **Rebond** | Par habitude | Reconstruire une série d'au moins 3 jours après un écart — 1 / 5 / 20 fois |
| **Assidu·e du journal** | Global | Renseigner toutes ses habitudes 7 / 30 / 100 jours (consécutifs ou non) |
| **Plume** | Global | Écrire 10 / 50 / 200 notes |
| **Économe** | Par habitude | Économiser 50 / 200 / 1 000 / 5 000 € |
| **Cumul** | Par habitude (Nombre/Durée, Commencer) | Atteindre 10 / 50 / 100 h (durée) ou un total d'unités (ex. 1 000 pages) |
| **Jongleur·se** | Global | Suivre 3 / 5 / 8 habitudes actives en même temps pendant 7 jours |
| **Curieux·se** | Global | Lire 5 / 15 fiches du catalogue |
| **Trimestre solide** | Par habitude | ≥ 80 % de réussite sur un trimestre civil |
| **Anniversaire** | Par habitude | 1 an depuis la date de début, toujours active |
| **Thématiques** | Par habitude | Badges spécifiques : « Poumons libres » (30 jours sans tabac), « Dry month » (mois sans alcool), « Veggie » (30 jours d'affilée dans l'objectif « Manger végétarien »), « Bibliophile » (12 livres terminés — nécessite un compteur de livres, V2)… |

### 7.3 Moteur de badges

- Évaluation **après chaque modification d'entrée ou d'habitude** et une fois par jour (WorkManager)
  pour les badges liés au temps (anniversaire, fin de mois).
- Implémentation : chaque badge est une implémentation de `BadgeRule` qui reçoit un instantané
  des données (habitudes, objectifs, entrées, compteurs) et retourne `BadgeProgress(current, target, unlockedLevels)`.
- Les déblocages nouveaux sont persistés dans `badge_unlock` puis notifiés à l'UI (événement unique → animation).
- Le moteur est **pur** (sans dépendance Android) et entièrement testé en unitaire.

---

## 8. Contenus éditoriaux

### 8.1 Structure d'une fiche

1. Illustration d'en-tête
2. **Pourquoi** : bénéfices (santé, argent, bien-être), chiffres clés sourcés
3. **Comment s'y prendre** : 5 à 10 conseils concrets
4. **Gérer les envies / la motivation** : techniques (pour les addictions : retarder, respirer, remplacer, éviter les déclencheurs)
5. **Chronologie des bénéfices** _(V2, tabac/alcool)_ : ex. « après 20 min, 8 h, 48 h, 1 mois, 1 an… »
6. **Ressources** : services d'aide, sites officiels
7. **Sources** et date de dernière mise à jour

### 8.2 Ressources d'aide (France)

À **vérifier avant publication** :

| Service | Contact |
|---|---|
| Tabac Info Service | 39 89 — tabac-info-service.fr |
| Alcool Info Service | 0 980 980 930 — alcool-info-service.fr |
| Drogues Info Service | 0 800 23 13 13 — drogues-info-service.fr |
| Joueurs Info Service | 09 74 75 13 13 — joueurs-info-service.fr |
| Urgences | 15 / 112 |

### 8.3 Règles éditoriales

- Ton positif, tutoiement (à valider), écriture inclusive légère (point médian limité aux badges et messages courts).
- Sources institutionnelles privilégiées (Santé publique France, OMS, HAS, ANSES pour l'alimentation).
- Avertissement visible : _« Cette application ne remplace pas un avis médical. En cas de dépendance, parlez-en à un professionnel de santé. »_
- Contenus stockés en local (assets) et localisables ; mise à jour via mise à jour de l'application.

### 8.4 Direction artistique

- Style d'illustration unifié : vectoriel, formes arrondies, palette chaleureuse, personnages inclusifs.
- Illustrations en **VectorDrawable** (ou SVG converti) pour la légèreté et le mode sombre.
- Animations de célébration et de badges en **Lottie** (fichiers JSON légers).
- Origine des illustrations : création dédiée ou banque sous licence compatible usage commercial (licence à tracer dans `docs/credits.md`).
- Badges : un visuel par badge et variante par niveau (contour bronze/argent/or/platine).

---

## 9. Exigences non fonctionnelles

| Domaine | Exigence |
|---|---|
| **Plateformes** | Android 8.0 (API 26) minimum ; cible la dernière API (37). Téléphones, portrait prioritaire ; mise en page adaptative pour pliables/tablettes en V2. |
| **Hors ligne** | Toutes les fonctions disponibles sans réseau (y compris l'échange de cartes, F-18c), sauf le tirage des cartes à collectionner (différé au retour de la connexion). Permission `INTERNET` utilisée uniquement pour Wikipédia / Wikimedia Commons, en HTTPS (trafic en clair interdit, hôtes limités à `wikipedia.org` et `wikimedia.org`). |
| **Performance** | Démarrage à froid < 1,5 s sur un appareil milieu de gamme ; saisie d'une entrée reflétée à l'écran < 100 ms ; calcul d'une vue « Année » sur 10 habitudes < 300 ms. |
| **Volume** | Supporter 50 habitudes et 10 ans d'historique sans dégradation perceptible. |
| **Confidentialité / RGPD** | Données stockées uniquement sur l'appareil. Aucun traceur ni analytics tiers. Seules requêtes sortantes : titres d'articles demandés à Wikimedia pour les cartes (aucune donnée du journal, User-Agent générique) ; Wikimedia voit l'adresse IP, comme pour toute consultation de Wikipédia. Export et suppression totale disponibles (droits d'accès et d'effacement). Politique de confidentialité publiée pour le Play Store (section « Sécurité des données » : aucune donnée collectée). |
| **Sauvegarde** | Sauvegarde cloud Google **désactivée** (aucun envoi à un tiers). Transfert direct entre appareils autorisé sur Android 12+ ; sinon, export chiffré par mot de passe. |
| **Accessibilité** | Contrastes WCAG AA, tailles de police système respectées, `contentDescription` sur toutes les icônes, statuts jamais signalés **uniquement** par la couleur (icône ou motif en complément), cibles tactiles ≥ 48 dp, compatible TalkBack. |
| **Internationalisation** | Toutes les chaînes en ressources ; français par défaut, anglais en V2 ; formats de date / nombres / devise localisés. |
| **Qualité** | Couverture de tests ≥ 80 % sur les couches domaine et données. Aucune alerte lint bloquante. |
| **Taille** | APK / AAB < 20 Mo. |

---

## 10. Spécifications techniques

### 10.1 Environnement de développement

Fourni par le `Dockerfile` du dépôt :

- JDK 21 (Temurin), Android SDK plateforme `android-37.0`, build-tools 37.0.0, image `linux/amd64`.
- **Pas d'émulateur** dans le conteneur (pas de KVM) : les tests instrumentés s'exécutent sur un émulateur
  ou un téléphone de l'hôte via `adb connect host.docker.internal:5555`. En conséquence, les tests d'UI
  sont privilégiés sous **Robolectric** (exécutables dans le conteneur) — voir §12.

### 10.2 Stack

| Besoin | Choix | Justification |
|---|---|---|
| Langage | **Kotlin 2.x** | Standard Android |
| Build | **Gradle (Kotlin DSL)** + catalogue de versions `libs.versions.toml` + convention plugins (`build-logic`) | Maintenabilité multi-modules |
| UI | **Jetpack Compose** + **Material 3** (couleurs dynamiques Material You) | UI déclarative, animations faciles |
| Navigation | **Navigation Compose** (routes typées, `@Serializable`) | Officiel, type-safe |
| Architecture | **MVVM / flux unidirectionnel** : `ViewModel` exposant un `StateFlow<UiState>`, événements via méthodes | Recommandations Android |
| Injection | **Hilt** | Intégration ViewModel / WorkManager |
| Asynchronisme | **Coroutines + Flow** | |
| Base de données | **Room** (KSP) | Requêtes réactives, migrations testables |
| Préférences | **DataStore (Preferences)** | Paramètres utilisateur |
| Dates | **kotlinx-datetime** (ou `java.time`, disponible dès API 26) | `LocalDate` pour les jours logiques |
| Sérialisation | **kotlinx.serialization** | Export/import JSON, contenus du catalogue |
| Tâches de fond | **WorkManager** | Rappels quotidiens, évaluation des badges temporels |
| Notifications | `NotificationCompat` + canaux | Actions directes dans la notification |
| Graphiques | **Vico** (Compose) ; carte de chaleur et calendrier en **Canvas Compose** maison | Contrôle total du rendu |
| Animations | **Lottie Compose** | Célébrations, badges |
| Images | VectorDrawable ; **Coil** si besoin d'images bitmap | |
| Qualité de code | **ktlint** (ou Spotless) + **detekt** + Android Lint | |
| Tests | JUnit 4, **Truth**, **Turbine**, **MockK** (avec parcimonie, préférer des fakes), **Robolectric**, Compose UI Test, **Roborazzi** (captures d'écran) | Tests exécutables sans émulateur |

Versions précises à figer dans `libs.versions.toml` lors de l'initialisation du projet.

### 10.3 Configuration Android

- `applicationId` : à définir avec le nom final (ex. `fr.<auteur>.<nom>`).
- `minSdk = 26`, `targetSdk = 37`, `compileSdk = 37`.
- Permissions : `POST_NOTIFICATIONS` (API 33+), `RECEIVE_BOOT_COMPLETED` (replanifier les rappels), `CAMERA`
  (scan des QR d'échange et de don de cartes, F-18c, demandée au premier scan ; caméra facultative pour installer l'application).
  Pas de `SCHEDULE_EXACT_ALARM` : les rappels tolèrent quelques minutes de décalage.
- R8 activé en release (minification + shrink resources).
- Signature de release via variables d'environnement / fichier hors dépôt.

### 10.4 Architecture en modules

```
app/                      Point d'entrée, Application Hilt, NavHost, thème
build-logic/              Convention plugins Gradle
core/
  model/                  Modèles métier purs (Kotlin/JVM, sans Android)
  domain/                 Cas d'usage, calcul des statuts/séries/stats, moteur de badges (Kotlin/JVM)
  database/               Room : entités, DAO, migrations
  data/                   Repositories (implémentations), mapping entités ↔ modèles
  datastore/              Préférences utilisateur
  content/                Catalogue d'habitudes, fiches, définitions de badges (assets JSON + parsing)
  designsystem/           Thème, composants Compose réutilisables, icônes, illustrations
  notifications/          Canaux, rappels, workers
  testing/                Fakes, données de test, règles JUnit partagées
feature/
  onboarding/
  today/
  habit/                  Création, édition, détail d'une habitude
  calendar/               Calendrier et vue d'ensemble (période, statistiques)
  badges/
  discover/               Catalogue, fiches, aide
  settings/               Paramètres, export/import
```

Règles de dépendance : `feature:*` → `core:domain`, `core:designsystem`, `core:model` ;
`core:domain` → `core:model` uniquement (via interfaces de repository) ; `core:data` implémente ces interfaces.
Les modules `feature` ne dépendent jamais entre eux (navigation via routes déclarées dans `app`).

> Option de démarrage : commencer avec `app` + `core:model` + `core:domain` + `core:data` et extraire
> les modules `feature` dès que l'écran correspondant dépasse un prototype.

### 10.5 Couche domaine (cœur métier)

Composants clés, tous en Kotlin pur et testés unitairement :

- `DayStatusEvaluator` — applique RG-03 à RG-05 et RG-08 pour un jour et une habitude.
- `PeriodEvaluator` — produit la séquence des statuts (jours ou semaines selon RG-06) sur une période.
- `StreakCalculator` — séries en cours et meilleure série (RG-07).
- `StatsCalculator` — taux de réussite, totaux, moyennes, économies (RG-09, RG-10), comparaison à la période précédente.
- `BadgeEngine` + implémentations de `BadgeRule` (§7.3).
- `LogicalDateProvider` — jour logique courant selon l'heure de début de journée et l'horloge injectée (`Clock`), indispensable pour des tests déterministes.

Les calculs sont faits **en mémoire** à partir des entrées chargées pour la période (volume faible :
365 jours × 50 habitudes ≈ 18 000 lignes max par an). Si un profilage montre un besoin, mettre en cache
les séries par habitude (invalidation à chaque écriture).

### 10.6 Contenus embarqués

- `app/src/main/assets/catalog/<locale>/catalog.json` : un seul fichier par langue, avec les catégories,
  les modèles d'habitudes (`templates`, fiche incluse dans `article`), les numéros d'aide (`help`),
  les métadonnées des badges (`badges`) et les messages d'encouragement (`encouragements`).
  La logique des badges reste en Kotlin, reliée par identifiant stable.
- Chaque contenu a un identifiant stable (`habit.smoking`, `badge.streak`) : ne jamais renommer un identifiant publié.
- `assets/cards/themes.json` : sujets des cartes à collectionner (F-18b), uniquement des titres d'articles par thème.
  Le contenu est récupéré en direct. `tools/cards/check_themes.py` vérifie les titres (introuvables, homonymies,
  sans image libre) et peut en ajouter (`--add thème "Titre"`).

### 10.7 Export / import

- Format JSON versionné : `{ "schemaVersion": 1, "exportedAt": ..., "habits": [...], "goals": [...], "entries": [...], "triggers": [...], "reminders": [...], "badgeUnlocks": [...], "contentRead": [...], "collectibleCards": [...], "settings": {...} }`.
  Les cartes sont exportées sans leurs images, retéléchargées depuis Wikimedia au besoin.
- Écriture / lecture via le **Storage Access Framework** (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) : aucune permission de stockage.
- Import : validation du schéma, aperçu (nombre d'habitudes / entrées), choix _remplacer_ ou _fusionner_ (fusion par identifiant UUID, la donnée la plus récente gagne).
- **Chiffrement par mot de passe** (par défaut, export en clair seulement sur choix explicite) : `BackupCrypto`,
  clé AES-256 dérivée par PBKDF2-HMAC-SHA256 (210 000 itérations, sel aléatoire de 16 octets), chiffrement
  authentifié AES-GCM (IV 12 octets, tag 128 bits). Enveloppe JSON :
  `{ "format": "bullet-encrypted", "version": 1, "kdf", "iterations", "salt", "iv", "data" }`.
  À l'import, un fichier chiffré est détecté et le mot de passe demandé ; un mauvais mot de passe ou un fichier
  altéré est rejeté (tag GCM). Le mot de passe n'est jamais stocké ; il est irrécupérable.

### 10.8 Rappels

- Un `PeriodicWorkRequest` n'étant pas précis à l'heure, les rappels utilisent `OneTimeWorkRequest`
  replanifié chaque jour avec un délai calculé jusqu'à la prochaine occurrence (ou `AlarmManager.setAndAllowWhileIdle` inexact).
- Replanification au démarrage de l'appareil, au changement de fuseau horaire et à la modification d'un rappel.
- Les actions de notification (« Fait », « Tenu ») passent par un `BroadcastReceiver` qui écrit l'entrée via le repository.

### 10.9 Sécurité

- Base Room non chiffrée en V1 (données en stockage privé de l'application, chiffrement de l'appareil) ;
  évaluer **SQLCipher** en V2 si verrouillage biométrique ajouté.
- **Verrouillage optionnel** (Paramètres › Confidentialité) par `BiometricPrompt` système (Android 10+) :
  empreinte / visage avec repli sur le code de l'appareil. Verrouillée au lancement et après 30 s en arrière-plan ;
  activer comme désactiver exige une authentification. Tant qu'elle est verrouillée, aucun écran du journal
  n'est composé. Réglage propre à l'appareil, non exporté.
- Verrou actif : miniature masquée dans les applications récentes (`setRecentsScreenshotEnabled(false)`, Android 13+).
- `android:allowBackup="true"` mais sauvegarde cloud exclue : `dataExtractionRules` (Android 12+) n'autorise que le transfert entre appareils ; `fullBackupContent` (Android ≤ 11) exclut tout.

### 10.10 Intégration continue (recommandée)

Sur chaque push / PR : `./gradlew spotlessCheck detekt lint testDebugUnitTest verifyRoborazziDebug assembleRelease`.
Publication interne sur Play Console (piste de test interne) au tag `v*`.

---

## 11. Modèle de données

### 11.1 Schéma Room

**`habit`**

| Colonne | Type | Remarque |
|---|---|---|
| `id` | TEXT (UUID) PK | UUID pour faciliter export/fusion |
| `template_id` | TEXT NULL | identifiant du modèle de catalogue d'origine |
| `name` | TEXT | |
| `direction` | TEXT | `QUIT` \| `LIMIT` \| `START` |
| `tracking_mode` | TEXT | `BINARY` \| `QUANTITY` \| `DURATION` |
| `unit` | TEXT NULL | |
| `icon` | TEXT | clé d'icône |
| `color` | INTEGER | index de palette |
| `start_date` | TEXT (ISO date) | |
| `unit_cost_cents` | INTEGER NULL | |
| `baseline_per_day` | REAL NULL | consommation de référence |
| `motivation` | TEXT NULL | |
| `passive_mode` | INTEGER (bool) | RG-04 option (b) |
| `sort_order` | INTEGER | |
| `archived_at` | TEXT NULL | |
| `created_at` / `updated_at` | INTEGER (epoch ms) | |

**`habit_goal`** (versions d'objectif — RG-08)

| Colonne | Type | Remarque |
|---|---|---|
| `id` | TEXT PK | |
| `habit_id` | TEXT FK → habit (CASCADE) | |
| `valid_from` | TEXT (ISO date) | index (`habit_id`, `valid_from`) unique |
| `frequency` | TEXT | `DAILY` \| `TIMES_PER_WEEK` \| `DAYS_OF_WEEK` |
| `times_per_week` | INTEGER NULL | |
| `days_of_week_mask` | INTEGER NULL | bit 0 = lundi |
| `threshold` | REAL NULL | max (LIMIT) ou min (START) |

**`entry`**

| Colonne | Type | Remarque |
|---|---|---|
| `id` | TEXT PK | |
| `habit_id` | TEXT FK → habit (CASCADE) | |
| `date` | TEXT (ISO date) | index unique (`habit_id`, `date`) — RG-01 |
| `binary_value` | INTEGER NULL | 1 = fait / tenu, 0 = non fait / craqué |
| `quantity` | REAL NULL | quantité ou minutes |
| `is_pause` | INTEGER (bool) | V2, RG-12 |
| `note` | TEXT NULL | |
| `mood` | INTEGER NULL | 1–5 |
| `trigger_id` | TEXT NULL FK → trigger | |
| `created_at` / `updated_at` | INTEGER | |

**`trigger`** : `id`, `label`, `is_default`, `sort_order`.

**`reminder`** : `id`, `habit_id` (NULL = rappel global du soir), `time` (HH:mm), `days_of_week_mask`, `enabled`.

**`badge_unlock`** : `id`, `badge_id`, `habit_id` NULL, `level`, `unlocked_at` — index unique (`badge_id`, `habit_id`, `level`).

**`content_read`** : `article_id` PK, `first_read_at` (badge « Curieux·se »).

Le statut d'un jour n'est **pas stocké** : il est recalculé (source de vérité unique = entrées + objectifs).

### 11.2 Préférences (DataStore)

`onboarding_done`, `first_name`, `currency`, `day_start_time`, `first_day_of_week`, `theme`,
`dynamic_color`, `evening_reminder_enabled`, `evening_reminder_time`.

### 11.3 Migrations

- `exportSchema = true`, schémas JSON versionnés dans `core/database/schemas/`.
- Chaque migration est couverte par un test `MigrationTestHelper`.
- Jamais de `fallbackToDestructiveMigration` en release.

---

## 12. Stratégie de tests

| Niveau | Outils | Périmètre | Exécution |
|---|---|---|---|
| Unitaires domaine | JUnit, Truth | Règles RG-xx, séries, stats, économies, moteur de badges — cas limites : changement d'heure, années bissextiles, changement d'objectif en cours de période, semaine incomplète | Conteneur |
| ViewModels | JUnit, Turbine, fakes de repositories, `TestDispatcher` | États exposés, événements | Conteneur |
| Données | Room in-memory + Robolectric | DAO, contraintes d'unicité, migrations, export/import aller-retour | Conteneur |
| UI | Compose UI Test + Robolectric | Parcours clés : onboarding, saisie, création d'habitude | Conteneur |
| Captures d'écran | Roborazzi | Composants du design system, écrans clairs/sombres, grandes polices | Conteneur |
| Instrumentés | AndroidX Test | Notifications, workers, comportement réel sur appareil | Appareil/émulateur hôte via adb |
| Manuels | Checklist | TalkBack, rotation, mode Ne pas déranger, mise à jour depuis la version précédente | Appareil |

Chaque règle de gestion `RG-xx` et chaque condition de badge doit avoir au moins un test nommé
explicitement (ex. `RG07_streakNotBrokenBeforeEndOfDay`).

---

## 13. Questions ouvertes

1. **Nom définitif** de l'application et `applicationId`.
2. **Tutoiement ou vouvoiement** dans les textes ?
3. **Mode passif** (RG-04 b) par défaut pour les habitudes « Arrêter » ? Il réduit l'effort de saisie mais peut surestimer la réussite.
4. **Monétisation** : gratuite, dons, ou fonctions premium (thèmes, badges supplémentaires) ? Impacte la V1 si un SDK de paiement est requis.
5. **Illustrations** : budget pour un·e illustrateur·rice ou banque d'illustrations libre ?
6. **Contenus santé** : relecture par un·e professionnel·le de santé avant publication ?
7. **Jours joker** (RG-12) : les intégrer dès la V1 ? Demande fréquente sur ce type d'application.
8. **Saisie rétroactive** illimitée (F-09) ou limitée (ex. 7 jours) pour préserver la valeur des séries ?
9. **Synchronisation** multi-appareils : nécessaire un jour ? Si oui, prévoir dès maintenant les UUID (fait) et un horodatage de modification (fait).

---

## 14. État de l'implémentation

V1 implémentée le 24/11/2026. Écarts et choix par rapport aux sections précédentes :

| Sujet | Spécification | Implémentation |
|---|---|---|
| Modules (§10.4) | découpage `core:*` / `feature:*` | option de démarrage : `core:domain` (Kotlin pur) + `app` ; extraction des modules à faire quand les écrans grossiront |
| Réordonner (F-06) | glisser-déposer | mode « Réorganiser » avec flèches haut / bas |
| Graphiques (§10.2) | Vico | Canvas Compose maison (histogramme, carte de chaleur, barres) |
| Animations / illustrations (§8.4) | Lottie, illustrations dédiées | confettis et médailles en Compose, illustrations à base d'emojis et de formes ; à remplacer par une direction artistique dédiée |
| Fiches (§10.6) | Markdown | JSON structuré (sections, listes, chronologie) dans `catalog.json` |
| Rappel du soir (§11.2) | table `reminder` (habit_id NULL) | préférences DataStore ; les rappels par habitude sont dans `reminder` |
| Saisie rapide « Arrêter » en quantité | — | bouton « 0 ? » pour noter une journée sans consommation en un geste |
| Qualité (§10.10) | ktlint, detekt, CI | Android Lint seulement ; ktlint / detekt / CI restent à ajouter |
| Questions ouvertes (§13) | — | tutoiement retenu ; mode passif désactivé par défaut ; saisie rétroactive illimitée ; nom « Bullet » (anciennement « Sélène ») |

Non fait (V2) : SOS envie, widget, jours de pause (le domaine les gère déjà : `Entry.isPause`), verrouillage
biométrique, anglais, défis thématiques, synchronisation, Health Connect.
