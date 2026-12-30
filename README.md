# LavaSMP-Paper (v1.0.0)

Custom **Paper 1.21.11** plugin for **LavaSMP** with **GeyserMC + Floodgate** Java/Bedrock crossplay compatibility and a **built-in async Discord webhook bridge** (no external Vault dependency required; optional Vault/Geyser/Floodgate softdepends listed in `plugin.yml`).

## Features
- **Live Discord Webhook Bridge (`config.yml` — zero hardcoded URLs):**
  - `discord.chat-webhook-url`: forwards player chat, joins, leaves, deaths, kill messages, killstreaks, and weekly goal completion asynchronously via Java 21 `HttpClient`.
  - `discord.staff-webhook-url`: forwards staff commands, `/report` tickets (with exact coords & world), moderation actions (`kick`, `ban`, `mute`, `warn`, `clear`), and `/setmoney` / `/removemoney` logs.
  - Blank URLs safely no-op with zero errors.
- **0% Tax Economy & Trading (persistent YAML storage):**
  - `/bal` / `/balance`, `/pay <player> <amount>`, `/baltop`, `/setmoney`, `/removemoney`, `/checkmoney`
  - `/shop` (GUI categories, buy/sell, chat search, **combat-locked!**)
  - `/sell`, `/sellhand`, `/sellall`, `/sellwand`
  - `/ah` (Auction House GUI, 0% tax), `/bounty` & `/removebounty` (100% refund), `/cf` (coinflip, 0% tax), `/duel` & `/duelaccept`
  - `/shardshop`, `/shards`
  - Hard exclusions: **NO Dragon Egg**, **NO tax anywhere**, **NO `/fly`**, **NO admin/illegal blocks**
  - Pricing: `minecraft:netherite_ingot` **Buy `$375,000` / Sell `$100,000`**
- **PvP, Combat & Custom Gear:**
  - Killstreaks (3/5/10/15/20+ broadcasts & rewards), anti combat-log (15s), custom kill messages
  - **Pearl Puller** (fishing rod pull mechanic, 6s cooldown)
  - **3×3 Amethyst Pickaxe & Shovel** (permanent, no self-destruct timer)
  - `/rtp [world|nether|end]` (async safe chunk loading, no Nether Bedrock roof, no cooldown on failure)
  - `/sethome`, `/home`, `/delhome`, `/homes` (up to 5, instant TP)
- **Community & QoL (matching LavaSMP v1.4.47):**
  - `/daily` (7-day escalating cash + Shards streak)
  - `/goal` (50,000-block weekly shared mining goal → 48h 2× Shards boost)
  - `/profile [player]` (K/D, playtime, blocks mined, duel wins, streak, editable bio)
  - `/trash` (safe discard GUI), `/ref <player>` (30m playtime → `$25K + 50 Shards` to both)
  - `/updates` (changelog GUI), `/settings` (toggles), `/report <player> <reason>` (silent coords queue + Discord webhook)
  - Onboarding welcome card + 15-second newcomer welcome bonus
- **Ranks & Moderation:**
  - Permissions: `lavasmp.owner`, `lavasmp.coowner`, `lavasmp.hr`, `lavasmp.admin`, `lavasmp.staff`, `lavasmp.mod`, `lavasmp.trialmod`, `lavasmp.lavatester`
  - Prefixes: `[OWNER]`, `[CO-OWNER]`, `[HR]`, `[ADMIN]`, `[STAFF]`, `[MOD]`, `[TRIAL MOD]`, `[LAVATESTER]`
  - `/clear [player]` (clears inv + armor + offhand, protects Owner), `/freeze`, `/unfreeze`, `/mute`, `/unmute`, `/warn`, `/warnings`, `/kick`, `/ban`, `/unban`, `/vanish`, `/invsee`, `/clearchat`, `/broadcast`, `/reports`, `/rankset`

## How to Compile (`LavaSMP-1.0.0.jar`)

### Option A: 1-Click GitHub Actions (No Local Java Needed)
1. Upload this folder to a GitHub repository.
2. Open the **Actions** tab → click **Build LavaSMP Paper Plugin** → **Run workflow**.
3. Download `LavaSMP-1.0.0-jar` from the completed run artifacts and unzip `LavaSMP-1.0.0.jar`.

### Option B: Local Maven Build
Requires **Java 21** + **Maven 3.9+**:
```bash
mvn -B -DskipTests package
```
Output: `target/LavaSMP-1.0.0.jar`

## Server Setup
1. Drop `LavaSMP-1.0.0.jar` into your Paper `1.21.11` server's `plugins/` folder (alongside `Geyser-Spigot` and `floodgate` for Bedrock crossplay).
2. Start the server once to generate `plugins/LavaSMP/config.yml`.
3. Paste your Discord webhook URLs into `discord.chat-webhook-url` and `discord.staff-webhook-url` and restart.
4. **Hosting note:** Aternos restricts custom `.jar` plugin uploads. To run a custom plugin `.jar`, use a host that allows direct `plugins/` uploads (e.g., Oracle Cloud Free Tier, Wispbyte, Pterodactyl panels, Modrinth-compatible hosts, or a self-hosted Paper server).
