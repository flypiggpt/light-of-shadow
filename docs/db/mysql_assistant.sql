CREATE TABLE IF NOT EXISTS assistant_session (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL UNIQUE,
    user_id VARCHAR(64) NOT NULL,
    INDEX idx_assistant_current (user_id, seq)
);
CREATE TABLE IF NOT EXISTS assistant_turn (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    client_turn_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    scene_id VARCHAR(64),
    request_hash VARCHAR(64) NOT NULL,
    user_text TEXT NOT NULL,
    reply TEXT NOT NULL,
    UNIQUE (session_id, client_turn_id),
    FOREIGN KEY (session_id) REFERENCES assistant_session(session_id)
);

CREATE TABLE IF NOT EXISTS user_memory (
    user_id VARCHAR(64) NOT NULL,
    name VARCHAR(64) NOT NULL,
    content VARCHAR(240) NOT NULL,
    scope VARCHAR(12) NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (user_id,name)
);
