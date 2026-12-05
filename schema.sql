CREATE TABLE IF NOT EXISTS modpacks (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    api_key TEXT,
    auto_reset_weekly INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL DEFAULT (unixepoch() * 1000)
);

CREATE TABLE IF NOT EXISTS leaderboard (
    modpack_id TEXT NOT NULL,
    player_uuid TEXT NOT NULL,
    player_name TEXT NOT NULL,
    damage REAL NOT NULL,
    snapshot_json TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (modpack_id, player_uuid)
);

CREATE INDEX IF NOT EXISTS idx_leaderboard_modpack_damage
    ON leaderboard (modpack_id, damage DESC, created_at ASC);
