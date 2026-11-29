// A match server, 1v1: alice against bob, carol watches. The handshake names alice and bob (compare.ps1).
// The game stands still while the start gate waits, so a step that begins a pause waits for the log line of it.

// alice's first capture falls into the eighteen ticks before the gate freezes the game: her team is the only
// one yet, Fallen's cores do not count on a match server, and still the match must not be won - it takes two.
R.step("alice joins and takes a Fallen core before the gate freezes the game", function () {
    R.join("alice");
    R.destroy([0, 4], "alice");
}, R.sawLog("Duel worker paused the match"));

R.step("bob joins: everyone is here, the countdown begins", function () {
    R.join("bob");
}, R.sawLog("Duel worker paused the match"));

R.step("carol joins as a spectator while the countdown runs; the match starts", function () {
    R.join("carol");
}, R.both(R.matchIs("running"), R.noCapture));

R.step("/over and /invite on a match server, the questions", function () {
    R.say("alice", "/over");
    R.say("carol", "/invite");
    R.say("carol", "/die");
    R.questions();
});

R.step("bob surrenders: his hex goes to nobody and alice has won", function () {
    R.say("bob", "/die");
    R.file("result.properties");
}, R.matchIs("finished"));

R.play("match-1v1");
