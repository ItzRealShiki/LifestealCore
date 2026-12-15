# LifestealCore – alle 9 Plugins in einem

Enthält: **EcoExtension** (Money/Gems, Shop, Sell, Kontoauszug), **BoosterPlugin**, **Scoreboard**
(Scoreboard, Tablist, Herzen in der Tablist), **CombatPlugin** (Combat, Herzen, Schutz, Arena),
**RankPlugin**, **ModCore**, **ItemEdit** und **Bounty**.

## 1. Plugin bauen (IntelliJ + Maven, wie bisher)
1. ZIP entpacken, in IntelliJ: **File → Open** → den Ordner `LifestealCore` wählen.
2. Rechts oben auf **„Load Maven Changes“** klicken und warten.
3. Java 25 einstellen: **File → Project Structure → SDK** (falls nötig: Add SDK → Download JDK → 25, geht ohne Admin-Rechte).
4. Rechts **Maven** → `LifestealCore → Lifecycle → package` doppelklicken.
5. Fertige Datei: `target/LifestealCore-1.0.21.jar`

## 2. Auf den Server
1. Server stoppen.
2. **Die alten Jars aus `plugins/` löschen:** EcoExtension, BoosterPlugin, Scoreboard, CombatPlugin,
   RankPlugin, ModCore, ItemEdit, Bounty. (Die alten **Ordner** NICHT löschen – daraus werden die Daten übernommen.)
3. `LifestealCore-1.0.21.jar` in `plugins/` legen und Server starten.

Beim **ersten Start** werden automatisch übernommen:
- Herzen, Banns, Schutzzeit, Herz-Verlauf, eingelöste Herzen (aus `plugins/CombatPlugin/data.yml`)
- aktive Kopfgelder und Cooldowns (aus `plugins/Bounty/bounties.yml`)
- Shop-Items (aus `plugins/EcoExtension/shop.yml`)

Bereits gedroppte Herz-Items und mit ItemEdit bearbeitete Items funktionieren weiter.
Wenn alles läuft, kannst du die alten Ordner später löschen.

**Optional auf dem Server:** WorldGuard + WorldEdit (für die Arena) und LuckPerms (für `/rank` und Rang-Prefixe).
Ohne sie startet das Plugin trotzdem, nur diese Teile sind dann aus.

## 3. Einstellungen
- `plugins/LifestealCore/config.yml` – **alles**: Nachrichten-Stil, Farben, Module an/aus, Economy, Shop, Booster,
  Scoreboard, Combat, Herzen, Bounty. Nach Änderungen: `/lsc reload`
- `plugins/LifestealCore/database.yml` – die **Datenbank-Config**: `sqlite` (eine Datei, nichts einzurichten)
  oder `mysql` (wenn mehrere Server dieselben Daten teilen sollen). Braucht einen Neustart.

Nachrichten-Stil (für alle Module gleich): Small Caps, Englisch, **grün** = positiv, **orange** = neutral, **rot** = negativ.
Farben und Prefix änderst du unter `style:`.

## 4. Was jetzt besser ist
- **Money und Gems werden gespeichert.** (EcoExtension hat beim Neustart alles auf 1000/50 zurückgesetzt.)
- **Eine Datenbank** für alles statt vieler YAML-Dateien.
- **Weniger Lag:** Daten werden beim Einloggen im Hintergrund geladen, im Speicher gehalten und im Hintergrund
  gespeichert. Der Server wartet nie auf die Datenbank. Scoreboard/Tablist schicken nur geänderte Zeilen.
  Booster-Effekte werden nur erneuert, wenn sie fast abgelaufen sind. Statt 9 Menü-Listenern gibt es einen.
- **Alles verbunden:** Scoreboard liest Geld/Herzen/Booster direkt, Money-/Gems-Booster wirken auf `/sell`,
  der XP-Booster wirkt jetzt wirklich, Bounty nutzt die Economy direkt.
- **Booster werden gespeichert** (Inventar + aktive passive Booster) und der Server-Booster-Timer läuft nach einem Neustart weiter.
- Herzen können nicht doppelt eingelöst werden – auch nicht auf zwei Servern mit derselben MySQL-Datenbank.
- Kontoauszug (`/eco money check <Spieler>`) zeigt jetzt alle Buchungen (Pay, Shop, Sell, Bounty, Admin).
- Fixes: `/request accept` ging vorher für **jeden** Spieler – jetzt nur mit `Support.Core`.
  ItemEdit-Klickbefehle wurden doppelt ausgeführt – behoben. `/sell` hat Items gelöscht, wenn das Inventar voll war – jetzt fallen sie auf den Boden.

## 5. Befehle (unverändert)
| Befehl | Recht |
|---|---|
| `/pay`, `/bal`, `/shop`, `/sell`, `/booster`, `/protection`, `/heart check`, `/bounty`, `/request` | alle |
| `/eco`, `/shop editor`, `/combat`, `/heart unban`, `/rank`, `/lsc reload` | `Admin.Core` |
| `/gm` (`/gms` `/gmc` `/gmsp` `/gma`), `/godmode` | `Mod.Core` |
| `/tp`, `/support`, `/request accept/deny` | `Support.Core` |
| `/booster give`, `/sbooster skip` | `booster.admin` |
| `/itemedit` (`/it`) | `itemedit.use` |
| `/bounty remove` | `bounty.admin` |

Neu: `/lsc reload` (Config neu laden), `/lsc save` (sofort speichern), `/lsc` (Info).
`/scoreboard reload` gibt es nicht mehr – das macht jetzt `/lsc reload`.

## 6. Für andere Plugins (z. B. dein Jobs-Plugin)
LifestealCore meldet sich auch als **„EcoExtension“** an. Plugins, die EcoExtension per
`getEconomyManager()` → `getMoney/addMoney/removeMoney/getGems/addGems/removeGems` nutzen, laufen weiter.
Ein Team-Plugin kann `de.leon.lifesteal.api.TeamProvider` anmelden (gleiches Team = kein Herz, Team auf dem Scoreboard).

## 7. New Eco, guild, dungeon and duel systems (test build)

All new player-facing messages, command descriptions, item lore and GUI labels are in English.

### Economy and Worth
- /bal or /balance shows Money and Rubies.
- /pay <money|rubies> <player> <amount> transfers a currency.
- /payrubies <player> <amount> and /payrubine are Rubies shortcuts.
- /rubies shows your Rubies balance.
- /eco <money|rubies> <give|remove|check> <player> [amount] is the admin economy command.
- /worth checks the item in your main hand, showing its unit value and full stack value.
- Worth lore follows the configured sell price and currency from sell-prices first; worth.prices is used as a fallback.
- Use /worth reload after editing prices.

The existing database key gems is retained for compatibility. Existing balances are shown to players as Rubies, so they are not reset.

### Guilds
- /guild create <name>, /guild invite <player>, /guild accept, /guild deny
- /guild leave, /guild kick <player>, /guild promote <player>, /guild demote <player>
- /guild info [name], /guild list
- /guild bank <deposit|withdraw> <money|rubies> <amount>
- /guild dungeon <easy|normal|hard> starts a shared run with nearby online guild members.
- Guild membership, ranks, levels, experience and bank balances are saved in plugins/LifestealCore/guilds.yml.

### Dungeons
- /dungeon <easy|normal|hard> starts a solo dungeon run.
- Guild leaders and officers can use /guild dungeon <difficulty> to start a shared guild run.
- Dungeon arenas are created in the separate lsc_dungeons world; the main survival world is not modified.
- Clear every wave to receive the configured Money and Rubies rewards. Guild runs also award guild experience and a guild-bank reward.

### Duels
- /duel <player> sends a request; the target uses /duel accept or /duel deny.
- /duel forfeit ends your current duel.
- /gduel <guild> challenges another guild. The target leader uses /gduel accept; players use /gduel join; a leader starts with /gduel start.
- /gildenduel is an alias for /gduel.
- Separate arena locations are built in lsc_duels. Inventory, armor, offhand, experience, food and original location are restored when the match ends.

### Management
- /manage opens the central admin dashboard.
- /manage status reports guild, dungeon, duel and world-reset status.
- Bounty remains provided by the existing Bounty module.

### One-time world reset
The reset is disabled by default. To enable it, edit world-reset in config.yml, set the exact confirmation phrase RESET_CONFIGURED_WORLDS and list only secondary worlds to reset. Each configured world is backed up into plugins/LifestealCore/world-reset-backups/ before deletion. The primary server world and protected names are always skipped. A marker in world-reset.yml prevents a second reset. Review the list and backups before enabling this on a live server.


The 1.0.21 test branch is built by the pull-request verification workflow using Java 25. The uploaded artifact is a test build, not a live-server runtime certification.
