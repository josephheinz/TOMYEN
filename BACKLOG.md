# Backlog

Ideas approved for later. Not started yet.

## Mobs
Rogue machines (early to mid game; drop parts):
- **Rust Crawler.** A dog-sized scrap spider that comes in packs out of junk and drags small items away. An early source of tech scrap.
- **Vending Mimic.** A vending machine that lurks in villages. It sells you a snack, or bites if you shake it. Drops coins and tubes.
- **Roomba Swarm.** Tiny vacuum bots that eat dropped items. Kill them to get the items back.
- **Drone Hornet.** A small flying quadcopter that strafes you with BBs. Countered by the shotgun and flare gun.

Alien and meteor (mid game):
- **Grey Scout.** A taller alien that blinks short distances and carries a stun wand. Comes with UFO landings.
- **Crystal Mite.** Grows out of meteorite stone and shatters into star crystal shards.
- **Probe Drone.** A floating orb that scans you. Stay in its beam too long and a UFO comes.

Fae and Feywild:
- **Will-o'-Wisp.** A floating light at night that lures you off paths, toward treasure or a trap.
- **Changeling.** Looks like a villager or a cow until you get close. Steals items and flees to a fae ring.
- **Toadstool Troll.** A big, slow Feywild brute covered in Fae Mushrooms. Drops Fae Dust and fae-wood.

Mutated by uranium:
- **Glowing Rat King.** A cluster of rats that splits when hit. Found near uranium deposits.
- **Two-Headed Cow.** A passive mutant you can milk for anti-radiation milk.

## Vehicles, structures and big systems
- **Hogfire air force.** Rocket-saddle any animal: cow bombers, chicken interceptors, a horse with a minigun.
- **Abandoned shopping mall structure.** Vending mimics, mannequins that move when you aren't looking, and a food court full of loot. We might base the building on an existing structure, e.g. from Planet Minecraft (check the license and give credit).
- **Dance-off.** Villagers challenge you to a rhythm minigame that reuses the fishing QTE system.
- **Slot machine block.** Eats emeralds. The jackpot is guaranteed trophy-class bait (plus other prizes).
- **Item fusing: the ranged batch.** Fusing is built (pond, reactor, hints) with 21 fusions in. Still to build, paused partway with unfinished work in `.claude/worktrees/agent-ac00d875ed4ca8956`: Fish Gun + Remington 870 → Chum Cannon (pond); Grapple Claw + Harpoon Gun → Harpoon Hookshot (pond); Crucifix + Ray Gun → Holy Ray (reactor); Shrimp Pistol + Crow Feather → Feather Duster (pond); Leaf Blower + Soul Vacuum → Soul Gale (reactor). Their recipes and riddles are already in `tools/fusion_data.py`.
  - Rejected, don't pitch again: banana bomb, pistol shrimp blaster, comet launcher, snot rocket launcher, olfactory Neuralink module, Skullcrane rig, Sea Monster Mortar, Exorcist.

## Cosmic and Feywild
- **Moon cheese meteorite.** A meteorite variant that's literally cheese. Mine it and eat it for low gravity.
- **Upside-down Feywild region.** A biome where you walk on the ceiling.

## World events
- **Raining fish.** A rare weather event where fish fall from the sky; you can catch them mid-air with a rod.
- **Meteor of bees.** A meteorite variant that cracks open into an angry alien hive. It drops cosmic honey that gives Jump Boost.

## Wacky machines
- **Microwave block.** Put anything in. Food gets cooked, metal sparks and explodes, eggs pop, and a fish comes out as "Cursed Fish". The results are deliberately chaotic.
- **Blender.** Blends two foods into a smoothie with both their effects. Blending a mob egg is... a choice.
- **Fax machine.** Sends items to another fax machine anywhere, but sometimes it only prints half the stack.

## Isle of the Damned follow-ups
The Isle itself is built (gravestone, Revenant, depths, shades, Soul Tide). Still to do:
- **Ghost shader (maybe).** A real shader for shades and Revenants: a glowing rim and a slight shimmer, instead of the current tint and transparency.
- **Other ways in (not chosen yet):** a Soul Compass, a Ferryman who rows you over at night for emeralds or fish, or an overcharged Soul Vacuum tearing a rift.
- **Not tested yet:** multiplayer, Revenants that use guns, and pass 2 hasn't been run in game.

## Fishing
- **Josh.** A new fish species named "Josh".

## Gear
- **Weapon skins.** Cosmetic finishes from rare drops, e.g. UFO chrome, a werewolf-fur grip, a fae-wood stock.
- **Taxidermy.** Extend the Fish Mount idea to mobs you've killed, e.g. a werewolf head or a Cathode Walker screen on the wall.

## Survival & Discovery
- **Oil Shale Melting Cauldron.** Place a Cauldron over a Campfire/Fire, drop in Oil Shale Chunks to melt them into liquid Crude Oil, and scoop a `Crude Oil Bucket`. Works as mid-tier Furnace fuel (~32 items) and early Foundry fuel (caps around ~950°C — hot enough for Steel/Duralumin, while Lava stays needed for 1,300–1,500°C white-heat metals), plus fills Empty Canisters / feeds the Refinery.
- **Lesser Silicon (Raw/Crude Silicon) & Purity Tiers.** Like Bloom Steel → Steel: smelt an early lesser Silicon from Sand + Charcoal in the Foundry so early chips/tech don't force a Nether Quartz rush, while high-purity Quartz Silicon gives better yields or is required for higher-tier electronics.
- **Hand-Crank Drill (Zero-Fuel Starter Tier).** An early mechanical crank drill with much lower durability that needs no fuel, Computer Chips, or Servo Arms — bridges Iron Pickaxe → Steel Drill cleanly.
- **"What is this item for?" discovery (no quest book).** Decide on the right lightweight way to explain unfamiliar drops/ores beyond the 1-line material hints already added (e.g. EMI/REI/JEI plugin support or a lightweight field-notes book).

## Cross-System Connections
- **Casino Chips ↔ AI Kiosk.** Connect Casino Chips to AI Kiosks (spend chips for rare blueprints, boss summoners, encrypted loot, or special stock).
- **Fish Oil as Early Lubricant.** Use Fish Oil in the Metal Press / Foundry to temporarily boost/double processing speed (or feed early Refinery recipes).
- **Herbalism-Coated Ammo, Magazines & Drills.** Vanilla tipped-arrow style coatings: dip magazines, bullets, or drill bits in herbal extracts (e.g. Wolfsbane-coated mags for werewolves, Radroot-coated drill that clears radiation while mining uranium, Garlic-coated rounds for vampires, Moonpetal coating).
- **Data Centers ↔ Encrypted Blueprints & Wynncraft-Style Stat Rolls.** Mobs/bosses/loot drop encrypted blueprints or unidentified gear; feed FLOPS into the Cluster Terminal to decrypt/identify them with Wynncraft-style rolled stats/modifiers.

## Equipment Slots, Armor Set Bonuses & Active Weapons (3D Modeled)
- **4-Slot Equipment Panel (Skyblock-style).** Add Necklace, 2× Ring, and Belt/Cloak slots to the player inventory — populated via crafting, rare mob/fishing/mining drops, Casino, and bosses, with Tinker-style combo upgrades.
- **Armor Set Bonuses (existing metal sets):**
  - **Bloom Steel:** *Blacksmith's Momentum* — mining/swinging builds combo stacks for faster attack & mining speed.
  - **Magmasteel:** *Molten Core* — scorch trails, fiery shockwave when hit, smooth lava swimming.
  - **Froststeel / Glacial:** *Permafrost* — attackers become brittle-frozen (take 2× damage on next hit); sprint freezes water underfoot.
  - **Soul Steel:** *Soul Harvest* — kills spawn soul wisps that home in to heal and refresh sprint/cooldowns.
  - **Voidsteel:** *Phase Shift* — sneak-jump short blink; once per 60s lethal damage phases you out at 1 HP.
  - **Star Steel:** *Meteor Shower* — critical hits call down a mini falling star on the target.
- **Active-Ability Weapons (custom 3D models, original TOMYEN names):**
  - **Oversized Heavy Weapons (Monster Hunter-style, dragged behind shoulder):**
    - *Slag-Breaker Maul* (Magmasteel) — heavy sweeps + 3-stage charged molten ground slam.
    - *Permafrost Halberd / Glacier Pike* (Froststeel) — hold Right-Click to rocket-charge forward on an icy rail, impaling mobs and shattering them on wall impact.
    - *Piston Pilebunker* (Steel/Pneumatic) — arm-mounted industrial spike; Left-Click jabs, Right-Click fires an explosive pneumatic punch with short vent reload.
    - *Star-Cleaver Greatsword* (Star Steel) — builds Gravity Charge on hit; Right-Click leaping cleave pulls mobs inward before slam.
    - *Tectonic Saw-Axe* (Tungsten Carbide + Oil) — hold Right-Click to rev the spinning carbide sawblade through mobs and blocks.
  - **Trick, Transforming & Combo Weapons:**
    - *Coin-Toss Marksman Pistol* (Casino) — flip a Casino Chip mid-air; shooting it auto-snaps a crit beam scaled by chip denomination.
    - *Switch-Glaive* (Fae Silver/Steel) — snap-transform mid-combo between fast curved sabre and sweeping polearm with flourish attack.
    - *Dual-Mode Hook Shooter* — **Right-Click toggles mode** between *Yank Mode* (Roadhog chain-hook pulls enemies to point-blank) and *Grapple Mode* (Doom meathook reels you into bosses/fliers mid-air!).
    - *Gravity Well Flail* (Voidsteel) — throw void orb as a gravity anchor; Right-Click again to yank yourself to it or detonate.
    - *Thermal Saw-Disc* (Duralumin) — heated boomerang disc; catching it on return superheats the next throw.
    - *Grave-Harvester Scythe / Soul-Censer* (Soul Steel) — kills trap souls; Right-Click unleashes spectral shade minions or burns souls for a sweeping cleave.
    - *Pogo-Lance / Blast-Hammer* — downward slams bounce you sky-high and reset fall damage for aerial chains.
  - **Weird Ranged, Tech & Support Weapons:**
    - *Cryo-Foam Cannon* (Froststeel/Industry) — sprays freezing foam; frozen mobs shatter for 2.5× damage.
    - *Anchor Cannon / Rail-Harpoon* (Fishing/Heavy) — pins mobs/bosses to the ground for 4s.
    - *Smart-Lock Swarm Pod* (Data Centers/Launchers) — paint up to 6 targets while aiming, release to fire curving micro-missiles.
    - *Tesla Arc Welder* (Copper Coil/Industry) — continuous lightning arc chaining across wet/metal targets.
    - *Bass Cannon / Resonance Fork* (Trombone upgrade) — concussive shockwave that reflects projectiles and launches mobs.
    - *Apothecary Injector* (Herbalism) — fires brewed Kettle teas/tonics to buff allies or debuff enemies.
    - *Platform Foam Gun* (Rubber/Tar) — shoots instant bouncy 3×3 climbable platforms onto cave walls/ceilings.
    - *Siphon Beam* (Soul Vacuum upgrade) — drains HP into a visible reservoir, sprays back as healing mist or damage burst.
    - *Deployable Turret Briefcase* — throwable suitcase that unfolds into a 30s mini-turret (explodes when empty).
  - *Rejected:* Ricochet revolver/shotgun; no Skyblock "Aspect of..." naming.
- **Equipment Sprites (16×16 pixel art) & Tinker Combos:**
  - *Necklaces:* Forgeheart Pendant, Bloodmoon Fang, Apothecary's Vial-Chain, Overclocked Core-Locket, Tidecaller's Pearl, Cursed Brass Medallion.
  - *Rings:* High Roller's Signet, Miner's Vein Ring, Static Coil Ring, Tax Collector's Signet, Bounty Hunter's Band, Starlight Signet, Angler's Lucky Band, Glass-Jaw Ring, Bunker Ring.
  - *Belts/Cloaks:* Magnet Belt, Tactical Bandolier, Grease-Monkey Toolbelt, Phase-Step Cloak, Fae-Wing Cape, Hazard Belt, Smuggler's Sash.
  - *Tinker Combos:* Scavenger's Combat Rig, Riftwalker Mantle, Sanguine Reliquary, Jackpot Prospector's Ring.
- **Cross-System Utility Gadgets:**
  - *Cave Flare Launcher* — sticky ceiling flares lighting caves for 3 minutes.
  - *Encrypted Data Drive / Mystery Blueprint* — Wynncraft-style stat rolls decrypted with Cluster Terminal FLOPS.
  - *Portable Campfire Kettle / Field Stove* — mobile herbal coating & brewing kit.
  - *Pocket Vault Relay* — remote Storage Core / Vault link powered by Cluster FLOPS.
  - *Boss Trophy Stands* — mount boss trophies for small base-wide aura buffs.

## Terraria-Style Stepped Boss Ladder & Summoners
- **Craftable Boss Summoner Items** (Terraria *Suspicious Looking Eye* style) for both existing encounters (Skullcrane Leader, Vampire/Werewolf hunt, Giant Catfish, UFO landing) and new stepped early/mid-game mini-bosses (120–400 HP, 2–3 readable attacks, Boss Bar, signature Equipment/Weapon drops — not just giant final mega-bosses):
  - Tier 1 (Early/Scrap): *The Scrap King* (Scrap Lure)
  - Tier 1.5 (Caves/Shale): *The Slag Colossus* (Shale Effigy)
  - Tier 2 (Water/Fishing): *Abyssal Angler / Dread Catfish Matriarch* (Chum Bomb)
  - Tier 2.5 (Tech): *Skullcrane Overlord* (Signal Beacon)
  - Tier 3 (Night/Silver): *The Crimson Sovereign* (Silver Blood Chalice)
  - Tier 3.5 (Cosmic): *Starbound Core* (Star Core at Meteorite crater)
  - Tier 4 (Overworld/Dragonscale): *Overworld Dragon Miniboss* (e.g. a territorial Ancient/Cinder Wyvern or Drake roosting over Badlands/Deserts/Mountains — or summoned at a Dragon Fossil — giving a direct combat path to Ancient Dragon Scales & Dragonbone without only blind-mining fossils or killing the Ender Dragon)
