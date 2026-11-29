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
    private static final ObjectSet<UnitType> T3_UNITS = ObjectSet.with(
            UnitTypes.fortress, UnitTypes.quasar, UnitTypes.spiroct, UnitTypes.zenith,
            UnitTypes.mega, UnitTypes.bryde, UnitTypes.cyerce);

    private final TeamManager teamManager;
    private final ObjectMap<Integer, Queue<Step>> buildOrders = new ObjectMap<Integer, Queue<Step>>();

    private ObjectMap<Integer, Text> completedStepsLog = new ObjectMap<Integer, Text>();

    public BuildCheckpoints(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    // TODO: more build orders
    public void scheduleDomeRush(Team team) {
        if (!buildOrders.containsKey(team.id))
            buildOrders.put(team.id, new Queue<Step>());
        completedStepsLog.put(team.id, Text.of());
        Queue<Step> queue = buildOrders.get(team.id);
        queue.addLast(new BlockStep(Blocks.blastDrill, "First airblast"));
        queue.addLast(new BlockStep(Blocks.differentialGenerator, "Differential generator"));
        queue.addLast(new UnitStep(ObjectSet.with(UnitTypes.poly), "Polies"));
        queue.addLast(new BlockStep(Blocks.overdriveDome, "Overdrive dome"));
        queue.addLast(new UnitStep(T3_UNITS, "T3"));
    }

    public void showCheckpoints(Player player) {
        Text log = completedStepsLog.get(player.team().id, Text.of()); // player might not have been registered yet
        if (log.str().length() > 0) {
            player.sendMessage(log.str());
        } else {
            player.sendMessage(Text.of().accent("No build steps completed yet!").str());
        }
    }

    public void popStep(Team team) {
        announce(team, buildOrders.get(team.id).removeFirst());
    }

    public void handleBlockBuilt(BlockBuildEndEvent e) {
        if (e.breaking)
            return; // skip block breaking

        if (!buildOrders.containsKey(e.team.id))
            scheduleDomeRush(e.team);

        Queue<Step> queue = buildOrders.get(e.team.id);
        if (queue.isEmpty())
            return;

        Step step = queue.first();
        if (step instanceof BlockStep blockStep && blockStep.block == e.tile.block()) {
            popStep(e.team);
        }
    }

    public void handleUnitCreated(UnitCreateEvent e) {
        Team team = e.unit.team;
        if (!buildOrders.containsKey(team.id))
            return;
        Queue<Step> queue = buildOrders.get(team.id);
        if (queue.isEmpty())
            return;

        Step step = queue.first();
        if (step instanceof UnitStep unitStep && unitStep.units.contains(e.unit.type)) {
            popStep(team);
        }
    }

    public void handleTeamCreated(Team team) {
        scheduleDomeRush(team);
    }

    private void announce(Team team, Step step) {
        // TODO: checkpoint highscores or even world records?
        Text newLog = completedStepsLog.get(team.id);
        newLog = newLog
                .accent(step.name() + ": ")
                .white(RoundTime.formatDuration(teamManager.roundRuntimeMillis()))
                .add("\n");
        completedStepsLog.put(team.id, newLog);
    }

    private interface Step {
        String name();
    }

    private record BlockStep(Block block, String name) implements Step {
    }

    private record UnitStep(ObjectSet<UnitType> units, String name) implements Step {
    }

}
