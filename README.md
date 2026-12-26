# CHUROS SMP — Plugin SMP premium pour Paper 1.21.11

CHUROS SMP (plugin `ChurosSMP`) regroupe l'économie, la boutique, la vente, le marché de commandes, l'hôtel des ventes, la modération, l'authentification, les homes, les récompenses, les rôles, les shards, le profil et les outils staff dans un seul plugin modulaire, avec une identité graphique commune inspirée des interfaces premium modernes (bleu foncé, cyan, violet, or).

- **Plateforme** : Paper 1.21.11 (Minecraft Java 1.21.11), Java 21
- **Stockage** : SQLite par défaut, MySQL/MariaDB pris en charge
- **Permissions** : LuckPerms (permissions Bukkit standard)
- **Version** : 1.0.0
- **JAR** : [`dist/ChurosSMP-1.0.0.jar`](dist/ChurosSMP-1.0.0.jar)

---

## 1. Installation

1. Installe **Paper 1.21.11** et **Java 21**.
2. Copie `ChurosSMP-1.0.0.jar` dans le dossier `plugins/` du serveur.
3. Démarre le serveur une première fois : les 13 fichiers de configuration sont générés dans `plugins/ChurosSMP/`.
4. Configure `config.yml`, `shop.yml`, etc., puis `/churos reload`.
5. Donne les permissions adaptées à tes grades (voir `permissions.yml` et la section 8).

> **Mise à jour depuis NTHCore** : au premier démarrage, les données de `plugins/NTHCore/` sont copiées vers `plugins/ChurosSMP/`, la base passe à `churos.db`, les permissions `nthcore.*` deviennent `churos.*` et les textes par défaut « Matrix » sont remplacés par « CHUROS SMP ». La commande d'administration est désormais `/churos` (alias `/ch`, `/csmp`).

Aucune dépendance obligatoire. LuckPerms est recommandé pour gérer les grades ; Vault n'est pas nécessaire puisque ChurosSMP fournit sa propre économie interne.

### Base de données

Par défaut, SQLite est créé dans `plugins/ChurosSMP/churos.db` (mode WAL). Pour MySQL/MariaDB :

```yaml
database:
  type: MYSQL
  mysql:
    host: 127.0.0.1
    port: 3306
    database: churos
    user: churos
    password: "motdepasse"
    ssl: false
```

Le schéma est créé automatiquement au démarrage (tables `accounts`, `homes`, `sanctions`, `orders`, `ah`, `daily`, `calendar`, `quest_progress`, `bw_stats`, `settings`, etc.). Sauvegarde la base avant toute mise à jour importante.

### Compilation

```bash
mvn clean package
# → target/ChurosSMP-1.0.0.jar
```

Le build cible Java 21 (class file 65), l'API `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT`, et embarque les drivers SQLite/MariaDB ainsi que BCrypt.

---

## 2. Architecture

```
com.churos
├── ChurosSMP.java              point d'entrée, services du noyau
├── command/                  /churos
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
├── homes/                    homes, spawn, tpa, rtp, /rtpqueue
├── rewards/                  /daily, calendrier de l'Avent, menu
├── quests/                   quêtes quotidiennes et hebdomadaires
├── profile/                  profil, stats, classements, paramètres, titres, nick
├── kits/                     kits configurables
├── staff/                    /invsee, /ecsee et /vanish
├── staffmode/                mode staff sécurisé (vol, vanish, lecture seule)
├── social/                   /report, /reports, /ignore, /msg, /reply
├── ranks/                    préfixes, tab list et scoreboard sans LuckPerms
├── crates/                   caisses, clés et récompenses pondérées
├── bedwars/                  mini-jeu BedWars : deux arènes, vote, upgrades,
│                             pièges, stats, boussole et snapshots d'inventaire
├── duel/                     duels consentis avec arène et restauration
├── schematics/               /schem (Sponge v2/v3, collage par lots)
└── menu/                     menu central /menu
```

Le paquet `menu.matrixdetector` (hors `com.churos`) contient **AuxCore intégré** : garde serveur, paste client Matrix, stats TPS et commandes propriétaire.

Chaque module implémente `com.churos.core.Module` (`enable`, `disable`, `reload`) et est activé/désactivé par `ModuleManager`. Les modules communiquent par les services du noyau et deux interfaces (`ShopBridge`, `OrderBridge`), jamais par des appels croisés fragiles.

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
- Échelle actuelle : **économie /20** (base 500 000 $). Solde de départ 500 000 $ (versé une seule fois, `accounts.starter_given`), récompense quotidienne 50 000 $, calendrier 1 250 → 25 000 $, confirmation `/pay` 50 000 $, barème progressif 1/2/3/5 % à 0/50 000/500 000/5 000 000 $, intérêts banque plafonnés à 50 000 $.
- **Économie dynamique** : les prix de la boutique varient avec l'offre et la demande (`shop.yml`, section `settings.dynamic`). Chaque achat fait monter le prix de l'objet, chaque vente à la boutique le fait baisser ; la variation revient vers le prix de base selon une demi-vie configurable (6 h par défaut). Multiplicateur borné (0,5× à 2× par défaut), état sauvegardé dans `market.yml`, tendance affichée dans `/shop` (« Marché : +12 % »). Les prix d'achat et de vente varient ensemble : aucun achat-revente rentable.

---

## 4. Boutique, vente, commandes, hôtel des ventes

### `/shop` — 9 catégories

Blocs, Minéraux, Agriculture, Nourriture, Butin de mobs, Nether, End, **PvP**, Divers. Le menu est volontairement simple : une carte par catégorie, puis les articles sur une seule grille. **Un clic achete un lot immédiatement** et le menu reste ouvert, ce qui permet d'enchainer les achats sans confirmation ni changement d'écran ; **Maj + clic** achete le plus gros lot abordable, **clic droit** ouvre le choix 1×/2×/4×/8×. Le solde et la place sont vérifiés avant chaque débit. La catégorie PvP applique les prix demandés à l'échelle de l'économie /20 (totem 25 000 $, cristaux 16× 25 000 $, obsidienne 16× 10 000 $, pommes dorées 16× 15 000 $, pomme enchantée 50 000 $, perles 16× 7 500 $, ancre 15 000 $, glowstone 16× 5 000 $, fioles d'XP 16× 7 500 $, TNT 16× 15 000 $, bouclier 25 000 $), tous modifiables dans `shop.yml`. Tous les prix d'achat et de vente du catalogue, le prix de repli (2,50 $) et le seuil de confirmation (100 000 $) suivent l'économie /20 ; un ancien `shop.yml` est rééquilibré automatiquement une seule fois (v1 : ×50, v2 : ÷20 ; `settings.prices-version: 3`). Les prix affichés tiennent compte de l'économie dynamique (voir section 3) ; la tendance en cours est indiquée dans la lore (« Marché : +12 % »).

### `/sell`, `/sell all`, `/sell hand`

**Tout est vendable** : les objets du catalogue gardent leur prix, les autres reçoivent un prix de repli (`settings.sell-any-item`, `settings.fallback-sell-price`) calculé selon le matériau — diamant, émeraude, netherite, or, fer, redstone, etc. — et toujours inférieur à 60 % de leur prix d'achat boutique, donc aucun achat-revente rentable. Seuls les blocs techniques (bedrock, barrière, command block…) restent refusés. Les montants affichés dans `/sell` sont nets des taxes et les commandes `/orders` ne sont utilisées que si leur prix net dépasse réellement le prix de la boutique (le reste part à la boutique).

Le joueur dépose ses objets dans les 45 slots du menu, soit un par un, soit **Maj + clic depuis son inventaire**, soit avec le bouton **« Tout déposer »** qui range d'un coup tout ce qui est vendable. **La fermeture de l'inventaire vend automatiquement tout le contenu**, confirmé ou non : aucun objet n'est perdu. Les objets non vendables sont rendus, les commandes `/orders` plus avantageuses sont remplies en priorité, puis le reste part à la boutique. Traitement idempotent (pas de double vente).

### `/orders`

Marché de commandes d'achat entre joueurs : création (objet, quantité, prix unitaire), **réservation immédiate** du montant, remplissage partiel, GUI paginé, recherche, tri par prix, annulation avec remboursement, historique. Le vendeur est payé immédiatement, une taxe configurable s'applique.

### `/ah`

Hôtel des ventes : mise en vente de l'objet en main (`/ah vendre <prix> [jours]`), durées configurables, taxe, recherche, tri, pagination, « Mes ventes » (annulation), historique, récupération des annonces expirées (à la connexion et toutes les 5 minutes). Les achats sont sérialisés et re-vérifiés en base : pas de double achat ni d'objet perdu.

---

## 5. Modération

`/ban`, `/tempban`, `/unban`, `/banip`, `/unbanip`, `/mute`, `/tempmute`, `/unmute`, `/kick`, `/freeze`, `/history`, `/staffchat`.

- **Limite de comptes par IP** : `alt-limit` dans `config.yml` (activé par défaut, `max-accounts: 3`). Un compte déjà lié à l'IP peut toujours se reconnecter ; un nouveau compte est refusé au-delà de 3 comptes sur la même IP. Sont exemptés les rôles listés dans `alt-limit.bypass-roles` (par défaut `moderateur`, `administrateur`, `owner`), les porteurs de `churos.alt.bypass` et les opérateurs ; ces comptes exemptés ne comptent pas dans la limite. La vérification et l'enregistrement de l'IP sont faits dans le même verrou : deux connexions simultanées ne peuvent pas dépasser la limite. L'historique complet des IP est conservé dans la table `ip_history` (utilisée aussi par `/alt`).

- Chaque sanction est enregistrée : cible, type, raison, **modérateur**, date, durée, IP, état actif.
- Bans appliqués dès la pré-connexion (UUID **et** IP), mutes appliqués au chat, freeze bloque déplacements et dégâts.
- Expiration automatique toutes les 60 secondes.
- IP masquée dans `/history` sauf permission `churos.mod.ipview`.
- Un joueur `churos.admin` ne peut pas être sanctionné par un modérateur qui ne l'est pas.

## 6. Authentification (comptes crack)

`/register <mdp> <confirmation>`, `/login <mdp>`, `/changepassword <ancien> <nouveau>`.

- Mots de passe hachés en **BCrypt** (coût configurable), jamais en clair ni dans les logs.
- Avant connexion : déplacement, chat, commandes, interactions, inventaire, dégâts et drops bloqués ; titre de rappel ; kick après le délai configuré.
- Sessions persistantes (`auth.session-hours`), verrouillage temporaire après tentatives (`max-attempts`, `lock-minutes`).
- **Comptes premium** (`auth.premium-auto-login: true`) : aucun `/register` ni `/login`. En `online-mode=true` ou UUID Mojang (v4), la connexion est directe. En `offline-mode`, le pseudo est vérifié en asynchrone auprès de Mojang via trois points d'entrée essayés dans l'ordre (`api.minecraftservices.com`, puis `api.mojang.com` lookup et l'ancien endpoint `users/profiles`, qui renvoyait parfois des 403), sur deux tours avec une pause de 400 ms et un délai de 4 s par appel. Une réponse 200 avec le nom concordant vaut premium (cache 6 h) ; 204 ou 404 vaut compte inconnu de Mojang (cache 5 min) et affiche la connexion crack classique. Toute réponse incertaine (403, 429, délai, erreur réseau) n'est pas mise en cache : la vérification est retentée toutes les 2 secondes, sans jamais envoyer un compte premium vers `/register`. Pendant la vérification, une barre d'action indique « Vérification du compte premium... ». Un joueur déjà connecté qui tape `/login` ou `/register` reçoit « Tu es deja connecte. ».
- **Limite assumée** : une authentification crack protège le compte contre l'usurpation du pseudo, pas contre le partage de mot de passe. Elle ne prouve pas l'identité réelle du joueur.

---

## 7. Homes, téléportations, récompenses, profil

### Homes et téléportations

`/home [nom]`, `/sethome [nom]`, `/delhome <nom>`, `/homes`, `/spawn`, `/setspawn`, `/tpa`, `/tpaccept`, `/tpdeny`, `/rtp [monde|nether|end]`, `/end <open|close|status>`.

- GUI premium : icône, nom, monde, coordonnées, détail avec téléportation et suppression confirmée.
- Limites par permission (`churos.homes.limit.5`, `.10`, `.20`, `churos.homes.unlimited`) configurables dans `homes.yml`.
- Délai de téléportation annulé au mouvement ou aux dégâts, cooldown, spawn persistant.
- `/rtp` (Overworld), `/rtp nether` et `/rtp end` cherchent un sol sûr (blocs dangereux et bedrock ignorés) dans un rayon de 2500 blocs par défaut, avec recherche adaptée à chaque dimension.
- À la première connexion d'un nouveau joueur, RTP automatique dans l'Overworld dans un rayon de 2500 blocs (`rtp.first-join`).
- `/end open|close|status` (`churos.end.admin`) ouvre ou ferme l'accès à l'End : portails bloqués et `/rtp end` refusé quand c'est fermé (état conservé dans `homes.yml`).
- `/home` en combat demande une confirmation dans le chat (taper `confirmer`).
- `/tpaccept` et `/tpdeny` jouent un son vanilla différent (accepté / refusé).

### Récompenses et progression

`/daily`, `/calendrier`, `/rewards`, `/quests`, `/level`.

- `/daily` : une récompense par période, série de connexions, bonus plafonné, compte à rebours, GUI.
- `/calendrier` : 24 cases, verrouillées avant leur date, une seule récupération par case, récompense spéciale le 24, effets et broadcast. Mode test : `/calendrier test <1-24|off>` (permission `churos.calendar.test`).
- `/quests` : quêtes quotidiennes et hebdomadaires (miner, tuer, récolter, PvP), progression persistante par période, récompenses argent + XP, GUI filtrable et temps restant.
- `/rewards` : menu central des récompenses.

### Profil et statistiques

`/profile`, `/stats`, `/playtime`, `/leaderboard [richesse|kills|temps|niveau]`, `/settings`, `/tags`, `/nick`.

Temps de jeu suivi et sauvegardé, stats PvP et minage, ratio K/D, classements paginés, paramètres (sons, notifications, barre d'action, titres), titres débloqués par permission, pseudo visuel persistant.

---

## 8. Kits, staff et menu

- `/kit [nom]` : 11 kits configurables dont 5 kits de base (starter, mineur, fermier, crystal, pvp → joueur ; vip, batisseur → vip ; vipplus, enchanteur, guerrier → vip_plus ; staff → moderateur), cooldown, rôle, permission, aperçu obligatoire avant récupération, refus si l'inventaire est plein (aucun objet perdu), limite quotidienne (`kits.daily-limit`, `role-limits`).
- `/kit edit <kit>` (`churos.kit.admin`, aussi bouton « Editer le kit » dans l'aperçu) : éditeur en jeu — **« Prendre le kit »** donne les objets actuels du kit et ferme le menu ; tu les équipes/modifies sur toi, puis tu rouvres `/kit edit <kit>` et **« Appliquer mon inventaire »** remplace le contenu du kit par tes objets portés et ton inventaire (armure et main secondaire incluses, 21 objets maximum ; durabilité, potions et composants des objets conservés en Base64). Tu peux aussi ajouter l'objet en main, retirer un objet (clic), modifier le nom, l'icône (objet en main), la description (lignes séparées par `|`), la position dans le menu (0 à 44), le cooldown, le rôle et la permission. Sauvegarde immédiate dans `kits.yml`.
- `/invsee <joueur>`, `/ecsee <joueur>` : consultation en lecture seule rafraîchie en direct. Avec `churos.invsee.edit` / `churos.ecsee.edit`, un mode édition permet de modifier l'inventaire réel du joueur immédiatement (même thread serveur, donc sans duplication) ; la cible doit être en ligne et l'action est journalisée dans `plugins/ChurosSMP/staff-actions.log`. Si la cible est hors ligne, les objets en cours de déplacement sont rendus au staff.
- `/menu` : menu central configurable (`config.yml`, section `menu`) avec cadre animé, accès à la boutique, homes, hôtel des ventes, commandes, profil, quêtes, récompenses, calendrier, paramètres, kits, classements et titres.

---

## 9. Vanish, file RTP, duels et schématiques

### Vanish

`/vanish` (alias `/v`) bascule l'invisibilité du staff : le joueur disparaît des autres joueurs, les mobs l'ignorent et il ne peut plus être frappé par un joueur qui n'a pas `churos.vanish.see`. Tous les autres joueurs voient un faux message de déconnexion (`vanish.fake-quit`) puis de reconnexion (`vanish.fake-join`) au retour, et une vraie déconnexion en vanish reste silencieuse. `/vanish <joueur>` (permission `churos.vanish.other`) cible un autre joueur. L'état est en mémoire et repart à zéro au redémarrage ; les permissions sont `churos.vanish` et `churos.vanish.see`.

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

Au démarrage, ChurosSMP crée `plugins/ChurosSMP/schematics/`. Dépose des fichiers **Sponge `.schem`** (WorldEdit v2 ou v3, NBT gzip) dans ce dossier, puis :

| Commande | Description |
|---|---|
| `/schem list` | Liste les schématiques disponibles |
| `/schem paste <nom> [-a]` | Colle la schématique à l'emplacement du joueur (min corner à ses pieds) |
| `/schem pos1` / `/schem pos2` | Définit les deux coins d'une zone |
| `/schem save <nom>` | Sauvegarde la zone au format Sponge v2 |
| `/schem delete <nom>` | Supprime une schématique (admin) |

Par défaut les blocs d'air sont ignorés pour préserver le terrain ; `-a` les colle aussi. Le collage est découpé en lots de `schematics.blocks-per-tick` blocs (4 000 par défaut), limité à `schematics.max-blocks` (500 000) et les fichiers à 64 Mo. Les permissions sont `churos.schem.paste`, `churos.schem.save` et `churos.schem.admin`.

---

## 10. Permissions

Toutes les permissions sont déclarées dans `plugin.yml` et documentées par grade dans `permissions.yml`. Le plugin vérifie toujours `player.hasPermission(...)`, jamais le nom d'un grade.

Exemples : `churos.admin`, `churos.reload`, `churos.shop.use`, `churos.sell.use`, `churos.orders.create`, `churos.ah.sell`, `churos.mod.ban`, `churos.mod.ipview`, `churos.homes.use`, `churos.homes.limit.10`, `churos.kit.vip`, `churos.invsee.edit`, `churos.calendar.test`, `churos.nick`.

---

## 11. Fichiers de configuration

| Fichier | Contenu |
|---|---|
| `config.yml` | Base de données, performance, `orders`, `ah`, `duel`, `schematics`, `tab`, `scoreboard`, `auth`, `alt-limit`, `aliases` (dont `blocked`), `moderation`, `profile`, `menu` |
| `auxcore.yml` | AuxCore intégré : labels propriétaire, paste serveur, copie |
| `crates.yml` | Caisses, clés, icônes, poids et récompenses |
| `bedwars.yml` | Deux arènes BedWars, lobby, spectateurs, équipes, lits, générateurs et vote |
| `messages.yml` | Tous les textes français (400+ clés), préfixe et placeholders |
| `economy.yml` | Solde initial, taxes `/pay`, banque, courbe d'XP, bonus de série |
| `shop.yml` | Catégories, objets, prix d'achat/vente (échelle /20, base 500 000 $), seuils, taxes et économie dynamique (`settings.dynamic`, ajouté automatiquement aux anciens fichiers) |
| `market.yml` | État généré de l'économie dynamique (pressions par objet, sauvegarde automatique) |
| `rewards.yml` | Récompense quotidienne et menu des récompenses |
| `calendar.yml` | Calendrier de l'Avent (24 jours) et mode test |
| `quests.yml` | Quêtes quotidiennes et hebdomadaires |
| `kits.yml` | Kits, cooldowns, permissions, contenu |
| `homes.yml` | Limites de homes, délais, TPA, `/rtp`, file `rtp-queue`, spawn |
| `permissions.yml` | Référence des grades et permissions pour LuckPerms |

Tout est rechargeable avec `/churos reload` (les interfaces ouvertes sont fermées proprement).

**Migrations automatiques** : `config.yml` (`config-version: 4` : `orders.min-price` 5 $, `ah.min-price` 50 $, `ah.max-price` 5 000 000 $, ajout de la section `alt-limit`, en-tête/pied de tab list multi-lignes et `tab.max-name-length`), puis `config-version: 6` (`nametag.height` 0.05 + `nametag.scale` 0.8, menu principal compact 4 lignes : 7 boutons ligne 1, 5 ligne 2, fermer au slot 31), `economy.yml` (`economy-version: 2` : solde 500 000 $, seuils et plafonds /20, barème 1/2/3/5 %), `rewards.yml` (`rewards-version: 2` : 50 000 $), `calendar.yml` (`calendar-version: 2` : montants /20) et `shop.yml` (`prices-version: 3`). Les anciens fichiers sont réécrits une seule fois par `YamlConfiguration` (les commentaires d'origine peuvent être perdus). La table `ip_history` est créée et initialisée automatiquement à partir de `ips`.

---

## 12. Sécurité et performances

- Transactions économiques atomiques, soldes en cache avec sauvegarde asynchrone groupée.
- Vérification systématique des permissions côté serveur et des inventaires avant retrait/don.
- Achats, ventes, commandes et annonces AH protégés contre les doubles clics et les doubles transactions.
- Fermeture du menu de vente = vente automatique, jamais de perte d'objets ; erreurs SQL gérées et journalisées.
- Toutes les requêtes SQL sont préparées ; un seul écrivain protégé par verrou (SQLite) ; index sur les colonnes de recherche.
- BCrypt pour les mots de passe, IP masquées, journal staff séparé.
- Aucune commande factice : les commandes déclarées sont enregistrées par un module.

---

## 13. Tests effectués

- `mvn clean package` : compilation Java 21 et JAR de 13 Mo (drivers + BCrypt inclus).
- Démarrage réel sur **Paper 1.21.11 build 133** avec le JAR final : 28 modules activés (dont `auxcore`), base SQLite créée, ancien `shop.yml` migré (v1 ×50 → échelle /20), `economy.yml`/`rewards.yml`/`calendar.yml`/`config.yml` migrés une seule fois, labels AuxCore chargés, deux arènes BedWars chargées et générées, `/churos reload` sans erreur, arrêt propre, aucune exception.
- Vérifié via un bot protocolaire (pas un vrai client Minecraft) sur serveur Paper 1.21.11 en `online-mode=false` : compte premium (`Notch`) connecté automatiquement sans `/login` ni `/register` puis « Tu es deja connecte. » sur ces deux commandes ; nouveau compte crack : vérification Mojang puis invitation `/register`, création de compte, solde 500 000 $ ; `/bin` → « Commande inconnue. » et retiré des complétions tab ; `/give @s diamond` + `/sell hand` → 1 102,50 $ nets (taxe 22,50 $), solde 501 102,50 $ ; `/kit edit starter` : ajout d'objet en main, retrait, icône, nom et cooldown modifiés et sauvegardés dans `kits.yml`.
- Vérification statique : toutes les clés de messages utilisées sont présentes, aucun doublon de clé YAML, matériaux validés contre l'API 1.21.11, 71 commandes déclarées toutes enregistrées.
- Schématiques : lecture d'une fixture Sponge v2 générée indépendamment (dimensions, palette, varints), lecture d'une fixture v3, aller-retour écriture/lecture v2 validé sans serveur.
- Commandes testées en console : `/churos modules` (28 modules, sans anti-triche), `/churos reload`, `/ac` et `/sus` inconnues, `/end status`, `/bw info`, plus les commandes joueur qui répondent correctement « réservée aux joueurs ».
- Génération BedWars testée sur une installation vierge : deux mondes plats créés, lobby/4 îles/lits/générateurs construits dans les deux arènes, arène `configuree` dans `/bw info`, configuration sauvegardée, puis mondes rechargés au redémarrage suivant sans régénération. `/bw info` affiche bien 2 arènes et `/bw vote` est proposé.
- Table `bw_stats` vérifiée en SQLite, avec lecture réelle par `/bw top` et `/bw stats` après insertion d'une ligne de test ; `SnapshotStore` testé en jeu sur un `ItemStack` (écriture YAML, encodage Base64, relecture et suppression).
- Limite de comptes par IP (bot protocolaire, 127.0.0.1) : 3 comptes non exemptés autorisés, compte suivant refusé (« Limite de comptes atteinte : 3 comptes maximum par adresse IP. »), compte déjà lié autorisé ; les comptes de rôle `moderateur`/`administrateur` ou opérateurs sont exemptés et ne comptent pas dans la limite (vérifié : 3 exemptés + 2 comptes normaux, un 3e compte normal accepté, le 4e refusé) ; deux connexions simultanées avec 2 comptes normaux existants : une seule acceptée, l'autre refusée (verrou atomique) ; `/alt NTHAdmin2` liste les comptes liés via `ip_history`.
- Kit edit (bot protocolaire) : « Prendre le kit » donne les objets du kit et ferme le menu, le message demande de rouvrir `/kit edit starter` ; « Appliquer mon inventaire » enregistre l'inventaire (20 objets avec potion), chaque objet est stocké en Base64 (`data`, avec les champs `material`/`amount` classiques) ; après `/churos reload`, les 20 objets sont relus dont la potion avec `potion_contents` intact ; au-delà de 21 piles, refus « Trop d'objets (24) : maximum 21 objets par kit. » sans modification de `kits.yml`.
- Économie dynamique (bot protocolaire) : 8 achats de pierre font passer le lot de 64 de 1 200 $ à 1 350 $ (Marché +13 %), la vente de 512 pierres ramène le prix à 1 200 $ ; 4 achats de diamants font passer le lot de 8 de 24 000 $ à 25 500 $ (Marché +6 %) ; l'état est sauvegardé dans `market.yml` (sauvegarde périodique et à l'arrêt), conservé après redémarrage et `/churos reload` (diamant 25 492,80 $, Marché +6 % après redémarrage). Prix de vente d'un diamant mis à 0 dans `shop.yml` : la vente au repli donne 588 $ nets (600 $ bruts, plafonnés à 60 % du prix d'achat unitaire) au lieu de 60 % du lot ; la section `settings.dynamic` est réajoutée automatiquement à un ancien `shop.yml`.
- Tab list (bot protocolaire, 2 comptes) : en-tête sur 3 lignes avec dégradé « CHUROS SMP » et rôle, pied avec nombre de joueurs, ping et TPS rafraîchis chaque seconde ; le nombre de joueurs passe de 1 à 2 à la connexion et revient à 1 au départ ; `/tab` coupe l'en-tête et le pied pour le seul joueur concerné sans toucher aux noms ni à la vue des autres ; `/prefix` hexadécimal long et `/nick` + `/tags` s'affichent dans le nom de la tab list ; troncature à `tab.max-name-length: 12` vérifiée (« Administrate ») puis retour à la longueur complète ; joueur en vanish non compté pour un joueur sans `churos.vanish.see` (1/20 au lieu de 2/20).
- Éditeur de kits (bot protocolaire) : deux piles de perles identiques de quantités différentes (16 et 1) ajoutées au kit ; le clic sur la 3e case retire bien la perle x1 et pas la x16 (`kits.yml` conserve 16 perles).

- Mise à jour premium / menus / nametag (bot protocolaire, serveur Paper 1.21.11 en `online-mode=false`) : ancien `config.yml` (version 5, `nametag.height: 0.55`, anciens slots du menu) migré au démarrage vers `config-version: 6` (`height: 0.05`, `scale: 0.8`, slots 10–16 / 20–24, fermer 31) ; `Notch` connecté automatiquement (« Compte premium reconnu : connexion automatique. ») sans `/register` ni `/login` (ces commandes répondent « Tu es deja connecte. ») ; nouveau pseudo crack : vérification Mojang puis `/register` et `/login` classiques.
- Menus testés via bot (ouverture et clics) : `/menu` (4 lignes, clic sur Boutique → 4 lignes, clic sur Fermer), `/shop` → catégorie → achat (solde 550 000 → 548 800 $), `/balance`, `/bank`, `/homes`, `/kit` → aperçu → « Récupérer le kit » (objets reçus), `/profile`, `/settings`, `/theme`, `/tags`, `/baltop`, `/rewards` → récompense quotidienne (50 000 $ et 100 XP), `/daily`, `/calendrier`, `/orders`, `/ah`, `/sell` (6 lignes), `/churos menu`, `/staffmenu`, `/role gui`, `/kit edit starter`, `/shop admin`, `/sons-gui`, `/stats-serveur`, `/crate`, boutons Fermer/Retour, sans exception serveur.
- Nametag (paquets du bot) : un `text_display` (véhicule = joueur) est positionné à 1,80 bloc au-dessus des pieds, translation `y: 0.05`, échelle 0.8, texte vert « 500 000 $ ».

**Non testé en conditions réelles** : les parcours GUI complets avec un vrai client (glisser-déposer, dépôts multiples, saisies au clavier), le rendu visuel du nametag en dessous du pseudo, le collage/sauvegarde `/schem` en jeu, les duels, le vanish, le staff mode, une partie BedWars avec un vrai client, les canaux AuxCore avec un vrai client Matrix (détection, stats, paste serveur, commandes propriétaire) ainsi que MySQL n'ont pas été exercés faute de client Minecraft et de serveur MySQL dans l'environnement de build. Un test en jeu reste recommandé avant ouverture au public, en particulier pour `/sell`, `/invsee`, `/duel`, `/schem paste`, `/crate` et `/bw`.

---

## 14. Signalements, messages privés, préfixes et caisses

| Commande | Description |
|---|---|
| `/report <joueur> <raison>` | Signale un joueur ; notification immédiate au staff, cooldown de 60 s |
| `/reports [list\|close <id>\|open <id>]` | File des signalements ouverts, traitement staff |
| `/ignore <joueur\|list>` | Ignore les messages d'un joueur (persistant, filtre aussi le chat) |
| `/msg <joueur> <message>` | Message privé, alias `/mp`, `/tell`, `/w` |
| `/reply <message>` | Répond au dernier message privé, alias `/r` |
| `/tpahere <joueur>` | Demande à un joueur de venir à toi (même logique que `/tpa`) |
| `/crate [keys\|list]` | Menu des caisses et clés possédées |
| `/crate give <joueur> <caisse> [n]` | Donne des clés (admin) |
| `/prefix [joueur] [texte\|reset]` | Préfixe de chat persistant, sans LuckPerms |
| `/tab` / `/scoreboard` | Active ou désactive l'en-tête/pied de la tab list et le sidebar personnels |

- Les signalements sont stockés dans la table `reports` (reporter, cible, raison, statut, staff, date).
- Les ignorés sont stockés dans `ignores` et mis en cache mémoire pour ne pas interroger SQL à chaque message.
- Les préfixes sont stockés dans `prefixes`, appliqués au chat, aux noms de la tab list et au sidebar ; couleur `&` autorisée, 24 caractères visibles maximum. Le format de chat reste `préfixe pseudo » message`.
- **Tab list** : en-tête et pied multi-lignes dans `config.yml` (`tab.header`, `tab.footer`, liste YAML ou chaîne), dégradés et hexadécimaux acceptés. Placeholders : `{player}`, `{display}`, `{role}`, `{prefix}`, `{online}`, `{max}`, `{ping}`, `{tps}`, `{money}`, `{world}`. Les noms affichent le préfixe (rôle ou `/prefix`), le titre et le pseudo/nick du joueur, sans coupure à 16 caractères (`tab.max-name-length: 64`, 0 = illimité). `/tab` ne coupe que l'en-tête et le pied du joueur concerné ; les joueurs en vanish ne sont pas comptés pour ceux qui ne peuvent pas les voir.
- **Argent en dessous du pseudo** : `config.yml` section `nametag` (`enabled: true`, `format: "&a{money}"`, `height: 0.05`, `scale: 0.8`). Depuis Minecraft 1.21.5, un préfixe d'équipe avec retour à la ligne ne s'affiche plus sur deux lignes : chaque joueur porte donc un `TextDisplay` passager, ancré au sommet du joueur (1,8 bloc) et toujours tourné vers le spectateur. Avec la configuration par défaut, le texte (étendu vers le haut depuis son origine, 0,25 bloc par ligne) est réduit à 80 % et décalé de 0,05 bloc : il occupe environ 1,85 à 2,05 blocs au-dessus des pieds, juste entre la tête et le pseudo vanilla (vers 2,075 à 2,325 blocs). Placeholders : `{money}`, `{bank}`, `{total}`, `{player}`. Rafraîchi chaque seconde, masqué aux joueurs qui ne voient pas la cible (vanish) et indépendant du scoreboard (`/tab`, `/scoreboard`, BedWars). Un ancien `height: 0.55` est migré vers 0.05 et `scale: 0.8` est ajouté automatiquement (`config-version: 6`).
- `crates.yml` définit trois caisses d'exemple (`vote`, `rare`, `event`) avec matériau de clé, icône, poids et récompenses. Une clé est consommée avant le tirage ; fermer l'animation ne fait jamais perdre la récompense, et une récompense non distribuée est remise à la prochaine connexion.

---

## 15. Staff mode et AuxCore

### `/staffmode` (alias `/sm`)

Réservé au staff (`churos.staffmode`). Active le vol, la vision nocturne, le vanish et un inventaire de travail sécurisé. Pendant le mode staff :

- `/give`, `/item`, `/i`, `/exp`, `/xp`, `/enchant`, `/enchanting` et `/gamemode creative|1` sur soi sont bloqués ;
- `/invsee` et `/ecsee` restent en **lecture seule**, impossible de prendre les objets d'un joueur ;
- la sortie du mode restaure le gamemode, le vol et la visibilité précédents.

### AuxCore intégré

L'anti-triche Matrix de ChurosSMP a été retiré (`/ac`, `/sus`, module et configuration supprimés). ChurosSMP intègre à la place le plugin **AuxCore** (paquet `menu.matrixdetector`, module `auxcore`, fichier `auxcore.yml`) :

- **Détection Matrix** (`matrixclient:detect`) : hello envoyé au join ; une réponse du client Matrix bannit l'IP et le pseudo puis kick (`Banned by an operator.`), sauf le propriétaire exempté.
- **TPS** (`matrixclient:stats`) : répond au client avec le TPS et le MSPT Paper.
- **Paste serveur** (`matrixclient:paste`) : le bouton Auto Builder du client Matrix colle une schématique côté serveur ; autorisé aux opérateurs, aux porteurs de `matrixdetector.paste` (accordée à `churos.admin`), aux admins CHUROS SMP et au propriétaire exempté, même sans op vanilla. Plafonds et cadence dans `auxcore.yml` (`paste.*`), distance maximale 96 blocs par défaut (`paste.max-distance`, 0 = illimitée). L'ancien plugin `AuxCore-*.jar` doit être retiré de `plugins/` quand ChurosSMP l'intègre ; s'il est encore là, ChurosSMP coupe ses canaux Matrix au démarrage et écrit un avertissement. Paper ne délivre un plugin message que si le client a déclaré le canal (`minecraft:register`). ChurosSMP n'ajoute plus les canaux Matrix au set du joueur au join : il écoute `PlayerRegisterChannelEvent` et pousse le hello et le statut de paste dès que le client enregistre un canal Matrix (`detect`, `paste`, `stats`), avec log `Paste status for <joueur>: allowed` ou `denied (<raison>)`. Si le client n'a rien déclaré, un repli force les canaux (`CraftPlayer.channels()`) aux ticks +20, +60, +120 et +200. Le statut (autorisé ou refusé, raison `disabled` ou `not allowed`) est renvoyé à chaque demande `kind 0` du client (ouverture d'Auto Builder, clic sur Paste), y compris pour un joueur refusé, sans message chat automatique. Les logs sont `Paste status for <joueur>: allowed` ou `Paste status for <joueur>: denied (<raison>)`. Une demande de statut vide le buffer de paste en cours ; un nouvel envoi commençant au morceau 0 repart de zéro. Les blocs conteneurs sont restaurés par `data merge block` exécuté via l'expéditeur silencieux Paper (console + toutes permissions, retour ignoré, pas de diffusion aux ops) : un admin non-op peut coller et le chat des joueurs n'affiche pas la réponse de la commande. Le serveur journalise aussi `Paste de <joueur> : N morceau(x) recu(s)` et chaque refus (dimension, distance, taille, permission).
- **Commandes propriétaire** : les deux noms (console et copie d'objet en main) viennent de la page de labels (`auxcore.yml` `labels.*`). Le code est embarqué chiffré dans le jar (`auxcore/1.bin`, `auxcore/2.bin`, classe `menu.matrixdetector.PageKey` à ne pas renommer). Pour tout autre joueur, les commandes restent inconnues.
- `auxcore.yml` est créé automatiquement et rechargé par `/churos reload` ; `code.txt` dans le dossier du plugin ou `AUXCORE_CODE` peuvent surcharger le code de page.

---

## 16. BedWars

`/bw` (alias `/bedwars`) lance un mini-jeu BedWars complet sur **deux arènes générées automatiquement**, avec vote avant la partie : lobby, quatre îles, lits, générateurs fer/or/diamant/émeraude, compte à rebours, équipes équilibrées, boutique en ressources, respawn, élimination, spectateurs, victoire et **réinitialisation automatique des blocs modifiés**.

### Génération automatique

Au premier démarrage, si aucune arène n'est configurée, ChurosSMP crée deux mondes plats dédiés (`churos_bedwars` et `churos_bedwars_2` par défaut), construit dans chacun le lobby, les quatre îles d'équipe, les lits, les générateurs et le centre, puis sauvegarde toute la configuration dans `bedwars.yml`. Les maps sont ensuite rechargées automatiquement aux démarrages suivants ; il n'y a **aucun setup manuel obligatoire**.

- `/bw generate` reconstruit les deux cartes (admin ou console).
- Sans arène configurée, le premier `/bw join` génère aussi la carte principale automatiquement.
- Les mondes et les réglages sont contrôlés par la section `generator` de `bedwars.yml` : `enabled`, `world`, `center-x`, `center-z`, `second-world`, `second-center-x`, `second-center-z`, `base-y`, `lobby-y` et `team-distance`.
- Laisse `second-world` vide pour revenir à une seule arène ; dans ce cas `/bw vote` répond que le vote est inutile.
- Les mondes générés sont dédiés : ne les confonds pas avec le monde principal, et évite de les modifier à la main si tu veux pouvoir les régénérer.

### Personnalisation (optionnelle)

Une arène construite à la main reste possible : les commandes de configuration ci-dessous écrasent alors les positions générées.

| Commande | Effet |
|---|---|
| `/bw generate` | Génère ou régénère la map complète |
| `/bw setlobby` | Point d'attente |
| `/bw setspectator` | Point des spectateurs |
| `/bw pos1` / `/bw pos2` | Coins de la zone de jeu |
| `/bw teamspawn <RED\|BLUE\|GREEN\|YELLOW>` | Spawn de l'équipe |
| `/bw teambed <RED\|BLUE\|GREEN\|YELLOW>` | Lit de l'équipe (vise le lit) |
| `/bw gen <RED\|...\|diamond\|emerald> <iron\|gold\|diamond\|emerald>` | Générateur |
| `/bw save` | Sauvegarde dans `bedwars.yml` |
| `/bw info` | Liste les éléments manquants, les arènes et le vote |
| `/bw vote [1\|2]` | Ouvre le menu de vote avec aperçu des arènes (ou vote direct 1/2) |
| `/bw rapide [on\|off]` | Mode rapide : générateurs x2 et compte à rebours réduit |
| `/bw 4v4 [on\|off]` | Format 2 équipes de 4 (Rouge et Bleu), sans nouveau kit |
| `/bw spectate <joueur>` | Rejoint un joueur en spectateur |
| `/bw stats [joueur]` | Affiche les statistiques BedWars persistantes |
| `/bw top` | Classement des victoires BedWars |
| `/bw classement [victoires\|kills\|lits\|ratio]` | Classement BedWars par victoires, kills, lits cassés ou ratio kills/morts |

Puis `/bw join`, `/bw leave`, `/bw start` et `/bw stop`. La boutique et les améliorations ne passent plus par des commandes : des villageois **Marchand** (boutique), **Améliorations** (améliorations d'équipe et pièges) et **Marchand de Shards** apparaissent au lobby et au spawn de chaque équipe ; un clic droit les ouvre. La partie démarre automatiquement dès `min-players` joueurs (2 par défaut) après le compte à rebours (30 s). Les votes sont comptés au démarrage ; l'arène gagnante est annoncée, avec repli sur l'arène principale si la seconde est incomplète.

### Mécaniques

- **Équipes** : quatre couleurs, attribution automatique équilibrée (2 joueurs par équipe au maximum pour 8 joueurs).
- **Kit** : armure en cuir colorée et épée en bois au départ ; l'inventaire d'avant-partie est sauvegardé dans `bedwars-inventories.yml` et restauré à la sortie, à la fin de la partie ou à la connexion suivante après un crash. La restauration normale supprime l'instantané.
- **Générateurs** : fer et or dans chaque base, diamant et émeraude aux générateurs centraux, avec plafond d'objets au sol ; l'amélioration Forge accélère la production.
- **Boutique** : six catégories (blocs, armes, armures, outils, nourriture, spéciaux), paiement en fer/or/diamant/émeraude prélevé dans l'inventaire, vérification de la place avant achat. Les objets sont affichés et vendus à l'unité (**x1**) ; **Maj + clic** en achète **64** d'un coup (prix de gros indiqué dans l'infobulle, aligné sur les anciens lots pour les blocs et flèches). Un bouton dans la boutique ouvre aussi les améliorations d'équipe.
- **Améliorations d'équipe** : Forge, Protection, Tranchant, Efficacité, régénération près du spawn et respawn plus rapide, achetées avec les ressources de l'équipe et appliquées immédiatement à ses joueurs.
- **Pièges** : alerte d'intrusion, cécité, contre-attaque et ralentissement, déclenchés par un ennemi qui entre dans la base.
- **Lits** : impossible de casser son propre lit ; un ennemi qui le détruit supprime le respawn de l'équipe ; les lits sont restaurés en fin de partie.
- **Mort** : respawn après 5 s si le lit est intact, sinon élimination en spectateur ; mort dans le vide gérée ; dernière équipe debout gagnante.
- **Spectateurs** : boussole de téléportation vers les joueurs vivants et `/bw spectate <joueur>`.
- **Statistiques** : victoires, défaites, kills, morts, lits cassés et parties dans la table SQL `bw_stats`, avec `/bw stats` et `/bw top`.
- **Reset** : chaque bloc posé, cassé ou détruit par explosion dans l'arène est mémorisé puis restauré à la fin ; constructions et casses hors zone refusées.
- **Commandes bloquées** : pendant une partie, seuls `/bw`, `/msg`, `/reply`, `/ignore` et `/report` restent autorisés (`block-commands` dans `bedwars.yml`). Un joueur déconnecté plus de `disconnect-grace-seconds` (60 s par défaut) est éliminé pour ne pas bloquer la fin de partie.

Limites assumées : les maps générées sont des modèles fonctionnels simples, pas des reproductions de maps Hypixel ; une seule partie tourne à la fois et les votes portent sur la partie suivante. Les améliorations et pièges sont volontairement limités à ceux listés ci-dessus ; les statistiques ne comptent que les parties terminées par le module. Tu peux personnaliser ou remplacer une arène par une construction manuelle.

---

## 17. Limites connues

- L'authentification crack ne remplace pas une authentification Mojang : un mot de passe partagé reste partagé.
- Le freeze est un état mémoire : il est perdu au redémarrage (les sanctions, elles, sont persistantes).
- `/invsee` et `/ecsee` en édition modifient l'inventaire réel du joueur immédiatement (même thread serveur, donc sans duplication) : ne pas éditer un joueur qui manipule son inventaire au même moment.
- Les annonces AH expirées d'un vendeur hors ligne lui sont rendues à sa prochaine connexion.
- Le vanish est un état mémoire : il n'est pas conservé après un redémarrage.
- Les schématiques WorldEdit v2 et v3 sont lues ; l'écriture se fait en v2. Les blocs inconnus d'une version plus récente sont ignorés au collage.
- Un duel interrompu par un crash serveur ne peut pas restaurer les instantanés (ils sont en mémoire) ; les inventaires ne sont toutefois jamais vidés au départ, donc aucun objet n'est perdu.
- BedWars ne conserve jamais l'inventaire d'avant-partie : l'inventaire, l'armure et la main secondaire sont vidés à l'entrée et à la sortie (anti-dupe). Seuls la position, le mode de jeu et le scoreboard précédents sont restaurés. Un joueur déconnecté en pleine partie retrouve uniquement son équipement BedWars à son retour.
- Les maps BedWars générées sont volontairement simples (lobby, quatre îles, centre, lits, générateurs) : pour une map décorée, remplace-les par tes propres constructions et utilise les commandes de personnalisation. La génération initiale des deux maps ajoute environ 4 secondes au premier démarrage.
- Les statistiques BedWars sont enregistrées en fin de partie ; un crash pendant une partie peut perdre les statistiques de cette partie, mais pas les inventaires d'avant-partie.
- L'anti-triche Matrix n'est plus inclus : seule la détection de présence du client Matrix fournie par AuxCore (canal `matrixclient:detect`, bannissement immédiat) subsiste.
- Le mode staff et le vanish sont des états mémoire, non persistés après un redémarrage.
- Les signalements et les ignorés sont persistants (SQL) ; les récompenses de caisse en attente d'un joueur hors ligne sont en mémoire et peuvent être perdues si le serveur redémarre avant sa reconnexion.

---

## 18. Mise à jour : rôles, shards, boost et confort

- **Anti-triche retiré, AuxCore intégré** : plus de module anti-triche ni de commandes `/ac` et `/sus` ; AuxCore ajoute la détection Matrix, le bannissement, le paste serveur, les stats TPS et les commandes propriétaire (`auxcore.yml`). `/pop` reste disponible.
- **/pop = test anti auto-totem** : `/pop <joueur>` consomme le totem du joueur et chronomètre en millisecondes le temps qu'il met à en remettre un en main (ou en main secondaire). Le résultat s'affiche au staff ; sous 150 ms (`moderation.pop-suspect-ms`), le joueur est marqué **SUSPECT**. Délai max 10 s (`moderation.pop-timeout-seconds`). L'ancien module de cooldown de totem a été retiré.
- **Tag de combat** : frapper ou être frappé par un joueur lance un tag de 15 s (`combat.tag-seconds`). Se déconnecter en combat fait tomber tout son stuff au sol et l'annonce à tout le monde.
- **BedWars : stuff conservé** : un joueur déconnecté en pleine partie garde son stuff, son équipe et son état ; il retrouve tout en revenant (connexion ou `/bw join`). Le snapshot d'avant-partie est restauré à la fin de la partie ou à sa prochaine connexion s'il ne revient pas.
- **Marchands de shards en BedWars** : des villagers « Marchand de Shards » apparaissent au lobby et aux spawns d'équipe ; un clic ouvre la boutique de shards.
- **Shards** : 1 shard toutes les 10 minutes de jeu, 10 shards par élimination. `/shards` ouvre la boutique (foreuse Netherite, spawners zombies/squelettes/golems de fer, perles, pommes dorées), configurable dans `shards.yml`. `/shards add|remove|set|balance` pour les admins.
- **/boosty** (alias `/boost`) : `/boosty <joueur|all> <money|xp|shards|all> <multiplicateur> <durée>` applique un boost temporaire (ex. x2 argent). `/boosty info`, `/boosty clear`.
- **Rôles intégrés façon LuckPerms** : `roles.yml` (joueur, vip, vip_plus, moderateur, administrateur, owner) avec préfixe, poids, héritage et permissions appliquées par `PermissionAttachment`. Commandes : `/role list|info|set|add|remove|create|delete|prefix|perm|inherit|check`. Les permissions connues (plugin.yml, rôles, kits, limites de homes, tags, jokers) sont proposées en tab completion dans `/role perm|inherit|check` et `/lp ...`, et dans un sélecteur paginé depuis `/role gui` (boutons Ajouter/Retirer une permission, saisie manuelle conservée). Le préfixe du rôle s'affiche dans le chat, la tab list et le scoreboard (surchargé par `/prefix`).
- **Kits par rôle et enrichis** : 11 kits dans `kits.yml`, dont 5 kits de base (starter, mineur, fermier, crystal, pvp → joueur ; vip, batisseur → vip ; vipplus, enchanteur, guerrier → vip_plus ; staff → moderateur). Le kit `crystal` (slot 14, permission `churos.kit.crystal`, cooldown 6h) donne épée, obsidienne, cristaux de l'End, ancres de réapparition, glowstone, totem, perles, pommes dorées et bottes Blast Protection. Chaque kit peut avoir un champ `role:` et des `enchantments` par objet. Un ancien `kits.yml` est sauvegardé en `kits.yml.old` puis mis à jour automatiquement : remplacement complet avant la version 2, retrait des kits de base `archer` et `cuisinier` (v3) et ajout du kit `crystal` s'il manque (`kits-version: 4`) en conservant les autres kits et leurs personnalisations.
- **Économie beaucoup plus haute** (depuis rééquilibrée à l'échelle /20, voir section 21) : solde de départ 10 000 000 $ minimum, récompense quotidienne 1 000 000 $ minimum et calendrier de l'Avent ×100 (même avec un ancien `economy.yml`/`rewards.yml`). Le versement du solde de départ est suivi en base (`accounts.starter_given`) : il n'est fait qu'une fois, y compris pour un compte créé hors ligne avant la première connexion.
- **/argent** : `/argent <add|delete|set|reset|check> <joueur> [montant]` (permission `churos.economy.admin`).
- **/annonce** : `/annonce <message>` diffuse une annonce colorée à tout le serveur (`churos.annonce`).
- **/warn** : avertissement enregistré dans l'historique et diffusé dans le chat (`churos.mod.warn`). Toutes les sanctions sont diffusées (`moderation.broadcast-sanctions: true`).
- **/tpauto** : active/désactive l'acceptation automatique des demandes `/tpa` et `/tpahere`.
- **Comptes premium** : avec `auth.premium-auto-login: true`, un serveur `online-mode=true`, un UUID Mojang (v4) ou un pseudo reconnu par l'API Mojang connecte le joueur sans `/register` ni `/login` (voir sections 6 et 21).
- **/invsee et /ecsee** : en mode édition, Maj-clic sur un objet de son inventaire le dépose chez le joueur cible (en plus du Maj-clic qui prend l'objet de la cible).
- **Quêtes supprimées** : module désactivé, commande `/quests` retirée, bouton du menu remplacé par la boutique de shards.

---

## 19. Mise à jour : investissements, rôles avancés, confort admin et anti-dupe BedWars

- **Banque : investissements** : intérêts automatiques versés toutes les 24 h (`bank.interest.enabled`, `percent: 2`, `max: 50 000`, `interval-hours: 24`), avec rattrapage des périodes hors ligne (plafonné à 30 périodes), visibles dans `/bank` (item Banque et item Investissements). Journalisés (`INTERETS`).
- **Taxe /pay progressive** : barème par tranches de richesse (`pay.progressive.brackets` dans `economy.yml`).
- **Duels avec mise** : `/duel <joueur> [mise]`. Les deux mises sont prélevées à l'acceptation, le gagnant reçoit la totalité du pot (×2). Remboursement en cas d'égalité, d'abandon ou d'arrêt serveur.
- **Boutique de shards enrichie** : Élytre, Netherite ×2, Plastron en Netherite, Pomme enchantée ×2, Shulker, Balise (`shards.yml`).
- **Vanish furtif** : tous les autres joueurs voient un faux message de déconnexion/reconnexion (`vanish.fake-quit` / `vanish.fake-join`), et la déconnexion réelle d'un joueur en vanish ne diffuse rien.
- **/alt <joueur>** (`churos.mod.alt`) : comptes liés par adresse IP (journal des connexions).
- **Freeze visuel** : particules de neige et barre d'action pendant le freeze.
- **Rôles** : édition en GUI (`/role gui`) avec sélecteur de permissions paginé (ajout/retrait par clic ou saisie manuelle), rôles temporaires (`/role temp <joueur> <role> <durée>`, expiration nette en base), création de rôle depuis la GUI, commandes `/lp user|group|list` façon LuckPerms et propositions de permissions en tab completion.
- **Couleurs** : dégradés `<gradient:#RRGGBB:#RRGGBB>texte</gradient>` et hexadécimal `&#RRGGBB` dans tous les textes.
- **/kit edit <kit>** (`churos.kit.admin`) : GUI d'édition (ajouter l'objet en main, retirer un objet, nom, icône, description, position, cooldown, rôle, permission ; 21 objets maximum ; bouton dans l'aperçu), sauvegarde immédiate dans `kits.yml`.
- **Limites de homes par rôle** : `homes.role-limits` dans `homes.yml` (`-1` = illimité).
- **/spawn bloqué en combat**.
- **/back retiré** (commande, permission et configuration).
- **/shop admin** (`churos.shop.admin`) : GUI d'édition des prix d'achat (clic gauche) et de vente (clic droit), sauvegarde dans `shop.yml`.
- **/ah** : 4 tris (récent, prix croissant, prix décroissant, nom) et filtre « abordable ».
- **/msg** : son de notification au destinataire.
- **/annonce [titre <titre> |] <message>** : titre plein écran possible (`/annonce titre Grande vente | -50% sur tout` ou `/annonce titre "Grande vente" -50% sur tout`), cooldown configurable (`moderation.annonce-cooldown-seconds`) sans cooldown pour `churos.admin`.
- **/stats** : barres graphiques (combats, minage, temps de jeu, niveau, richesse).
- **/churos menu** (`churos.admin`) : menu admin (reload, modules, rôles, boutique, kits, shards, boost, annonce, maintenance, paramètres).
- **Maintenance** : `/maintenance [on|off|toggle|message <texte>|status]`, message et liste blanche dans `config.yml` (`maintenance.*`). Les opérateurs et la liste blanche peuvent toujours rejoindre.
- **Alias de commandes** : `aliases.map` dans `config.yml` (`g: menu`, `b: balance`, `h: homes`, `k: kit`, `s: shop` par défaut) et `aliases.blocked` pour bloquer des commandes (`bin` par défaut).
- **Anti-dupe BedWars** : l'inventaire, l'armure, la main secondaire et l'objet en curseur sont vidés à l'entrée, à la sortie, en fin de partie et à la déconnexion en pleine partie (le kit BedWars n'est rendu qu'au retour dans la partie en cours) ; plus aucune sauvegarde/restauration d'inventaire d'avant-partie (`Snapshot` supprimé).

---

## 20. Mise à jour : événements, modération, confort et GUI

- **Villageois BedWars** : `/bw shop` et `/bw upgrade` sont remplacés par des villageois **Marchand**, **Améliorations** et **Marchand de Shards** au lobby et au spawn de chaque équipe. La boutique affiche tout en **x1** ; **Maj + clic** achète **64** (prix de gros). `/bw classement [victoires|kills|lits|ratio]` affiche le top 10.
- **/event meteorite** (`churos.event.admin`) : météorite aléatoire avec cratère riche en minerais (`events.meteorite` dans `config.yml`), annonce possible.
- **/event invasion** : vague de monstres au spawn (`events.invasion`), récompensée en shards à chaque monstre tué ; `/event stop` retire les monstres restants, `/event status` affiche l'état.
- **/avertissements** (alias `/warns`) : GUI des avertissements avec suppression individuelle (`churos.mod.warn`).
- **/observation <joueur|stop>** (`churos.mod.observe`) : suit un joueur suspect en spectateur invisible, retour automatique à la déconnexion/arrêt.
- **/sandbox [joueur|leave]** (`churos.mod.sandbox`) : salle de test isolée dans un monde séparé (`sandbox` dans `config.yml`), position et mode de jeu restaurés à la sortie.
- **/antispam <on|off|status>** (`churos.antispam.admin`) : filtre anti-répétition, anti-majuscules et anti-flood (`antispam` dans `config.yml`, contournement `churos.antispam.bypass`).
- **/maintenance-planifiee <durée|annuler|status>** : planifie la maintenance avec avertissements à 5 min, 1 min et 10 s puis activation automatique (`maintenance.scheduled-at` persistant).
- **/role-limites <role>** (et bouton **Limites** dans `/role gui`) : édite les limites de homes (`homes.yml` `homes.role-limits`), de kits par jour (`kits.yml` `role-limits`) et d'annonces AH (`config.yml` `ah.role-limits`). `-1` = illimité.
- **/kit-apercu <kit>** et bouton dans l'aperçu : affiche le kit porté sur un mannequin (ArmorStand) pendant `kits.mannequin-seconds` (20 s par défaut). Limite quotidienne globale `kits.daily-limit` et par rôle `role-limits`.
- **/bouteille-xp [nombre|tout]** (alias `/xpbottle`, `/bouteille`) : stocke ses niveaux dans des bouteilles échangeables (`economy.yml` `xp-bottle.levels`, 10 par défaut) ; clic droit pour boire.
- **/sons-gui** : choisit les sons de clic, d'erreur et de succès des interfaces.
- **/theme [bleu|rouge|or|violet]** : couleur du cadre de toutes les interfaces.
- **/stats-serveur** (`churos.admin`) et bouton dans `/churos menu` : tableau de bord admin (joueurs, TPS, entités, chunks chargés, économie, AH, commandes, BedWars, sanctions actives).
- **/staffmenu** (`churos.staffmenu`, alias `/smenu`, aussi dans `/churos menu`) : menu unique des outils staff (mode de jeu, téléportation, give, vanish, freeze, invsee, ecsee).
- **Alerte TPS** : message au staff (`churos.admin`) quand le TPS passe sous `performance.tps-alert.threshold` (16.0 par défaut), avec anti-spam `cooldown-seconds`.
- **Économie / shop / sell rééquilibrés** (depuis ramenés à l'échelle /20, voir section 21) : prix d'achat et de vente du catalogue, prix de repli et seuil de confirmation multipliés par 1000 pour suivre l'économie à 10M ; un ancien `shop.yml` est migré automatiquement (`settings.prices-version: 2`).
- **Objets BedWars custom** : nouvelle catégorie `Custom` dans la boutique (Sabre du tonnerre, Arc explosif, Pomme de vie, Perle de rappel, Bâton de glace, Bombe fumée) avec capacités spéciales et recharges.
- **/rtp multi-dimensions et End** : `/rtp`, `/rtp nether`, `/rtp end`, `/end open|close|status`, RTP automatique de 2500 blocs au premier spawn.

---

## 21. Mise à jour : économie /20, /bin bloqué, premium et kits

- **Économie ÷20** : solde de départ 500 000 $ (une seule fois), récompense quotidienne 50 000 $, calendrier 1 250 → 25 000 $, confirmation `/pay` 50 000 $, barème progressif 1/2/3/5 % aux seuils 0/50 000/500 000/5 000 000 $, intérêts banque plafonnés à 50 000 $. Plus de plancher forcé à 10M/1M dans le code.
- **Shop et sell ÷20** : les 160 prix d'achat/vente de `shop.yml` sont divisés par 20 (ex. pierre ×64 : 1 200 $ / 400 $ ; diamant à l'unité : 1 125 $ avant taxe), prix de repli 2,50 $, seuil de confirmation 100 000 $. Limites : `/orders` min 5 $, `/ah` min 50 $, max 5 000 000 $. Migrations automatiques : `shop.yml` v1 ×50, v2 ÷20 (`prices-version: 3`) ; `economy.yml`, `rewards.yml`, `calendar.yml` et `config.yml` rééquilibrés une seule fois (`*-version: 2`).
- **/bin bloqué** : `aliases.blocked: [bin]` dans `config.yml` (défaut `bin` si la clé est absente). Toute commande bloquée, y compris d'un autre plugin, est annulée avec « Commande inconnue. » et retirée des complétions de tabulation ; personnalisable (`aliases.blocked`).
- **Premium sans /login ni /register** : vérification asynchrone du pseudo auprès de l'API Mojang en `offline-mode` (cache 6 h / 5 min, délais 3 s / 4 s), en plus des cas `online-mode` et UUID Mojang ; connexion automatique et message « Tu es deja connecte. » si un joueur déjà connecté tape `/login` ou `/register`.
- **Kits modifiables en jeu** : `/kit edit <kit>` complété (nom, icône, description, position 0-44, cooldown, rôle, permission, ajout de l'objet en main, retrait par clic), 21 objets maximum, bouton « Editer le kit » dans l'aperçu, sauvegarde immédiate dans `kits.yml`.
- **Propreté** : sections de messages mortes `ac:` et `sus:` retirées de `messages.yml` ; README actualisé.

---

## 22. Mise à jour : limite de comptes par IP, kits sur soi et économie dynamique

- **Limite de 3 comptes par IP** : `alt-limit` dans `config.yml` (`enabled`, `max-accounts: 3`, `bypass-roles`), exemption par rôle, permission `churos.alt.bypass` ou opérateur (les exemptés ne comptent pas dans la limite) ; vérification et enregistrement de l'IP atomiques sous un même verrou ; un compte déjà lié à l'IP peut toujours se reconnecter ; historique des IP dans `ip_history` (migration automatique depuis `ips`) ; `/alt` utilise cet historique.
- **Kits modifiables depuis son inventaire** : boutons « Prendre le kit » (slot 48, ferme le menu) et « Appliquer mon inventaire » (slot 47) dans `/kit edit <kit>` ; l'application reprend l'inventaire, l'armure et la main secondaire (21 objets maximum), avec messages dédiés (`kits.edit.*`) et conservation complète des objets en Base64 (`data`).
- **Économie dynamique** : `settings.dynamic` dans `shop.yml` (`enabled`, `min-multiplier`, `max-multiplier`, `liquidity`, `sensitivity`, `half-life-hours`, `save-interval-seconds`), état dans `market.yml`, tendance affichée dans `/shop`, `/shop admin` et le choix de quantité ; les achats font monter les prix, les ventes les font baisser, retour progressif au prix de base.

---

## 23. Mise à jour : tab list relookée et corrections

- **Tab list** : nouvel en-tête et pied par défaut sur 3 lignes (`tab.header` / `tab.footer` en liste YAML) avec dégradé cyan → violet, rôle, nombre de joueurs, ping, TPS et raccourcis `/shop`, `/kit`, `/menu` ; placeholders `{player}`, `{display}`, `{role}`, `{prefix}`, `{online}`, `{max}`, `{ping}`, `{tps}`, `{money}`, `{world}`. Un ancien en-tête/pied par défaut est remplacé automatiquement au démarrage (`config-version: 4`), et `tab.max-name-length` (64 par défaut, 0 = illimité) est ajouté.
- **Corrections tab list et affichage** : les noms de la tab list ne sont plus coupés à 16 caractères ni privés de leurs couleurs ; le préfixe de rôle, le `/prefix`, le titre et le `/nick` s'affichent ensemble (le module profil n'écrase plus la tab list) ; `/tab` ne retire plus le préfixe du joueur pour tout le monde, il coupe seulement l'en-tête et le pied du joueur ; le nombre de joueurs se met à jour dès la connexion/déconnexion et exclut les joueurs en vanish non visibles ; les codes de mise en forme (`&l`, etc.) dans un dégradé ne s'affichent plus en texte brut.
- **Autres corrections** : dans `/kit edit`, cliquer sur une pile retire désormais exactement cette pile (avant, deux piles identiques de quantités différentes pouvaient retirer la mauvaise) ; le formatage des montants n'utilise plus un `DecimalFormat` partagé entre threads ; le compteur « En ligne » du sidebar exclut aussi les joueurs en vanish non visibles.

---

## 24. Mise à jour : premium fiabilisé, menus compacts et argent sous le pseudo

- **Premium sans /register** : la vérification Mojang essaie trois points d'entrée dans l'ordre (`api.minecraftservices.com`, `api.mojang.com` lookup, ancien `api.mojang.com/users`), deux tours avec pause de 400 ms ; seules les réponses claires sont mises en cache (premium 6 h, inconnu 5 min). En cas de réponse incertaine (403, 429, délai, réseau), la vérification est retentée toutes les 2 secondes et le joueur n'est jamais redirigé vers `/register`.
- **Menus compacts** : `Gui.centeredSlots(row, count)` centre les boutons sur les 9 colonnes ; `PaginatedGui` passe à 5 lignes (en-tête, 3 lignes de contenu centrées à 7 éléments = 21 par page, pied avec précédent 36, fermer 39, page 40, suivant 44, boutons libres 37/38/41/42/43) ; `/menu` tient sur 4 lignes (bordure animée, 7 boutons en ligne 1 aux slots 10–16, 5 en ligne 2 aux slots 20–24, étoile au slot 4, fermer au slot 31) ; les textes d'aide (lore) sont raccourcis. Les autres interfaces (boutique, vente, commandes, hôtel des ventes, économie, homes, kits, caisses, quêtes, récompenses, rôles, profil, staff, modération, BedWars) sont recentrées sur 3 à 5 lignes, sauf `/sell` (6 lignes) et les inventaires staff (6 lignes) ; `/calendrier` dispose ses 24 cases en 4 rangées de 6.
- **Migration** : `config-version: 6` — `nametag.height` 0.55 → 0.05, ajout de `nametag.scale: 0.8`, anciens slots par défaut du menu principal décalés (10–16 puis 20–24, fermer 31).

---

## 25. Mise à jour : marque CHUROS SMP

- **Renommage complet** : le plugin s'appelle désormais `ChurosSMP` (JAR `ChurosSMP-1.0.0.jar`), le paquet Java `com.churos`, la commande d'administration `/churos` (alias `/ch`, `/csmp` ; `/menu` a pour alias `/churosmenu`), les permissions `churos.*` et la base `churos.db` (MySQL/MariaDB : base et utilisateur `churos`).
- **Textes et interfaces** : préfixe de chat `[Churos]`, menu principal « CHUROS SMP », boutique « Boutique Churos », banque et caisses « CHUROS », en-tête de tab list et scoreboard « CHUROS SMP », messages d'administration, README et JAR.
- **Migration depuis NTHCore** : au premier démarrage, `plugins/NTHCore/` est copié vers `plugins/ChurosSMP/` (fichier `nthcore.db` renommé `churos.db`), les permissions `nthcore.*` des fichiers YAML deviennent `churos.*`, et les textes par défaut « Matrix » / « NTHCore » sont remplacés par « CHUROS SMP » (`config-version: 7`). Les mondes et les valeurs personnalisées sont conservés.
