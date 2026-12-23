CREATE TABLE IF NOT EXISTS `user` (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_no VARCHAR(32) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(40) NOT NULL,
    nickname VARCHAR(40) NOT NULL DEFAULT '',
    campus VARCHAR(60) NOT NULL DEFAULT '',
    dorm_building VARCHAR(80) NOT NULL DEFAULT '',
    trust_score INT NOT NULL DEFAULT 60,
    role VARCHAR(16) NOT NULL DEFAULT 'USER',
    avatar MEDIUMBLOB NULL,
    avatar_mime VARCHAR(40) NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY xyb_uk_user_student_no (student_no),
    KEY xyb_idx_user_role_enabled (role, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    seller_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    description TEXT NOT NULL,
    price DECIMAL(12,2) NOT NULL,
    category VARCHAR(40) NOT NULL,
    campus VARCHAR(60) NOT NULL,
    image_name VARCHAR(180) NULL,
    image_data MEDIUMBLOB NULL,
    status TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY xyb_idx_item_filter (status, campus, category, created_at),
    KEY xyb_idx_item_seller (seller_id, created_at),
    CONSTRAINT xyb_fk_item_seller FOREIGN KEY (seller_id) REFERENCES `user`(id),
    CONSTRAINT xyb_ck_item_price CHECK (price > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS purchase_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(40) NOT NULL,
    item_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    escrow_status TINYINT NOT NULL DEFAULT 0,
    pay_version INT NOT NULL DEFAULT 0,
    cancel_reason VARCHAR(255) NULL,
    paid_at DATETIME NULL,
    settled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY xyb_uk_order_no (order_no),
    KEY xyb_idx_order_buyer (buyer_id, created_at),
    KEY xyb_idx_order_seller (seller_id, created_at),
    KEY xyb_idx_order_item (item_id, status),
    CONSTRAINT xyb_fk_order_item FOREIGN KEY (item_id) REFERENCES item(id),
    CONSTRAINT xyb_fk_order_buyer FOREIGN KEY (buyer_id) REFERENCES `user`(id),
    CONSTRAINT xyb_fk_order_seller FOREIGN KEY (seller_id) REFERENCES `user`(id),
    CONSTRAINT xyb_ck_order_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS delegate_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_no VARCHAR(40) NOT NULL,
    publisher_id BIGINT NOT NULL,
    runner_id BIGINT NULL,
    title VARCHAR(80) NOT NULL,
    description TEXT NOT NULL,
    pickup_location VARCHAR(120) NOT NULL,
    delivery_location VARCHAR(120) NOT NULL,
    campus VARCHAR(60) NOT NULL,
    category VARCHAR(40) NOT NULL,
    reward DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    status TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    escrow_status TINYINT NOT NULL DEFAULT 0,
    pay_version INT NOT NULL DEFAULT 0,
    deadline DATETIME NULL,
    cancel_reason VARCHAR(255) NULL,
    accepted_at DATETIME NULL,
    picked_at DATETIME NULL,
    delivered_at DATETIME NULL,
    completed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY xyb_uk_task_no (task_no),
    KEY xyb_idx_task_hall (status, campus, category, created_at),
    KEY xyb_idx_task_publisher (publisher_id, created_at),
    KEY xyb_idx_task_runner (runner_id, created_at),
    CONSTRAINT xyb_fk_task_publisher FOREIGN KEY (publisher_id) REFERENCES `user`(id),
    CONSTRAINT xyb_fk_task_runner FOREIGN KEY (runner_id) REFERENCES `user`(id),
    CONSTRAINT xyb_ck_task_reward CHECK (reward >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS wallet (
    user_id BIGINT PRIMARY KEY,
    balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    frozen DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    version INT NOT NULL DEFAULT 0,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT xyb_fk_wallet_user FOREIGN KEY (user_id) REFERENCES `user`(id),
    CONSTRAINT xyb_ck_wallet_balance CHECK (balance >= 0),
    CONSTRAINT xyb_ck_wallet_frozen CHECK (frozen >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS wallet_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    biz_type VARCHAR(40) NOT NULL,
    biz_id BIGINT NOT NULL,
    balance_change DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    frozen_change DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    balance_after DECIMAL(14,2) NOT NULL,
    frozen_after DECIMAL(14,2) NOT NULL,
    remark VARCHAR(180) NOT NULL DEFAULT '',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY xyb_uk_wallet_idempotent (user_id, biz_type, biz_id),
    KEY xyb_idx_wallet_log_user (user_id, id),
    CONSTRAINT xyb_fk_wallet_log_user FOREIGN KEY (user_id) REFERENCES `user`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS trust_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    delta INT NOT NULL,
    score_after INT NOT NULL,
    reason VARCHAR(180) NOT NULL,
    biz_type VARCHAR(40) NOT NULL,
    biz_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY xyb_uk_trust_idempotent (user_id, biz_type, biz_id),
    KEY xyb_idx_trust_log_user (user_id, id),
    CONSTRAINT xyb_fk_trust_log_user FOREIGN KEY (user_id) REFERENCES `user`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    biz_type VARCHAR(16) NOT NULL,
    biz_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    content VARCHAR(500) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY xyb_idx_message_biz (biz_type, biz_id, id),
    CONSTRAINT xyb_fk_message_sender FOREIGN KEY (sender_id) REFERENCES `user`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS complaint (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    complainant_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,
    biz_type VARCHAR(16) NOT NULL,
    biz_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    evidence VARCHAR(500) NOT NULL DEFAULT '',
    status TINYINT NOT NULL DEFAULT 0,
    decision VARCHAR(16) NULL,
    valid TINYINT(1) NULL,
    handle_note VARCHAR(500) NULL,
    handled_by BIGINT NULL,
    handled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY xyb_idx_complaint_status (status, created_at),
    KEY xyb_idx_complaint_user (complainant_id, created_at),
    CONSTRAINT xyb_fk_complaint_user FOREIGN KEY (complainant_id) REFERENCES `user`(id),
    CONSTRAINT xyb_fk_complaint_target FOREIGN KEY (target_user_id) REFERENCES `user`(id),
    CONSTRAINT xyb_fk_complaint_handler FOREIGN KEY (handled_by) REFERENCES `user`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    operator_id BIGINT NOT NULL,
    action VARCHAR(60) NOT NULL,
    target_type VARCHAR(40) NOT NULL,
    target_id BIGINT NOT NULL,
    detail VARCHAR(500) NOT NULL DEFAULT '',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY xyb_idx_audit_created (created_at),
    CONSTRAINT xyb_fk_audit_operator FOREIGN KEY (operator_id) REFERENCES `user`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
