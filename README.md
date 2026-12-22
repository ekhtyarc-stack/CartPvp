# Cart PvP (client-side Fabric mod, Minecraft 26.2)

Press one key (default **V**, change it in Options > Controls > Key Binds > Cart PvP) while aiming at a block:
1. places a rail on that block (or uses the rail you are aiming at),
2. places a TNT minecart on it,
3. lights it with flint and steel,
4. shoots: a loaded crossbow instantly, otherwise your bow (drawn for `bowChargeTicks`).

Needs in your hotbar: rail, TNT minecart, flint and steel, and a bow (with arrows) or a loaded crossbow.
Settings: `.minecraft/config/cartpvp.json` (`bowChargeTicks`, `actionDelayTicks`, `shoot`).

Install: Fabric Loader for 26.2 + Fabric API, then put the jar in `.minecraft/mods`.
Only use it on servers where this kind of mod is allowed.
