# NTHCore — Plugin SMP premium pour Paper 26.2

NTHCore regroupe l'économie, la boutique, la vente, le marché de commandes, l'hôtel des ventes, la modération, l'authentification, les homes, les récompenses, les quêtes, le profil et les outils staff dans un seul plugin modulaire, avec une identité graphique commune inspirée des interfaces premium modernes (bleu foncé, cyan, violet, or).

- **Plateforme** : Paper 26.2 (Minecraft Java 26.2), Java 25
- **Stockage** : SQLite par défaut, MySQL/MariaDB pris en charge
- **Permissions** : LuckPerms (permissions Bukkit standard)
- **Version** : 1.0.0
- **JAR** : [`dist/NTHCore-1.0.0.jar`](dist/NTHCore-1.0.0.jar)

---

## 1. Installation

1. Installe **Paper 26.2** et **Java 25**.
2. Copie `NTHCore-1.0.0.jar` dans le dossier `plugins/` du serveur.
3. Démarre le serveur une première fois : les 10 fichiers de configuration sont générés dans `plugins/NTHCore/`.
4. Configure `config.yml`, `shop.yml`, etc., puis `/nthcore reload`.
5. Donne les permissions adaptées à tes grades (voir `permissions.yml` et la section 8).

Aucune dépendance obligatoire. LuckPerms est recommandé pour gérer les grades ; Vault n'est pas nécessaire puisque NTHCore fournit sa propre économie interne.

### Base de données

Par défaut, SQLite est créé dans `plugins/NTHCore/nthcore.db` (mode WAL). Pour MySQL/MariaDB :

```yaml
database:
  type: MYSQL
  mysql:
    host: 127.0.0.1
    port: 3306
    database: nthcore
    user: nthcore
    password: "motdepasse"
    ssl: false
```

Le schéma est créé automatiquement au démarrage (tables `accounts`, `homes`, `sanctions`, `orders`, `ah`, `daily`, `calendar`, `quest_progress`, `settings`, etc.). Sauvegarde la base avant toute mise à jour importante.

### Compilation

```bash
mvn clean package
# → target/NTHCore-1.0.0.jar
```

Le build cible Java 25, l'API `io.papermc.paper:paper-api:26.2.build.135-stable`, et embarque les drivers SQLite/MariaDB ainsi que BCrypt.

---

## 2. Architecture

```
com.nthcore
├── NTHCore.java              point d'entrée, services du noyau
├── command/                  /nthcore
├── core/                     Module, Configs/Conf, Msg, Text, Items, Fx,
│                             ChatInput, Prefs, Players, bridges Shop/Order
├── gui/                      Gui, GuiManager, PaginatedGui
├── storage/                  Database JDBC + DAOs + schéma
├── model/                    Account, Home, Sanction, MarketOrder, Listing…
├── economy/                  soldes, banque, /pay, /baltop, XP, taxes
├── shop/                     catalogue shop.yml + achat
├── sell/                     vente rapide et vente automatique
├── orders/                   marché de commandes d'achat
├── auction/                  hôtel des ventes
├── moderation/               sanctions, IP, mute, freeze, staffchat
├── auth/                     comptes crack (/register, /login)
├── homes/                    homes, spawn, tpa, back, rtp, /rtpqueue
├── rewards/                  /daily, calendrier de l'Avent, menu
├── quests/                   quêtes quotidiennes et hebdomadaires
├── profile/                  profil, stats, classements, paramètres, titres, nick
├── kits/                     kits configurables
├── staff/                    /invsee, /ecsee et /vanish
├── duel/                     duels consentis avec arène et restauration
├── schematics/               /schem (Sponge v2/v3, collage par lots)
└── menu/                     menu central /menu
```

Chaque module implémente `com.nthcore.core.Module` (`enable`, `disable`, `reload`) et est activé/désactivé par `ModuleManager`. Les modules communiquent par les services du noyau et deux interfaces (`ShopBridge`, `OrderBridge`), jamais par des appels croisés fragiles.

Toutes les opérations sensibles (soldes, banque, achats, ventes, commandes, ventes AH) passent par un verrou et des écritures atomiques. Les soldes sont mis en cache mémoire et sauvegardés de façon asynchrone et groupée ; le thread serveur ne fait pas d'écriture SQL de solde.

---

## 3. Économie

| Commande | Description |
|---|---|
| `/balance [joueur]` | Interface de solde (espèces, banque, total, niveau) |
| `/pay <joueur> <montant>` | Paiement avec taxe, confirmation au-delà du seuil |
| `/baltop [nombre]` | Classement des plus riches (interface paginée) |
| `/bank` | Banque : dépôt, retrait, historique |
| `/deposit [montant]` | Dépôt (saisie dans le chat si aucun montant) |
| `/withdraw [montant]` | Retrait |

- Argent en **centimes** en interne, affichage français (`1 234,56 $`).
- Prix d'achat > prix de vente, taxes configurables (`economy.yml`, `shop.yml`, `config.yml`).
- Niveau/XP : courbe configurable (`levels.base-xp`, `levels.growth`).
- Aucun moyen de créer de l'argent en boucle : la taxe est prélevée, les ventes utilisent des prix par lot inférieurs à l'achat.

---

## 4. Boutique, vente, commandes, hôtel des ventes

### `/shop` — 9 catégories

Blocs, Minéraux, Agriculture, Nourriture, Butin de mobs, Nether, End, **PvP**, Divers. Chaque objet affiche icône, nom, prix d'achat, prix de vente, quantité du lot et description. Les lots s'achètent par 1×, 2×, 4× ou 8×, avec vérification du solde **et** de la place avant débit, puis confirmation au-delà du seuil. La catégorie PvP applique les prix demandés (totem 500 $, cristaux 16× 500 $, obsidienne 16× 200 $, pommes dorées 16× 300 $, pomme enchantée 1 000 $, perles 16× 150 $, ancre 300 $, glowstone 16× 100 $, fioles d'XP 16× 150 $, TNT 16× 300 $, bouclier 500 $), tous modifiables dans `shop.yml`.

### `/sell`, `/sell all`, `/sell hand`

Le joueur dépose ses objets dans les 45 slots du menu. **La fermeture de l'inventaire vend automatiquement tout le contenu**, confirmé ou non : aucun objet n'est perdu. Les objets non vendables sont rendus, les commandes `/orders` plus avantageuses sont remplies en priorité, puis le reste part à la boutique. Traitement idempotent (pas de double vente), shift-clics verrouillés.

### `/orders`

Marché de commandes d'achat entre joueurs : création (objet, quantité, prix unitaire), **réservation immédiate** du montant, remplissage partiel, GUI paginé, recherche, tri par prix, annulation avec remboursement, historique. Le vendeur est payé immédiatement, une taxe configurable s'applique.

### `/ah`

Hôtel des ventes : mise en vente de l'objet en main (`/ah vendre <prix> [jours]`), durées configurables, taxe, recherche, tri, pagination, « Mes ventes » (annulation), historique, récupération des annonces expirées (à la connexion et toutes les 5 minutes). Les achats sont sérialisés et re-vérifiés en base : pas de double achat ni d'objet perdu.

---

## 5. Modération

`/ban`, `/tempban`, `/unban`, `/banip`, `/unbanip`, `/mute`, `/tempmute`, `/unmute`, `/kick`, `/freeze`, `/history`, `/staffchat`.

- Chaque sanction est enregistrée : cible, type, raison, **modérateur**, date, durée, IP, état actif.
- Bans appliqués dès la pré-connexion (UUID **et** IP), mutes appliqués au chat, freeze bloque déplacements et dégâts.
- Expiration automatique toutes les 60 secondes.
- IP masquée dans `/history` sauf permission `nthcore.mod.ipview`.
- Un joueur `nthcore.admin` ne peut pas être sanctionné par un modérateur qui ne l'est pas.

## 6. Authentification (comptes crack)

`/register <mdp> <confirmation>`, `/login <mdp>`, `/changepassword <ancien> <nouveau>`.

- Mots de passe hachés en **BCrypt** (coût configurable), jamais en clair ni dans les logs.
- Avant connexion : déplacement, chat, commandes, interactions, inventaire, dégâts et drops bloqués ; titre de rappel ; kick après le délai configuré.
- Sessions persistantes (`auth.session-hours`), verrouillage temporaire après tentatives (`max-attempts`, `lock-minutes`).
- **Limite assumée** : une authentification crack protège le compte contre l'usurpation du pseudo, pas contre le partage de mot de passe. Elle ne prouve pas l'identité réelle du joueur.

---

## 7. Homes, téléportations, récompenses, profil

### Homes et téléportations

`/home [nom]`, `/sethome [nom]`, `/delhome <nom>`, `/homes`, `/spawn`, `/setspawn`, `/tpa`, `/tpaccept`, `/tpdeny`, `/back`, `/rtp [monde]`.

- GUI premium : icône, nom, monde, coordonnées, détail avec téléportation et suppression confirmée.
- Limites par permission (`nthcore.homes.limit.5`, `.10`, `.20`, `nthcore.homes.unlimited`) configurables dans `homes.yml`.
- Délai de téléportation annulé au mouvement ou aux dégâts, cooldown, `/back` (historique), spawn persistant.
- `/rtp` cherche un sol sûr (blocs dangereux ignorés) dans un rayon configurable.

### Récompenses et progression

`/daily`, `/calendrier`, `/rewards`, `/quests`, `/level`.

- `/daily` : une récompense par période, série de connexions, bonus plafonné, compte à rebours, GUI.
- `/calendrier` : 24 cases, verrouillées avant leur date, une seule récupération par case, récompense spéciale le 24, effets et broadcast. Mode test : `/calendrier test <1-24|off>` (permission `nthcore.calendar.test`).
- `/quests` : quêtes quotidiennes et hebdomadaires (miner, tuer, récolter, PvP), progression persistante par période, récompenses argent + XP, GUI filtrable et temps restant.
- `/rewards` : menu central des récompenses.

### Profil et statistiques

`/profile`, `/stats`, `/playtime`, `/leaderboard [richesse|kills|temps|niveau]`, `/settings`, `/tags`, `/nick`.

Temps de jeu suivi et sauvegardé, stats PvP et minage, ratio K/D, classements paginés, paramètres (sons, notifications, barre d'action, titres), titres débloqués par permission, pseudo visuel persistant.

---

## 8. Kits, staff et menu

- `/kit [nom]` : kits configurables (starter, VIP, VIP+, PvP, staff), cooldown, permission, aperçu obligatoire avant récupération, refus si l'inventaire est plein (aucun objet perdu).
- `/invsee <joueur>`, `/ecsee <joueur>` : consultation en lecture seule rafraîchie en direct. Avec `nthcore.invsee.edit` / `nthcore.ecsee.edit`, un mode édition permet de modifier l'inventaire réel du joueur immédiatement (même thread serveur, donc sans duplication) ; la cible doit être en ligne et l'action est journalisée dans `plugins/NTHCore/staff-actions.log`. Si la cible est hors ligne, les objets en cours de déplacement sont rendus au staff.
- `/menu` : menu central configurable (`config.yml`, section `menu`) avec cadre animé, accès à la boutique, homes, hôtel des ventes, commandes, profil, quêtes, récompenses, calendrier, paramètres, kits, classements et titres.

---

## 9. Vanish, file RTP, duels et schématiques

### Vanish

`/vanish` (alias `/v`) bascule l'invisibilité du staff : le joueur disparaît des autres joueurs, les mobs l'ignorent et il ne peut plus être frappé par un joueur qui n'a pas `nthcore.vanish.see`. `/vanish <joueur>` (permission `nthcore.vanish.other`) cible un autre joueur. L'état est en mémoire et repart à zéro au redémarrage ; les permissions sont `nthcore.vanish` et `nthcore.vanish.see`.

### File d'attente RTP

`/rtpqueue` (alias `/rtpqueu`, `/rtpq`) place le joueur dans une file : une seule téléportation aléatoire est traitée à la fois, toutes les `rtp-queue.interval-ticks` ticks (40 par défaut), pour éviter de générer plusieurs chunks d'un coup. `/rtpqueue leave` quitte la file, `/rtpqueue status` affiche la position. Taille maximale et activation dans `homes.yml` (`rtp-queue.max-size`, `rtp-queue.enabled`). La commande réutilise les contrôles, le cooldown et les messages de `/rtp`.

### Duels

| Commande | Description |
|---|---|
| `/duel <joueur>` | Envoie une demande de duel (60 s pour répondre) |
| `/duel accept [joueur]` | Accepte la demande |
| `/duel deny [joueur]` | Refuse la demande |
| `/duel leave` | Abandonne le duel en cours (forfait) |
| `/duel info` | État de l'arène et des duels |
| `/duel setarena <1\|2>` | Enregistre un point d'arène à ta position (admin) |

L'arène se configure avec `/duel setarena 1` puis `/duel setarena 2` ; les coordonnées sont sauvegardées dans `config.yml` (`duel.arena`). Au démarrage du duel, les deux joueurs sont téléportés, soignés et nourris, avec un compte à rebours de 3 s. **Aucun inventaire n'est vidé** : un instantané est conservé et restauré après la mort, avec suppression des drops (`keepInventory`), puis retour à la position d'avant le duel. Les commandes de téléportation, boutique, vente, AH, commandes et kits sont bloquées pendant le combat (`duel.block-commands`). Les duels sont consentis et sans mise : aucune perte d'objets.

### Schématiques

Au démarrage, NTHCore crée `plugins/NTHCore/schematics/`. Dépose des fichiers **Sponge `.schem`** (WorldEdit v2 ou v3, NBT gzip) dans ce dossier, puis :

| Commande | Description |
|---|---|
| `/schem list` | Liste les schématiques disponibles |
| `/schem paste <nom> [-a]` | Colle la schématique à l'emplacement du joueur (min corner à ses pieds) |
| `/schem pos1` / `/schem pos2` | Définit les deux coins d'une zone |
| `/schem save <nom>` | Sauvegarde la zone au format Sponge v2 |
| `/schem delete <nom>` | Supprime une schématique (admin) |

Par défaut les blocs d'air sont ignorés pour préserver le terrain ; `-a` les colle aussi. Le collage est découpé en lots de `schematics.blocks-per-tick` blocs (4 000 par défaut), limité à `schematics.max-blocks` (500 000) et les fichiers à 64 Mo. Les permissions sont `nthcore.schem.paste`, `nthcore.schem.save` et `nthcore.schem.admin`.

---

## 10. Permissions

Toutes les permissions sont déclarées dans `plugin.yml` et documentées par grade dans `permissions.yml`. Le plugin vérifie toujours `player.hasPermission(...)`, jamais le nom d'un grade.

Exemples : `nthcore.admin`, `nthcore.reload`, `nthcore.shop.use`, `nthcore.sell.use`, `nthcore.orders.create`, `nthcore.ah.sell`, `nthcore.mod.ban`, `nthcore.mod.ipview`, `nthcore.homes.use`, `nthcore.homes.limit.10`, `nthcore.kit.vip`, `nthcore.invsee.edit`, `nthcore.calendar.test`, `nthcore.nick`.

---

## 11. Fichiers de configuration

| Fichier | Contenu |
|---|---|
| `config.yml` | Base de données, performance, `orders`, `ah`, `duel`, `schematics`, `auth`, `moderation`, `profile`, `menu` |
| `messages.yml` | Tous les textes français (318 clés), préfixe et placeholders |
| `economy.yml` | Solde initial, taxes `/pay`, banque, courbe d'XP, bonus de série |
| `shop.yml` | Catégories, objets, prix d'achat/vente, seuils et taxes |
| `rewards.yml` | Récompense quotidienne et menu des récompenses |
| `calendar.yml` | Calendrier de l'Avent (24 jours) et mode test |
| `quests.yml` | Quêtes quotidiennes et hebdomadaires |
| `kits.yml` | Kits, cooldowns, permissions, contenu |
| `homes.yml` | Limites de homes, délais, TPA, `/back`, `/rtp`, file `rtp-queue`, spawn |
| `permissions.yml` | Référence des grades et permissions pour LuckPerms |

Tout est rechargeable avec `/nthcore reload` (les interfaces ouvertes sont fermées proprement).

---

## 12. Sécurité et performances

- Transactions économiques atomiques, soldes en cache avec sauvegarde asynchrone groupée.
- Vérification systématique des permissions côté serveur et des inventaires avant retrait/don.
- Achats, ventes, commandes et annonces AH protégés contre les doubles clics et les doubles transactions.
- Fermeture du menu de vente = vente automatique, jamais de perte d'objets ; erreurs SQL gérées et journalisées.
- Toutes les requêtes SQL sont préparées ; un seul écrivain protégé par verrou (SQLite) ; index sur les colonnes de recherche.
- BCrypt pour les mots de passe, IP masquées, journal staff séparé.
- Aucune commande factice : les 57 commandes déclarées sont enregistrées par un module.

---

## 13. Tests effectués

- `mvn clean package` : compilation Java 25 et JAR de 13 Mo (drivers + BCrypt inclus).
- Démarrage réel sur **Paper 26.2 build 135** avec le JAR final : 16 modules activés, base SQLite créée (16 tables), 10 fichiers YAML générés, dossier `schematics/` créé, `/nthcore reload` en moins de 100 ms, commandes exécutées en console, arrêt propre, aucune exception.
- Vérification statique : toutes les clés de messages utilisées sont présentes, matériaux YAML validés contre les matériaux de l'API 26.2, 57 commandes déclarées toutes enregistrées.
- Schématiques : lecture d'une fixture Sponge v2 générée indépendamment (dimensions, palette, varints), lecture d'une fixture v3, aller-retour écriture/lecture v2 validé sans serveur.

**Non testé en conditions réelles** : les parcours GUI complets (clics, dépôts, achats), le collage/sauvegarde `/schem` en jeu, les duels et vanish avec un vrai client, ainsi que MySQL n'ont pas été exercés faute de client Minecraft et de serveur MySQL dans l'environnement de build. Un test en jeu reste recommandé avant ouverture au public, en particulier pour `/sell` (vente à la fermeture), `/invsee` en mode édition, `/duel` et `/schem paste`.

---

## 14. Limites connues

- L'authentification crack ne remplace pas une authentification Mojang : un mot de passe partagé reste partagé.
- Le freeze est un état mémoire : il est perdu au redémarrage (les sanctions, elles, sont persistantes).
- `/invsee` et `/ecsee` en édition modifient l'inventaire réel du joueur immédiatement (même thread serveur, donc sans duplication) : ne pas éditer un joueur qui manipule son inventaire au même moment.
- Les annonces AH expirées d'un vendeur hors ligne lui sont rendues à sa prochaine connexion.
- Le vanish est un état mémoire : il n'est pas conservé après un redémarrage.
- Les schématiques WorldEdit v2 et v3 sont lues ; l'écriture se fait en v2. Les blocs inconnus d'une version plus récente sont ignorés au collage.
- Un duel interrompu par un crash serveur ne peut pas restaurer les instantanés (ils sont en mémoire) ; les inventaires ne sont toutefois jamais vidés au départ, donc aucun objet n'est perdu.
