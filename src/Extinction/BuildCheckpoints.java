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

public final class BuildCheckpoints {
    private static final ObjectSet<UnitType> T3_UNITS = ObjectSet.with(
        UnitTypes.fortress, UnitTypes.quasar, UnitTypes.spiroct, UnitTypes.zenith,
        UnitTypes.mega, UnitTypes.bryde, UnitTypes.cyerce);

    private final TeamManager teamManager;
    private final ObjectMap<Integer, Queue<Step>> buildOrders = new ObjectMap<Integer, Queue<Step>>();

    public BuildCheckpoints(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    public void scheduleDomeRush(Team team) {
        teamManager.messageTeam(team, Text.of()
            .accent("Checkpoint notification enabled.")
            .str());

        if (!buildOrders.containsKey(team.id)) buildOrders.put(team.id, new Queue<Step>());
        Queue<Step> queue = buildOrders.get(team.id);
        queue.addLast(new BlockStep(Blocks.blastDrill, "First airblast"));
        queue.addLast(new BlockStep(Blocks.differentialGenerator, "Differential generator"));
        queue.addLast(new UnitStep(ObjectSet.with(UnitTypes.poly), "Polies"));
        queue.addLast(new BlockStep(Blocks.overdriveDome, "Overdrive dome"));
        queue.addLast(new UnitStep(T3_UNITS, "T3"));
    }

    public void popStep(Team team) {
        buildOrders.get(team.id).removeFirst().announce(team);
    }

    public void handleBlockBuilt(BlockBuildEndEvent e) {
        if (e.breaking)
            return; //skip block breaking
        
        if (!buildOrders.containsKey(e.team.id)) return;
        Queue<Step> queue = buildOrders.get(e.team.id);
        if (queue.isEmpty()) return;
        
        Step step = queue.first();
        if (step instanceof BlockStep blockStep && blockStep.block == e.tile.block()) {
            popStep(e.team);
        }
    }

    public void handleUnitCreated(UnitCreateEvent e) {
        Team team = e.unit.team;
        if (!buildOrders.containsKey(team.id)) return;
        Queue<Step> queue = buildOrders.get(team.id);
        if (queue.isEmpty()) return;

        Step step = queue.first();
        if (step instanceof UnitStep unitStep && unitStep.units.contains(e.unit.type)) {
            popStep(team);
        }
    }

    public void handleTeamCreated(Team team) {
        scheduleDomeRush(team);
    }

    private class Step {
        private final String name;

        public Step(String name) {
            this.name = name;
        }

        public void announce(Team team) {
            // TODO: checkpoint highscores or even world records?
            teamManager.messageTeam(team, Text.of()
                    .accent(name + " completed in ")
                    .white(RoundTime.formatDuration(teamManager.roundRuntimeMillis()))
                    .str());
        }
    }

    private class BlockStep extends Step {
        private final Block block;

        public BlockStep(Block block, String name) {
            super(name);
            this.block = block;
        }
    }

    private class UnitStep extends Step {
        private final ObjectSet<UnitType> units;

        public UnitStep(ObjectSet<UnitType> units, String name) {
            super(name);
            this.units = units;
        }
    }
}
