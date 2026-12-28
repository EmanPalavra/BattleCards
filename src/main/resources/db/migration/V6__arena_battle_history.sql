-- Completed matches are immutable snapshots. A renamed or deleted deck does not rewrite history.
CREATE TABLE arena_battles (
    match_id uuid PRIMARY KEY,
    account_id bigint NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    deck_id bigint NOT NULL CHECK (deck_id > 0),
    deck_name varchar(48) NOT NULL,
    rival_name varchar(48) NOT NULL,
    difficulty varchar(12) NOT NULL CHECK (difficulty IN ('EASY','NORMAL','HARD','EXPERT')),
    outcome varchar(12) NOT NULL CHECK (outcome IN ('VICTORY','DEFEAT','DRAW')),
    starting_hp integer NOT NULL CHECK (starting_hp > 0),
    player_hp integer NOT NULL CHECK (player_hp >= 0 AND player_hp <= starting_hp),
    rival_hp integer NOT NULL CHECK (rival_hp >= 0 AND rival_hp <= starting_hp),
    rounds integer NOT NULL CHECK (rounds > 0),
    duration_seconds bigint NOT NULL CHECK (duration_seconds >= 0),
    deployments integer NOT NULL CHECK (deployments >= 0),
    attacks integer NOT NULL CHECK (attacks >= 0),
    reward integer NOT NULL CHECK (reward >= 0 AND (reward = 0 OR outcome = 'VICTORY')),
    completed_at timestamp(6) with time zone NOT NULL,
    reason varchar(48) NOT NULL
);

CREATE INDEX arena_battles_account_date_idx ON arena_battles(account_id, completed_at DESC, match_id DESC);
CREATE INDEX arena_battles_account_filter_idx ON arena_battles(account_id, outcome, difficulty, completed_at DESC);
CREATE INDEX arena_battles_reward_day_idx ON arena_battles(account_id, completed_at) WHERE reward > 0;
