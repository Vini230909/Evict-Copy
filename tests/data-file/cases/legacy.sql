-- A database as an old version of the plugin left it: players still with the four columns of removed features
-- and without the eight counters and ratings, duel_matches with its first ten columns, no player_names,
-- user_version 0. Three matches: alice beats bob twice, bob beats alice once.
-- One statement per line; every moment is below 10000 and another number.
CREATE TABLE players (uuid TEXT PRIMARY KEY,last_name TEXT NOT NULL,first_seen_ms INTEGER NOT NULL,last_seen_ms INTEGER NOT NULL,total_playtime_ms INTEGER NOT NULL DEFAULT 0,ffa_playtime_ms INTEGER NOT NULL DEFAULT 0,ffa_played INTEGER NOT NULL DEFAULT 0,ffa_won INTEGER NOT NULL DEFAULT 0,ranked_playtime_ms INTEGER NOT NULL DEFAULT 0);
CREATE TABLE duel_matches (id INTEGER PRIMARY KEY AUTOINCREMENT, played_at_ms INTEGER NOT NULL, winner_uuid TEXT NOT NULL, winner_name TEXT NOT NULL, loser_uuid TEXT NOT NULL, loser_name TEXT NOT NULL, winner_elo_before INTEGER NOT NULL DEFAULT 0, winner_elo_after INTEGER NOT NULL DEFAULT 0, loser_elo_before INTEGER NOT NULL DEFAULT 0, loser_elo_after INTEGER NOT NULL DEFAULT 0);
INSERT INTO players (uuid, last_name, first_seen_ms, last_seen_ms, total_playtime_ms, ffa_playtime_ms, ffa_played, ffa_won, ranked_playtime_ms) VALUES ('uuid-alice', 'Alice', 1001, 1002, 3600000, 5, 6, 7, 8);
INSERT INTO players (uuid, last_name, first_seen_ms, last_seen_ms, total_playtime_ms) VALUES ('uuid-bob', 'Bob', 1003, 1004, 1800000);
INSERT INTO duel_matches (played_at_ms, winner_uuid, winner_name, loser_uuid, loser_name, winner_elo_before, winner_elo_after, loser_elo_before, loser_elo_after) VALUES (2001, 'uuid-alice', 'Alice', 'uuid-bob', 'Bob', 1000, 1016, 1000, 984);
INSERT INTO duel_matches (played_at_ms, winner_uuid, winner_name, loser_uuid, loser_name, winner_elo_before, winner_elo_after, loser_elo_before, loser_elo_after) VALUES (2002, 'uuid-alice', 'Alice', 'uuid-bob', 'Bob', 1016, 1031, 984, 969);
INSERT INTO duel_matches (played_at_ms, winner_uuid, winner_name, loser_uuid, loser_name, winner_elo_before, winner_elo_after, loser_elo_before, loser_elo_after) VALUES (2003, 'uuid-bob', 'Bob', 'uuid-alice', 'Alice', 969, 987, 1031, 1013);
PRAGMA user_version = 0;
