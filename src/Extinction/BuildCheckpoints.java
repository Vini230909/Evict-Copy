package Extinction;

import Extinction.core.text.Text;
import Extinction.round.TeamManager;
import arc.struct.*;
import mindustry.content.*;
import mindustry.game.EventType.BlockBuildEndEvent;
import mindustry.game.EventType.UnitCreateEvent;
import mindustry.game.Team;
import mindustry.type.UnitType;
import mindustry.world.Block;
import mindustry.gen.Player;

public final class BuildCheckpoints {
    private static final Seq<ObjectSet<UnitType>> unitGroups = new Seq<>();

    private final TeamManager teamManager;
    private final ObjectMap<Integer, ObjectSet<Step>> buildOrders = new ObjectMap<Integer, ObjectSet<Step>>();
    private final ObjectMap<Step, String> stepNames = new ObjectMap<Step, String>();

    private ObjectMap<Integer, Text> completedStepsLog = new ObjectMap<Integer, Text>();

    public BuildCheckpoints(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    private void addUnitGroup(ObjectSet<UnitType> units) {
        unitGroups.add(units);
    }

    private Integer getUnitGroup(UnitType unit) {
        int groupIndex = 0;
        for (ObjectSet<UnitType> group : unitGroups) {
            if (group.contains(unit)) {
                return groupIndex;
            }
            groupIndex++;
        }

        return -1;
    }

    private void addStep(Step step, String name, Team team) {
        stepNames.put(step, name);
        buildOrders.get(team.id).add(step);
    }

    // TODO: more build orders
    public void scheduleDomeRush(Team team) {
        if (!buildOrders.containsKey(team.id)) {
            buildOrders.put(team.id, new ObjectSet<Step>());
            completedStepsLog.put(team.id, Text.of());
        }
        addStep(new BlockStep(Blocks.blastDrill), "Airblast", team);
        addStep(new UnitStep(UnitTypes.poly), "Polies", team);
        addStep(new BlockStep(Blocks.plastaniumCompressor), "Plastanium", team);
        addStep(new BlockStep(Blocks.surgeSmelter), "Surge alloy", team);
        addStep(new BlockStep(Blocks.siliconCrucible), "Crucible", team);
        addStep(new BlockStep(Blocks.overdriveDome), "Overdrive Dome", team);

        addStep(new UnitGroupStep(unitGroups.size), "Offensive T2", team);
        addUnitGroup(ObjectSet.with(
                UnitTypes.atrax, UnitTypes.mace));

        addStep(new UnitGroupStep(unitGroups.size), "T3", team);
        addUnitGroup(ObjectSet.with(
                UnitTypes.fortress, UnitTypes.quasar, UnitTypes.spiroct, UnitTypes.zenith,
                UnitTypes.mega, UnitTypes.bryde, UnitTypes.cyerce));

        addStep(new UnitGroupStep(unitGroups.size), "T4", team);
        addUnitGroup(ObjectSet.with(
                UnitTypes.scepter, UnitTypes.vela, UnitTypes.arkyid, UnitTypes.antumbra,
                UnitTypes.quad, UnitTypes.sei, UnitTypes.aegires));

        addStep(new UnitGroupStep(unitGroups.size), "T5", team);
        addUnitGroup(ObjectSet.with(
                UnitTypes.reign, UnitTypes.corvus, UnitTypes.toxopid, UnitTypes.eclipse,
                UnitTypes.oct, UnitTypes.omura, UnitTypes.navanax));
    }

    public void showCheckpoints(Player player) {
        Text log = completedStepsLog.get(player.team().id, Text.of()); // player might not have been registered yet
        if (log.str().length() > 0) {
            player.sendMessage(log.str());
        } else {
            player.sendMessage(Text.of().accent("No build steps completed yet!").str());
        }
    }

    public void checkForStep(Step checkStep, Team team) {
        if (!buildOrders.containsKey(team.id))
            scheduleDomeRush(team);

        ObjectSet<Step> steps = buildOrders.get(team.id);
        Step step = steps.get(checkStep);

        if (step != null) {
            steps.remove(step);
            announce(team, step);
        }
    }

    public void handleBlockBuilt(BlockBuildEndEvent e) {
        if (e.breaking)
            return; // skip block breaking

        checkForStep(new BlockStep(e.tile.block()), e.team);
    }

    public void handleUnitCreated(UnitCreateEvent e) {
        checkForStep(new UnitStep(e.unit.type), e.unit.team);
        checkForStep(new UnitGroupStep(getUnitGroup(e.unit.type)), e.unit.team);
    }

    public void handleTeamCreated(Team team) {
        scheduleDomeRush(team);
    }

    private void announce(Team team, Step step) {
        // TODO: checkpoint highscores or even world records?
        Text newLog = completedStepsLog.get(team.id);
        newLog = newLog
                .accent(stepNames.get(step) + ": ")
                .white(RoundTime.formatDuration(teamManager.roundRuntimeMillis()))
                .add("\n");
        completedStepsLog.put(team.id, newLog);
    }

    private interface Step {
    }

    private record BlockStep(Block block) implements Step {
    }

    private record UnitStep(UnitType unit) implements Step {
    }

    private record UnitGroupStep(Integer group) implements Step {
    }

}
