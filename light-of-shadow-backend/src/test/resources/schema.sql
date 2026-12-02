-- H2（MODE=MySQL）测试库结构：与 docs/db/*.sql 同构，去掉 MySQL 专有子句
CREATE TABLE IF NOT EXISTS sys_user (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  username VARCHAR(64) NOT NULL,
  email VARCHAR(128) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  nickname VARCHAR(64) NOT NULL,
  avatar_url VARCHAR(512) NOT NULL DEFAULT '',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  role VARCHAR(32) NOT NULL DEFAULT 'USER',
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_sys_user_username ON sys_user (username);
CREATE UNIQUE INDEX IF NOT EXISTS uk_sys_user_email ON sys_user (email);

CREATE TABLE IF NOT EXISTS sys_refresh_token (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  token_hash CHAR(64) NOT NULL,
  expires_at TIMESTAMP(3) NOT NULL,
  revoked TINYINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_sys_refresh_token_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_sys_refresh_token_hash ON sys_refresh_token (token_hash);

CREATE TABLE IF NOT EXISTS product (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  description TEXT,
  price_cent INT NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  cover_url VARCHAR(1024) NOT NULL DEFAULT '',
  merchant_id VARCHAR(64) NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_product_merchant FOREIGN KEY (merchant_id) REFERENCES sys_user (id)
);

CREATE TABLE IF NOT EXISTS cart_item (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  product_id VARCHAR(64) NOT NULL,
  quantity INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_cart_item_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_cart_item_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_cart_item_user_product ON cart_item (user_id, product_id);

CREATE TABLE IF NOT EXISTS shop_order (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  order_no VARCHAR(64) NOT NULL,
  user_id VARCHAR(64) NOT NULL,
  address_id VARCHAR(64) DEFAULT NULL,
  remark VARCHAR(255) DEFAULT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING_PAYMENT',
  total_cent INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_shop_order_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_shop_order_no ON shop_order (order_no);

CREATE TABLE IF NOT EXISTS shop_order_item (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id VARCHAR(64) NOT NULL,
  product_id VARCHAR(64) NOT NULL,
  product_name VARCHAR(255) NOT NULL,
  unit_price_cent INT NOT NULL,
  quantity INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_shop_order_item_order FOREIGN KEY (order_id) REFERENCES shop_order (id) ON DELETE CASCADE,
  CONSTRAINT fk_shop_order_item_product FOREIGN KEY (product_id) REFERENCES product (id)
);

CREATE TABLE IF NOT EXISTS user_address (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  receiver_name VARCHAR(64) NOT NULL,
  phone VARCHAR(32) NOT NULL,
  detail VARCHAR(255) NOT NULL,
  is_default TINYINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE IF NOT EXISTS sg_session (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  entry VARCHAR(32) NOT NULL DEFAULT 'shop',
  source VARCHAR(32) NOT NULL DEFAULT 'app',
  locale VARCHAR(16) NOT NULL DEFAULT 'zh-CN',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  welcome_message VARCHAR(512) NOT NULL DEFAULT '',
  summary TEXT,
  last_intent TEXT,
  recommendations_json TEXT,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE IF NOT EXISTS sg_feedback (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  session_id VARCHAR(64) NOT NULL,
  message_id VARCHAR(64) DEFAULT NULL,
  rating INT NOT NULL,
  feedback VARCHAR(500) DEFAULT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);
CREATE INDEX IF NOT EXISTS idx_sg_feedback_session ON sg_feedback (session_id);

CREATE TABLE IF NOT EXISTS sg_message (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  session_id VARCHAR(64) NOT NULL,
  role VARCHAR(16) NOT NULL,
  content_type VARCHAR(16) NOT NULL DEFAULT 'text',
  content TEXT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE IF NOT EXISTS proactive_event (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  type VARCHAR(32) NOT NULL,
  dedupe_key VARCHAR(128) NOT NULL,
  ref_id VARCHAR(64) NOT NULL,
  payload_json TEXT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  action_id VARCHAR(32) DEFAULT NULL,
  session_id VARCHAR(64) DEFAULT NULL,
  proposed_at TIMESTAMP(3) DEFAULT NULL,
  resolved_at TIMESTAMP(3) DEFAULT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_proactive_dedupe ON proactive_event (dedupe_key);
CREATE INDEX IF NOT EXISTS idx_proactive_user_status ON proactive_event (user_id, status, created_at);
CREATE INDEX IF NOT EXISTS idx_proactive_type_status ON proactive_event (type, status, created_at);

CREATE TABLE IF NOT EXISTS proactive_pref (
  user_id VARCHAR(64) NOT NULL,
  type VARCHAR(32) NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (user_id, type)
);

ALTER TABLE proactive_event ADD COLUMN IF NOT EXISTS proposal_json TEXT;
CREATE TABLE IF NOT EXISTS assistant_session (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL UNIQUE,
    user_id VARCHAR(64) NOT NULL,
    INDEX idx_assistant_current (user_id, seq)
);
CREATE TABLE IF NOT EXISTS assistant_turn (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    client_turn_id VARCHAR(64) NOT NULL,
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
