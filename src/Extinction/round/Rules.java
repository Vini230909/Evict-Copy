// Game rules: the state rules and banned blocks set at every PlayEvent, the one-time turret and core-unit damage tweaks, and console 'corecap'.
package Extinction.round;

import Extinction.matches.MatchMode;
import Extinction.round.TeamManager;

import arc.struct.ObjectMap;
import arc.util.Log;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.content.UnitTypes;
import mindustry.entities.bullet.BulletType;
import mindustry.game.Team;
import mindustry.type.UnitType;
import mindustry.type.Weapon;
import mindustry.world.Block;
import mindustry.world.blocks.defense.turrets.ContinuousLiquidTurret;
import mindustry.world.blocks.defense.turrets.ContinuousTurret;
import mindustry.world.blocks.defense.turrets.ItemTurret;
import mindustry.world.blocks.defense.turrets.LiquidTurret;
import mindustry.world.blocks.defense.turrets.PowerTurret;

import java.util.HashSet;
import java.util.Set;

public final class Rules {

    // Building-fired bullets deal this share of their damage to buildings.
    private static final float BVB_DAMAGE_MULTIPLIER = 0.1f;

    // Bullet damage is content, shared by every map: scaled once per process.
    private static boolean damageApplied = false;

    // Console 'corecap': the most one call may add, and what all calls have added in this process.
    private static final int MAX_CORECAP_INCREMENT = 10000;
    private static int extraCoreCapPerCore = 0;

    private Rules() {
    }

    public static void apply() {
        applyStateRules();
        applyBannedBlocks();
        if (damageApplied) return;
        applyBuildingDamage();
        applyCoreUnitDamage();
        damageApplied = true;

        Log.info("[EvictMapGenerator] Applied rules.");
    }

    private static void applyStateRules() {
        // -Dgod-mode=true gives every team cheats and infinite resources, for development.
        boolean isGodMode = System.getProperty("god-mode", "false").equals("true");
        if (isGodMode) Log.info("God Mode enabled");
        Vars.state.rules.allowEditRules = isGodMode;
        Vars.state.rules.infiniteResources = isGodMode;
        Vars.state.rules.waveTimer = false;
        Vars.state.rules.waveSending = false;
        Vars.state.rules.waves = false;
        Vars.state.rules.winWave = 0;
        Vars.state.rules.pvp = true;
        Vars.state.rules.pvpAutoPause = false; // (we implement our own)
        Vars.state.rules.canGameOver = false;
        Vars.state.rules.reactorExplosions = false;
        Vars.state.rules.possessionAllowed = true; // TODO: find a way to disallow possession
        Vars.state.rules.unitDamageMultiplier = 0.5f;
        Vars.state.rules.unitCrashDamageMultiplier = 0.0f;
        Vars.state.rules.disableWorldProcessors = true;
        Vars.state.rules.logicUnitBuild = false; // processors may not run "ucontrol build"
        Vars.state.rules.blockDamageMultiplier = 0.5f;
        Vars.state.rules.buildSpeedMultiplier = 1.4f;
        Vars.state.rules.unitBuildSpeedMultiplier = 1.0f;
        Vars.state.rules.cleanupDeadTeams = false;

        // Neoplastic ships with no unit cap and a player can roll its id; see docs/GAMEPLAY.md, Teams.
        Team.neoplastic.ignoreUnitCap = false;

        for (Team team : Team.all) {
            Vars.state.rules.teams.get(team).cheat = isGodMode;
            Vars.state.rules.teams.get(team).fillItems = isGodMode;
            Vars.state.rules.teams.get(team).infiniteResources = isGodMode;
        }

        Vars.state.rules.defaultTeam = TeamManager.FALLEN_TEAM;
        Vars.state.rules.loadout.clear();
    }

    private static void applyBannedBlocks() {
        Vars.state.rules.bannedBlocks.clear();

        Vars.state.rules.bannedBlocks.add(Blocks.ripple);
        Vars.state.rules.bannedBlocks.add(Blocks.foreshadow);
        Vars.state.rules.bannedBlocks.add(Blocks.scrapWall);
        Vars.state.rules.bannedBlocks.add(Blocks.scrapWallLarge);
        Vars.state.rules.bannedBlocks.add(Blocks.scrapWallHuge);
        Vars.state.rules.bannedBlocks.add(Blocks.scrapWallGigantic);
        Vars.state.rules.bannedBlocks.add(Blocks.microProcessor);
        Vars.state.rules.bannedBlocks.add(Blocks.logicProcessor);
        Vars.state.rules.bannedBlocks.add(Blocks.hyperProcessor);
        Vars.state.rules.bannedBlocks.add(Blocks.memoryCell);
        Vars.state.rules.bannedBlocks.add(Blocks.memoryBank);
    }

    // What a match mode changes on top of the rules above; apply resets them, so this runs after it.
    public static void applyMatchMode(MatchMode mode) {
        if (mode.infiniteResources()) {
            Vars.state.rules.infiniteResources = true;
        }

        // A sandbox is a build room: nothing is banned there, processors included.
        if (mode.noBlockBans()) {
            Vars.state.rules.bannedBlocks.clear();
        }
    }

    // Console 'corecap <n>': n more unit cap per core, for the cores standing now and every core still to come.
    public static void addCoreCap(String[] args) {
        final int additional;

        try {
            additional = Integer.parseInt(args[0]);
        } catch (NumberFormatException exception) {
            Log.err("Core-cap increment must be a whole number.");
            return;
        }

        if (additional <= 0 || additional > MAX_CORECAP_INCREMENT) {
            Log.info("Core-cap increment must be between 1 and " + MAX_CORECAP_INCREMENT + ".");
            return;
        }

        /*
         * Vanilla calculates the final cap from the base rule plus the team's
         * accumulated per-building modifiers. Increase all three vanilla core
         * blocks for future captures and adjust already existing cores once.
         */
        Blocks.coreShard.unitCapModifier += additional;
        Blocks.coreFoundation.unitCapModifier += additional;
        Blocks.coreNucleus.unitCapModifier += additional;

        for (Team team : Team.all) {
            int existingCoreCount = team.data().cores.size;
            if (existingCoreCount > 0) {
                team.data().unitCap += existingCoreCount * additional;
            }
        }

        Vars.state.rules.unitCapVariable = true;
        extraCoreCapPerCore += additional;

        Log.info("Added " + additional + " unit cap per core. Total added bonus per core: " + extraCoreCapPerCore + ".");
    }

    // Every turret's bullets do BVB_DAMAGE_MULTIPLIER of their damage to buildings.
    private static void applyBuildingDamage() {
        Set<BulletType> visited = new HashSet<>();
        for (Block block : Vars.content.blocks()) {
            if (block instanceof ItemTurret turret)
                scaleAmmoTypes(BVB_DAMAGE_MULTIPLIER, turret.ammoTypes, visited);
            else if (block instanceof LiquidTurret turret)
                scaleAmmoTypes(BVB_DAMAGE_MULTIPLIER, turret.ammoTypes, visited);
            else if (block instanceof ContinuousLiquidTurret turret)
                scaleAmmoTypes(BVB_DAMAGE_MULTIPLIER, turret.ammoTypes, visited);
            else if (block instanceof PowerTurret turret)
                scaleBulletDamage(BVB_DAMAGE_MULTIPLIER, turret.shootType, visited);
            else if (block instanceof ContinuousTurret turret)
                scaleBulletDamage(BVB_DAMAGE_MULTIPLIER, turret.shootType, visited);
        }
    }

    // Vanilla core units keep building and mining but deal no combat damage.
    private static void applyCoreUnitDamage() {
        Set<BulletType> visited = new HashSet<>();
        disableUnitDamage(UnitTypes.alpha, visited);
        disableUnitDamage(UnitTypes.beta, visited);
        disableUnitDamage(UnitTypes.gamma, visited);
    }

    private static void disableUnitDamage(UnitType unit, Set<BulletType> visited) {
        for (Weapon weapon : unit.weapons)
            disableBulletDamage(weapon.bullet, visited);
    }

    private static void disableBulletDamage(BulletType bullet, Set<BulletType> visited) {
        if (bullet == null || !visited.add(bullet)) return;
        bullet.damage = 0f;
        bullet.splashDamage = 0f;
        bullet.lightningDamage = 0f;
        bullet.buildingDamageMultiplier = 0f;

        disableBulletDamage(bullet.fragBullet, visited);
        disableBulletDamage(bullet.intervalBullet, visited);
        disableBulletDamage(bullet.lightningType, visited);
    }

    private static void scaleAmmoTypes(float multiplier, ObjectMap<?, BulletType> ammoTypes, Set<BulletType> visited) {
        for (BulletType bullet : ammoTypes.values()) scaleBulletDamage(multiplier, bullet, visited);
    }

    private static void scaleBulletDamage(float multiplier, BulletType bullet, Set<BulletType> visited) {
        if (bullet == null || !visited.add(bullet)) return;
        bullet.buildingDamageMultiplier *= multiplier;

        scaleBulletDamage(multiplier, bullet.fragBullet, visited);
        scaleBulletDamage(multiplier, bullet.intervalBullet, visited);
        scaleBulletDamage(multiplier, bullet.lightningType, visited);
    }
}
