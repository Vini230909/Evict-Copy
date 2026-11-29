// A match server, FFA: alice, bob and carol each on their own; dave is not in the handshake and watches.
// Start hexes stand one hex closer here: seed 42 puts alice on (0,3), bob on (0,1), carol on (7,5).

R.step("alice joins; the gate freezes the game", function () {
    R.join("alice");
}, R.sawLog("Duel worker paused the match"));

R.step("bob joins; two of three, the game freezes again", function () {
    R.join("bob");
}, R.sawLog("Duel worker paused the match"));

R.step("dave, who is not in the match, joins as a spectator", function () { R.join("dave"); });

R.step("carol joins: everyone is here, the countdown runs, the match starts", function () {
    R.join("carol");
}, R.matchIs("running"));

R.step("/over on a match server, the questions", function () {
    R.say("alice", "/over");
    R.questions();
    R.unitQuestions("bob");
});

R.step("carol surrenders: her hex gets a Fallen core back, she is a spectator now", function () {
    R.say("carol", "/die");
});

R.step("bob, still in play, leaves: the match pauses", function () { R.leave("bob"); });
R.step("bob comes back: the match goes on", function () { R.join("bob"); });
R.step("carol, who is out, leaves: no pause", function () { R.leave("carol"); });

R.step("alice destroys bob's core: he is out, she wins with Fallen cores standing", function () {
    R.destroy([0, 1], "alice");
}, R.matchIs("finished"));

R.step("the result the hub will read", function () { R.file("result.properties"); });

R.play("match-ffa");
