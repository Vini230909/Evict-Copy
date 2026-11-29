// The hub, three rounds: a full round that ends early with /over, a round won by taking every core, and the
// start of a third. Seed 42 puts alice on hex (0,3), bob on (7,5), carol on (0,8), dave on (6,0), erin on
// (6,8) and frank on (0,0); the hexes named below follow from that.
// Who goes out how in round 1: frank by his only core (alice claims him), erin by surrender (nobody), carol by
// surrender after losing a core (dave), dave and erin by two attackers in turn (alice, the last), alice and
// frank by surrender while holding three claims (nobody), grace by Fallen while holding one (nobody).

// ---------------------------------------------------------------- round 1: joins

R.step("alice joins", function () { R.join("alice"); });
R.step("bob joins", function () { R.join("bob"); });
R.step("carol joins", function () { R.join("carol"); });
R.step("dave joins", function () { R.join("dave"); });
R.step("erin joins", function () { R.join("erin"); });
R.step("frank joins", function () { R.join("frank"); });

R.step("bob leaves", function () { R.leave("bob"); });
R.step("bob comes back under another name", function () { R.join("bob", "bobby"); });

R.step("an account is locked, then joins", function () {
    R.lock("mallory");
    R.join("mallory");
});
R.step("the locked account types a command", function () { R.say("mallory", "/time"); });

R.step("/time, /die in the first ten minutes, /over too early, /invite with nothing to show", function () {
    R.say("alice", "/time");
    R.say("alice", "/die");
    R.say("bob", "/over");
    R.say("carol", "/invite");
});

// A paused stretch early in the round. Two more follow: one after "round time" has taken the paused time back to
// zero, and a pause that is still on when the round changes. The round's two pause clocks are then both set, and
// the next round must begin with both at zero.
R.step("the console pauses the game", function () { R.console("pause on"); });
R.step("/time while the game is paused", function () { R.say("alice", "/time"); });
R.step("the console lets the game run again", function () { R.console("pause off"); });

R.step("alice and carol each take a Fallen core", function () {
    R.destroy([0, 4], "alice");
    R.destroy([1, 8], "carol");
});

R.step("the questions", function () {
    R.questions();
    R.unitQuestions("alice");
    R.unitQuestions("bob");
});

R.step("minute ten", function () { R.minuteTen(); });

// ---------------------------------------------------------------- round 1: teams go out

R.step("alice destroys frank's only core", function () { R.destroy([0, 0], "alice"); });
R.step("frank leaves", function () { R.leave("frank"); });
R.step("frank comes back", function () { R.join("frank"); });
R.step("/invite from both sides: the claimed player, the leader, the leader lets him in", function () {
    R.say("frank", "/invite");
    R.say("alice", "/invite");
    R.say("alice", "/invite 1");
    R.say("frank", "/invite");
    R.say("frank", "/die");
});

R.step("the round is at minute ten: round time 601, console round", function () {
    R.console("round time 601");
    R.console("round");
    R.console("round time");
});

// "round time" took the paused time back to zero. A second stretch, so that it is set again when the round changes.
R.step("the console pauses the game a second time", function () { R.console("pause on"); });
R.step("and lets it run again", function () { R.console("pause off"); });

// Her core stands without health when the surrender removes it: only the capture switch keeps that removal
// from being taken for a capture.
R.step("erin surrenders with no core lost, her own core without health", function () {
    R.withoutHealth(R.hexesOf("erin"));
    R.say("erin", "/die");
    R.healthBack();
});
R.step("erin leaves and comes back", function () {
    R.leave("erin");
    R.join("erin");
});
R.step("erin, Fallen and free, asks two teams; dave lets her in", function () {
    R.say("erin", "/invite");
    R.say("erin", "/invite x");
    R.say("erin", "/invite 9");
    R.say("erin", "/invite 4");
    R.say("erin", "/invite 2");
    R.say("erin", "/invite");
    R.say("bob", "/invite");
    R.say("dave", "/invite");
    R.say("dave", "/invite 1");
    R.say("bob", "/invite");
});

R.step("dave destroys the core carol took", function () { R.destroy([1, 8], "dave"); });
R.step("carol, who lost a core to dave, surrenders", function () { R.say("carol", "/die"); });

R.step("dave's team is destroyed by two others in turn: first bob", function () { R.destroy([1, 8], "bob"); });
R.step("then alice takes its last core", function () { R.destroy([6, 0], "alice"); });
R.step("alice looks at her claims", function () {
    R.say("alice", "/invite");
    R.questions();
});

R.step("alice, whose team holds three claims, surrenders with nobody to claim it", function () { R.say("alice", "/die"); });

// ---------------------------------------------------------------- round 1: the capture switch, the early end

// The hex grace is given loses its Fallen core on purpose: again only the switch keeps that from being a capture.
R.step("grace joins while every Fallen core stands without health", function () {
    R.withoutHealth(R.hexesOf(14));
    R.join("grace");
    R.healthBack();
});
R.step("heidi joins", function () { R.join("heidi"); });

R.step("grace destroys heidi's only core; bob takes half of all cores at once", function () {
    R.destroy(R.hexesOf("heidi")[0], "grace");
    var fallen = R.hexesOf(14);
    for (var i = 0; i < 29; i++) R.destroy(fallen[i], "bob");
});

R.step("/over is refused: for bob while a rival stands, for a Fallen player while no team qualifies", function () {
    R.say("bob", "/over");
    R.say("alice", "/over");
    R.say("grace", "/invite");
    R.questions();
});

R.step("Fallen destroys both cores of grace's team, which holds a claim: nobody claims it", function () {
    var hers = R.hexesOf("grace");
    for (var i = 0; i < hers.length; i++) R.destroy(hers[i], 14);
});

R.step("dave, erin, frank, grace and heidi leave", function () {
    R.leave("dave");
    R.leave("erin");
    R.leave("frank");
    R.leave("grace");
    R.leave("heidi");
});

R.step("the console pauses the game again", function () { R.console("pause on"); });

R.step("/over by a Fallen player ends the round for bob while the game is paused; the next seed is set", function () {
    R.say("alice", "/over");
    R.console("oregen seed 777");
}, R.nextRound);

// ---------------------------------------------------------------- round 2

R.step("round 2: everyone has the new world", function () { R.confirmAll(); }, R.everyoneNoted);

R.step("the locked account is freed from the console", function () { R.console("free mallory"); });

R.step("the questions again", function () {
    R.questions();
    R.unitQuestions("carol");
});

// bob's core falls first, so the first capture to be judged puts his team out and wins the round in one go:
// the round is decided before any new core stands, and carol and mallory are never told they are out.
R.step("alice takes every other core at once, bob's first", function () {
    var others = R.hexesOf("bob").concat(R.hexesOf("carol"), R.hexesOf("mallory"), R.hexesOf(14));
    for (var i = 0; i < others.length; i++) R.destroy(others[i], "alice");
}, R.roundOver);

// Seed 55 gives 55 hexes with a core where 42 and 777 give 61: a count left over from the round before shows.
R.step("the next seed is set; the next round begins on a map with fewer hexes", function () {
    R.console("oregen seed 55");
}, R.nextRound);

// ---------------------------------------------------------------- round 3

R.step("round 3: everyone has the new world", function () { R.confirmAll(); }, R.everyoneNoted);

R.step("console round", function () { R.console("round"); });

R.play("hub-round");
