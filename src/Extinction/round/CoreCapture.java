// Taking a core: the five seconds the hex stands empty, the wipe, and the new core.
package Extinction.round;

import Extinction.round.Hexes.HexSlot;

import arc.util.Log;
import arc.util.Time;
import arc.Events;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.game.Team;
import mindustry.world.Block;
import mindustry.world.Tile;
import mindustry.world.blocks.storage.CoreBlock.CoreBuild;
import mindustry.game.EventType.TileChangeEvent;
import mindustry.game.EventType.TilePreChangeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// A capture takes real time, and nothing here waits by blocking: each step does its work and schedules the next.
//   handleCoreChange     now      a core changed - was it a death, and who took it?
//   startCapture         now      mark the hex as being captured
//   captureClearHex      +1 tick  wipe the hex, attrition, decide elimination and victory
//   replaceCapturedCore  +5 s     wipe again, place the Core Shard; retries every 60 ticks while the center is blocked
// captureStepValid() is the one test whether a step still belongs to the live capture.
// From outside: Elimination calls placeCore (a surrender gives Fallen its cores back) and explodeCore (a
// surrendered team's buildings go); Teams calls clearBuildingsInHex (a new start hex is wiped first).
public final class CoreCapture {

    /**
     * Captures intentionally do not complete instantly. The empty center is
     * visible for a few seconds before the attacker's small Core Shard appears.
     */
    private static final float CAPTURE_DELAY_TICKS = 5f * 60f;

    // The capture wipe follows the core's range: every synthetic building whose center is within 40 tiles of
    // the destroyed core goes, the overlap with a neighbouring hex included. Core range, not build range.
    private static final int CAPTURE_CLEAR_RADIUS = 40;
    private static final int CAPTURE_CLEAR_RADIUS_SQUARED =
            CAPTURE_CLEAR_RADIUS * CAPTURE_CLEAR_RADIUS;

    // How long the explosion takes to fade outward, in ticks (a third of a second). Nearest the core first,
    // the outermost ring last: a whole base killed in one tick desynced clients.
    private static final float EXPLOSION_FADE_TICKS = 20f;

    // Placing the new core can fail for a moment (something back on the center tile, a floor change still
    // settling), so it is retried: an abandoned hex stays coreless, and the attacker's units standing in it
    // would take range attrition at once. Until a core stands, the hex stays the attacker's.
    private static final int MAX_REPLACEMENT_RETRIES = 10;
    private static final float REPLACEMENT_RETRY_DELAY_TICKS = 60f;

    private final RoundTime roundTime;
    private final Hexes hexes;
    private Elimination elimination;
    private RoundEnd roundEnd;
    boolean suppressCoreChangeEvents = false;

    // pre-changing detector
    private final HashMap<Integer, CoreBuild> prechanged =
            new HashMap<>();

    public CoreCapture(RoundTime roundTime, Hexes hexes) {
        this.roundTime = roundTime;
        this.hexes = hexes;
    }

    public void setElimination(Elimination elimination) {
        this.elimination = elimination;
    }

    public void setRoundEnd(RoundEnd roundEnd) {
        this.roundEnd = roundEnd;
    }

    // The two tile events around a core that falls: noted without health before the change, handed on after it.
    public void install(Attrition attrition) {
        Events.on(TilePreChangeEvent.class, tilePreChangeEvent -> {
            if (!(tilePreChangeEvent.tile.build instanceof CoreBuild coreBuild)) {
                return;
            }
            if (coreBuild.health > 0f) {
                return;
            }

            prechanged.put(tilePreChangeEvent.tile.pos(), coreBuild);
        });

        Events.on(TileChangeEvent.class, tileChangeEvent -> {
            CoreBuild coreBuild = prechanged.remove(tileChangeEvent.tile.pos());
            if (coreBuild == null) {
                return;
            }

            handleCoreChange(coreBuild, attrition);
        });
    }

    // One capture, carried through the delayed steps: the hex, who owned the core, who destroyed it, and the
    // serial of the round it belongs to.
    private record Capture(HexSlot hex, Team defender, Team attacker, long serial, Attrition attrition) {
    }

    public void handleCoreChange(CoreBuild core, Attrition attrition) {
        if (
                !roundTime.isRoundActiveForSystems()
                        || isCaptureSuppressed()
                        || core == null
                        || core.tile == null
        ) {
            return;
        }

        // Find the hex by the core's footprint, not its origin tile: the 4x4
        // Foundation anchors one tile off-center, so a plain tile match would
        // miss an upgraded core. A core covering no hex center is ignored.
        HexSlot hex = hexes.slotForCore(core);
        if (hex == null) {
            return;
        }

        Team defender = core.team;
        Team attacker = validCaptureAttacker(core.lastDamage, defender);
        long serial = roundTime.roundSerial();

        if (core.health <= 0f) {
            // The core is already gone: start the capture now.
            startCapture(new Capture(hex, defender, attacker, serial, attrition));
            return;
        }

        // The event can fire one tick before the core is actually removed. Wait
        // a tick, re-read the center tile, and only then decide whether it was
        // really a death (and who the final attacker was).
        Time.run(0f, () -> {
            if (!roundTime.isRoundActiveForSystems() || serial != roundTime.roundSerial()) {
                return;
            }

            Tile centre = Vars.world.tile(hex.x, hex.y);

            if (centre != null && centre.build instanceof CoreBuild live) {
                if (live.health > 0f) {
                    return; // the core survived: this was not a capture
                }
                startCapture(new Capture(
                        hex, live.team, validCaptureAttacker(live.lastDamage, live.team), serial, attrition));
            } else {
                startCapture(new Capture(hex, defender, attacker, serial, attrition));
            }
        });
    }

    // step 1 (now): mark the hex as being captured, then schedule the cleanup.
    private void startCapture(Capture c) {
        if (c.hex.extinct || c.hex.capturing) {
            return;
        }

        c.hex.capturing = true;
        c.hex.pendingCaptureTeamId = c.attacker.id;

        if (c.attacker != c.defender) {
            hexes.updateMaximumOwnedHexes(c.attacker.id);
        }

        Log.info(
                "[EvictMapGenerator] Core destroyed at hex (@,@). defender=#@ attacker=#@. Clearing buildings and placing a Core Shard in 5 seconds.",
                c.hex.col, c.hex.row, c.defender.id, c.attacker.id
        );

        // Wait one tick so the vanilla removal of the old core finishes first.
        Time.run(0f, () -> captureClearHex(c));
    }

    // step 2 (+1 tick): wipe the hex, apply attrition, judge the round.
    private void captureClearHex(Capture c) {
        if (!captureStepValid(c)) {
            return;
        }

        if (c.attacker != c.defender) {
            elimination.recordCoreDestruction(c.defender, c.attacker);
        }

        int removed = explodeCore(c.hex.x, c.hex.y, true, null);
        c.attrition.onCoreCaptured(c.hex.x, c.hex.y);

        Log.info(
                "[EvictMapGenerator] Cleared @ synthetic buildings from hex (@,@).",
                removed, c.hex.col, c.hex.row
        );

        // Ownership is already the attacker's now, so elimination and victory
        // are decided HERE and must not wait the 5 seconds for the shard.
        if (c.attacker != c.defender) {
            elimination.eliminateIfOut(c.defender, c.attacker);
        }

        roundEnd.checkVictory();

        if (!roundTime.isRoundActiveForSystems()) {
            Log.info("[EvictMapGenerator] Final capture resolved the round before replacement Core Shard placement.");
            return;
        }

        Log.info(
                "[EvictMapGenerator] Waiting 5 seconds for team #@ Core Shard at captured hex (@,@).",
                c.attacker.id, c.hex.col, c.hex.row
        );

        Time.run(CAPTURE_DELAY_TICKS, () -> replaceCapturedCore(c, 0));
    }

    // step 3 (+5 s): wipe again (anti-abuse), place the shard, retry if blocked.
    // Reschedules itself every 60 ticks while the center tile stays blocked,
    // keeping the hex the attacker's and attrition-protected, until it works or gives up.
    private void replaceCapturedCore(Capture c, int attempt) {
        if (!captureStepValid(c)) {
            return;
        }

        if (attempt == 0) {
            if (Vars.world.tile(c.hex.x, c.hex.y) == null) {
                Log.err("[EvictMapGenerator] Cannot finish capture: missing center tile for hex (@,@).", c.hex.col, c.hex.row);
                c.hex.capturing = false;
                return;
            }

            // Second wipe: remove anything built during the 5-second empty-core
            // window so the delay cannot be abused. Instant (no fade), but still
            // leaves rebuild blueprints like the first wipe.
            int wiped = explodeCore(c.hex.x, c.hex.y, false, null);
            Log.info(
                    "[EvictMapGenerator] Removed @ synthetic buildings built or remaining during the 5-second capture window at hex (@,@).",
                    wiped, c.hex.col, c.hex.row
            );
        }

        if (placeCore(c.hex, Blocks.coreShard, c.attacker, "capture")) {
            // Do not clear the shard's items: a team's cores share one inventory,
            // so clearing it would wipe the attacker's resources from every core.
            c.hex.ownerTeamId = c.attacker.id;
            c.hex.pendingCaptureTeamId = c.attacker.id;
            c.hex.capturing = false;

            Log.info(
                    "[EvictMapGenerator] Capture complete at hex (@,@): team #@ -> team #@ with a Core Shard and no bonus items.@",
                    c.hex.col, c.hex.row, c.defender.id, c.attacker.id,
                    attempt > 0 ? " (after " + attempt + " retr(y/ies))" : ""
            );
            return;
        }

        // Center tile still blocked: keep the hex the attacker's and retry.
        if (attempt < MAX_REPLACEMENT_RETRIES) {
            Log.warn(
                    "[EvictMapGenerator] Capture at hex (@,@): replacement Core Shard for team #@ not verified on attempt @/@; retrying in @ ticks.",
                    c.hex.col, c.hex.row, c.attacker.id, attempt + 1, MAX_REPLACEMENT_RETRIES, (int) REPLACEMENT_RETRY_DELAY_TICKS
            );
            Time.run(REPLACEMENT_RETRY_DELAY_TICKS, () -> replaceCapturedCore(c, attempt + 1));
            return;
        }

        // Gave up after all retries: leave the hex unowned so it can't block victory.
        c.hex.ownerTeamId = Team.derelict.id;
        c.hex.pendingCaptureTeamId = Team.derelict.id;
        c.hex.capturing = false;

        Log.err(
                "[EvictMapGenerator] Capture at hex (@,@) could not place a verified Core Shard for team #@ after @ attempts. The hex is now unowned so it cannot block victory as a phantom core. See the placement diagnostics above for what blocked the center tile.",
                c.hex.col, c.hex.row, c.attacker.id, MAX_REPLACEMENT_RETRIES + 1
        );
    }

    // The shared guard for every delayed step: the round is still live, this
    // callback belongs to the round it was scheduled in (not a regenerated round
    // reusing the same hex), and the hex is still mid-capture.
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private boolean captureStepValid(Capture c) {
        return roundTime.isRoundActiveForSystems()
                && c.serial == roundTime.roundSerial()
                && c.hex.capturing;
    }

    private Team validCaptureAttacker(Team lastDamage, Team defender) {
        if (
                lastDamage == null
                        || lastDamage == Team.derelict
                        || lastDamage == defender
        ) {
            return defender;
        }

        return lastDamage;
    }

    public boolean isCaptureSuppressed() {
        return suppressCoreChangeEvents;
    }

    public void setCaptureSuppressed(boolean suppressed) {
        suppressCoreChangeEvents = suppressed;
    }

    // ----- hex building cleanup (for start-hex setup) -----

    // Removes every player-built structure in a hex. Teams calls it when a new personal team is put on a
    // Fallen hex, so anything raised there is gone before the start schematic and its core land.
    int clearBuildingsInHex(HexSlot hex) {
        List<Tile> centersToRemove = new ArrayList<>();

        for (Tile tile : Vars.world.tiles) {
            if (
                    tile != null
                            && tile.build != null
                            && tile.isCenter()
                            && tile.synthetic()
                            && belongsToCaptureHex(tile.x, tile.y, hex)
            ) {
                centersToRemove.add(tile);
            }
        }

        for (Tile tile : centersToRemove) {
            if (
                    tile.build != null
                            && tile.isCenter()
                            && tile.synthetic()
            ) {
                tile.removeNet();
            }
        }

        return centersToRemove.size();
    }

    // ----- outward core "explosion" (server-driven destruction) -----

    // Destroys every synthetic building that is not a core within CAPTURE_CLEAR_RADIUS, and returns how many.
    // A real kill(), not removeNet: only then each client keeps the blueprint the owner rebuilds from.
    // fade spreads the removals outward over EXPLOSION_FADE_TICKS - a team's whole base in one tick desynced
    // clients; without it they all go in this tick (a capture's second wipe).
    // onlyTeam keeps a surrender from wiping a neighbour's buildings; null clears every team's, as a capture wants.
    // Cores are never removed here, so the fade needs no event switch: no removal can be taken for a capture.
    int explodeCore(int centerX, int centerY, boolean fade, Team onlyTeam) {
        List<Tile> targets = new ArrayList<>();

        for (int dx = -CAPTURE_CLEAR_RADIUS; dx <= CAPTURE_CLEAR_RADIUS; dx++) {
            for (int dy = -CAPTURE_CLEAR_RADIUS; dy <= CAPTURE_CLEAR_RADIUS; dy++) {
                if (dx * dx + dy * dy > CAPTURE_CLEAR_RADIUS_SQUARED) {
                    continue;
                }

                Tile tile = Vars.world.tile(centerX + dx, centerY + dy);

                if (isExplodableBuilding(tile, onlyTeam)) {
                    targets.add(tile);
                }
            }
        }

        if (targets.isEmpty()) {
            return 0;
        }

        if (!fade) {
            for (Tile tile : targets) {
                killBuilding(tile);
            }
            return targets.size();
        }

        // Bucket the buildings by distance-from-center so each ring is removed a
        // little later, rippling outward. Guarded by the round serial so a fade
        // left in flight cannot touch a regenerated map.
        long serial = roundTime.roundSerial();
        Map<Integer, List<Tile>> tilesByStep = new HashMap<>();

        for (Tile tile : targets) {
            int step = fadeStep(tile.x - centerX, tile.y - centerY);
            tilesByStep.computeIfAbsent(step, ignored -> new ArrayList<>()).add(tile);
        }

        for (Map.Entry<Integer, List<Tile>> entry : tilesByStep.entrySet()) {
            List<Tile> ring = entry.getValue();

            Time.run(entry.getKey(), () -> {
                if (!roundTime.isRoundActiveForSystems() || serial != roundTime.roundSerial()) {
                    return;
                }

                for (Tile tile : ring) {
                    if (isExplodableBuilding(tile, onlyTeam)) {
                        killBuilding(tile);
                    }
                }
            });
        }

        return targets.size();
    }

    private boolean isExplodableBuilding(Tile tile, Team onlyTeam) {
        return tile != null
                && tile.build != null
                && tile.isCenter()
                && tile.synthetic()
                && !(tile.build instanceof CoreBuild)
                && (onlyTeam == null || tile.build.team == onlyTeam);
    }

    /**
     * The fade bucket (a tick offset) for a building at offset ({@code dx},
     * {@code dy}) from the explosion center: 0 at the core, up to
     * {@link #EXPLOSION_FADE_TICKS} at the edge of {@link #CAPTURE_CLEAR_RADIUS}.
     */
    private int fadeStep(int dx, int dy) {
        double distance = Math.sqrt((double) dx * dx + (double) dy * dy);
        int step = (int) Math.round(distance / CAPTURE_CLEAR_RADIUS * EXPLOSION_FADE_TICKS);
        return Math.max(0, Math.min((int) EXPLOSION_FADE_TICKS, step));
    }

    // A real kill(), as a turret's would be: only that makes each client keep the rebuild blueprint.
    // A silent removeNet leaves none, so it cannot be used here.
    private void killBuilding(Tile tile) {
        tile.build.kill();
    }

    private boolean belongsToCaptureHex(int tileX, int tileY, HexSlot candidate) {
        long dx = tileX - candidate.x;
        long dy = tileY - candidate.y;
        return dx * dx + dy * dy <= CAPTURE_CLEAR_RADIUS_SQUARED;
    }

    // ----- core placement (shared with surrender's Fallen-core restore) -----

    // Places a core on a hex's center and checks that it stands; false when it does not. Two tries: a setNet
    // does not always stick the first time. The event switch is down meanwhile: this placement is no capture.
    // The center tile must be clear already - both callers wipe the hex first.
    boolean placeCore(HexSlot slot, Block coreBlock, Team coreTeam, String reason) {
        if (
                slot == null
                        || coreBlock == null
                        || coreTeam == null
                        || coreTeam == Team.derelict
        ) {
            return false;
        }

        Tile centerTile = Vars.world.tile(slot.x, slot.y);

        if (centerTile == null) {
            Log.err(
                    "[EvictMapGenerator] Cannot place @ core: missing center tile for hex (@,@).",
                    reason, slot.col, slot.row
            );
            return false;
        }

        boolean previousSuppression = isCaptureSuppressed();
        setCaptureSuppressed(true);

        try {
            for (int attempt = 0; attempt < 2; attempt++) {
                CoreMarkerFloor.place(centerTile.x, centerTile.y);
                centerTile.setNet(coreBlock, coreTeam, 0);

                if (hasExpectedCore(slot, coreBlock, coreTeam)) {
                    return true;
                }
            }
        } finally {
            setCaptureSuppressed(previousSuppression);
        }

        Log.err(
                "[EvictMapGenerator] Failed to verify @ core at hex (@,@), tile (@,@), expected @ for team #@. The hex will not count as owned. Center tile now holds block=@ floor=@ build=@ buildTeam=@.",
                reason,
                slot.col,
                slot.row,
                slot.x,
                slot.y,
                coreBlock.name,
                coreTeam.id,
                centerTile.block() == null ? "null" : centerTile.block().name,
                centerTile.floor() == null ? "null" : centerTile.floor().name,
                centerTile.build == null || centerTile.build.block == null
                        ? "none"
                        : centerTile.build.block.name,
                centerTile.build == null || centerTile.build.team == null
                        ? "none"
                        : "#" + centerTile.build.team.id
        );

        return false;
    }

    private boolean hasExpectedCore(HexSlot slot, Block coreBlock, Team coreTeam) {
        Tile centerTile = Vars.world.tile(slot.x, slot.y);

        return centerTile != null
                && centerTile.block() == coreBlock
                && centerTile.build instanceof CoreBuild core
                && core.team == coreTeam;
    }

    public static final class CoreMarkerFloor {

        private static final int MARKER_RADIUS = 1;

        private CoreMarkerFloor() {
        }

        public static void place(int centerX, int centerY) {
            for (
                    int y = centerY - MARKER_RADIUS;
                    y <= centerY + MARKER_RADIUS;
                    y++
            ) {
                for (
                        int x = centerX - MARKER_RADIUS;
                        x <= centerX + MARKER_RADIUS;
                        x++
                ) {
                    Tile tile = Vars.world.tile(x, y);

                    if (tile != null) {
                        tile.setFloorNet(Blocks.snow, Blocks.air);
                    }
                }
            }
        }
    }
}
