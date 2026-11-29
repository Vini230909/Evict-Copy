// A match server, Teams: alice and bob against carol and dave. The second of each pair joins the first's team.

R.step("alice joins; the gate freezes the game", function () {
    R.join("alice");
}, R.sawLog("Duel worker paused the match"));

R.step("bob joins his team mate's team", function () {
    R.join("bob");
}, R.sawLog("Duel worker paused the match"));

R.step("carol joins and claims the second team's hex", function () {
    R.join("carol");
}, R.sawLog("Duel worker paused the match"));

R.step("dave joins his team mate's team: everyone is here, the match starts", function () {
    R.join("dave");
}, R.matchIs("running"));

R.step("the questions", function () {
    R.questions();
    R.unitQuestions("bob");
});

R.step("dave, not the leader, surrenders: a team of two is out at once and the other wins", function () {
    R.say("dave", "/die");
    R.file("result.properties");
}, R.matchIs("finished"));

R.play("match-teams");
