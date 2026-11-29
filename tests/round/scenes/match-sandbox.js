// A match server, Sandbox: alice owns the room, bob and carol come as guests. No gate, and no victory ever.

R.step("alice joins her sandbox", function () { R.join("alice"); });
R.step("bob joins as a guest", function () { R.join("bob"); }, R.everyoneRemembered);
R.step("carol joins as a guest", function () { R.join("carol"); }, R.everyoneRemembered);

R.step("bob asks with /invite, alice lets him in", function () {
    R.say("bob", "/invite");
    R.say("bob", "/invite 1");
    R.say("alice", "/invite");
    R.say("alice", "/invite 1");
    R.say("alice", "/invite");
});

R.step("alice takes a Fallen core: one team, Fallen does not count, and still nobody has won", function () {
    R.destroy([0, 4], "alice");
});

R.step("/die by a guest who was let in, and by one who was not; the questions", function () {
    R.say("bob", "/die");
    R.say("carol", "/die");
    R.questions();
});

R.step("alice ends the sandbox with /die", function () {
    R.say("alice", "/die");
    R.file("result.properties");
}, R.matchIs("finished"));

R.play("match-sandbox");
