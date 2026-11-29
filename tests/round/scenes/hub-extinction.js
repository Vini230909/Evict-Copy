// The hub, Extinction: a round the wave ends for Fallen, a round it ends for the team at the centre, and what
// its last line would say for a team. Seed 42 has room for nine teams; the tenth player finds no safe hex.

// ---------------------------------------------------------------- round 1: nobody holds the centre

R.step("alice joins", function () { R.join("alice"); });
R.step("bob joins", function () { R.join("bob"); });
R.step("carol joins", function () { R.join("carol"); });
R.step("six more join, the map is full", function () {
    R.join("dave");
    R.join("erin");
    R.join("frank");
    R.join("grace");
    R.join("heidi");
    R.join("ivan");
});
R.step("judy joins and finds no safe hex", function () { R.join("judy"); });

function warnings(count) {
    return function () { return R.waveWarnings() == count; };
}

R.step("ten minutes before Extinction: round time 4800", function () { R.console("round time 4800"); }, warnings(1));
R.step("five minutes before: round time 5100", function () { R.console("round time 5100"); }, warnings(2));
R.step("one minute before: round time 5340", function () { R.console("round time 5340"); }, warnings(3));
R.step("Extinction begins: round time 5400", function () { R.console("round time 5400"); }, R.waveRunning);

R.step("the wave eats the map; every team is consumed and Fallen wins", function () {
    R.hurryWave();
}, R.roundOver);

R.step("the next seed is set; the next round begins", function () { R.console("oregen seed 777"); }, R.nextRound);

// ---------------------------------------------------------------- round 2: alice holds the centre

R.step("round 2: everyone has the new world", function () { R.confirmAll(); }, R.everyoneNoted);

// ivan's team now holds a claim on bob. Seed 777 puts ivan on (2,4), beside the centre: his is the last team the
// wave takes, so nothing after it tidies the invites - when nobody claims ivan, bob's claim must be dropped.
R.step("alice takes the centre core, ivan destroys bob's only core", function () {
    R.destroy([3, 4], "alice");
    R.destroy(R.hexesOf("bob")[0], "ivan");
});

// No core is put without health in the wave's way here, as the plan had it: it would show nothing. The wave
// declares a hex extinct before it touches the hex's core, and the core of an extinct hex is no capture either way.
R.step("Extinction begins at once: the three warnings a tick apart, then the wave", function () {
    R.console("round time 5400");
}, R.waveRunning);

R.step("the wave eats the map; alice holds the last hex and wins", function () {
    R.hurryWave();
}, R.roundOver);

// Seed 3 gives 59 hexes with a core where 42 and 777 give 61: a count left over from the round before shows.
R.step("the next seed is set; the next round begins on a map with fewer hexes", function () {
    R.console("oregen seed 3");
}, R.nextRound);

// ---------------------------------------------------------------- round 3: the wave's last line

R.step("round 3: everyone has the new world", function () { R.confirmAll(); }, R.everyoneNoted);

// Play cannot reach this: the wave judges the round when its last ring of hexes dies, and a team at the
// centre has won by then. So what the wave's last line calls is asked directly.
R.step("what the wave's last line does with a team at the centre, asked directly", function () {
    R.emit("  ask finishExtinction(#" + R.team("alice").id + ") = " + R.ask("finishExtinction", [R.team("alice")]));
}, R.roundOver);

R.play("hub-extinction");
