CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    nickname VARCHAR(64),
    phone VARCHAR(24),
    avatar VARCHAR(500),
    openid VARCHAR(128),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    token_version INT NOT NULL DEFAULT 0,
    super_admin TINYINT NOT NULL DEFAULT 0,
    last_login_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_app_user_username_role UNIQUE (username, role),
    CONSTRAINT uk_app_user_openid_role UNIQUE (openid, role)
);

CREATE TABLE IF NOT EXISTS merchant (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    shop_name VARCHAR(100) NOT NULL,
    logo VARCHAR(500),
    cover VARCHAR(500),
    description VARCHAR(1000),
    contact_name VARCHAR(64),
    contact_phone VARCHAR(24),
    province VARCHAR(64),
    city VARCHAR(64),
    district VARCHAR(64),
    address VARCHAR(255),
    latitude DECIMAL(10,6),
    longitude DECIMAL(10,6),
    business_license VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    reject_reason VARCHAR(500),
    notice VARCHAR(500),
    business_hours VARCHAR(64),
    delivery_fee DECIMAL(10,2) NOT NULL DEFAULT 3.00,
    min_order_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    packing_fee DECIMAL(10,2) NOT NULL DEFAULT 1.00,
    rating DECIMAL(3,2) NOT NULL DEFAULT 5.00,
    monthly_sales INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_merchant_account UNIQUE (account_id)
);

CREATE TABLE IF NOT EXISTS merchant_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    merchant_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ON',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    merchant_id BIGINT NOT NULL,
    category_id BIGINT,
    name VARCHAR(100) NOT NULL,
    image VARCHAR(500),
    description VARCHAR(1000),
    price DECIMAL(10,2) NOT NULL,
    original_price DECIMAL(10,2),
    stock INT NOT NULL DEFAULT 999,
    sales INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ON',
    sort INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS product_spec_group (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    required_flag TINYINT NOT NULL DEFAULT 1,
    multiple_flag TINYINT NOT NULL DEFAULT 0,
    sort INT NOT NULL DEFAULT 0,
    created_at DATETIME,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS product_spec_option (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    price_delta DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    sort INT NOT NULL DEFAULT 0,
    default_flag TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS product_addon (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    sort INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ON',
    created_at DATETIME,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS coupon (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    merchant_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    threshold DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    discount DECIMAL(4,2),
    max_discount DECIMAL(10,2),
    total INT NOT NULL DEFAULT 100,
    received INT NOT NULL DEFAULT 0,
    used INT NOT NULL DEFAULT 0,
    start_time DATETIME,
    end_time DATETIME,
    valid_days INT,
    per_limit INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'ON',
    share_code VARCHAR(32) NOT NULL,
    description VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_coupon_share_code UNIQUE (share_code)
);

CREATE TABLE IF NOT EXISTS user_coupon (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    coupon_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNUSED',
    order_id BIGINT,
    expire_time DATETIME,
    used_time DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_user_coupon UNIQUE (coupon_id, user_id)
);

CREATE TABLE IF NOT EXISTS user_address (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    receiver VARCHAR(64) NOT NULL,
    phone VARCHAR(24) NOT NULL,
    province VARCHAR(64),
    city VARCHAR(64),
    district VARCHAR(64),
    detail VARCHAR(255) NOT NULL,
    label VARCHAR(20),
    default_flag TINYINT NOT NULL DEFAULT 0,
    latitude DECIMAL(10,6),
    longitude DECIMAL(10,6),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS cart_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    merchant_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    spec_option_ids VARCHAR(255),
    addon_ids VARCHAR(255),
    spec_text VARCHAR(500),
    addon_text VARCHAR(500),
    unit_price DECIMAL(10,2) NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    config_key VARCHAR(64) NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_cart_config UNIQUE (user_id, product_id, config_key)
);

CREATE TABLE IF NOT EXISTS biz_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    merchant_id BIGINT NOT NULL,
    rider_id BIGINT,
    status VARCHAR(24) NOT NULL,
    delivery_type VARCHAR(20) NOT NULL DEFAULT 'DELIVERY',
    receiver_name VARCHAR(64),
    receiver_phone VARCHAR(24),
    receiver_address VARCHAR(500),
    address_json TEXT,
    product_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    packing_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    delivery_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    coupon_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    pay_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    user_coupon_id BIGINT,
    coupon_name VARCHAR(100),
    remark VARCHAR(500),
    pickup_code VARCHAR(8),
    pay_type VARCHAR(20),
    pay_time DATETIME,
    transaction_id VARCHAR(128),
    estimated_delivery_time DATETIME,
    accepted_at DATETIME,
    ready_at DATETIME,
    delivering_at DATETIME,
    completed_at DATETIME,
    cancelled_at DATETIME,
    cancel_reason VARCHAR(255),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_biz_order_no UNIQUE (order_no)
);

CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT,
    product_name VARCHAR(100) NOT NULL,
    product_image VARCHAR(500),
    spec_text VARCHAR(500),
    addon_text VARCHAR(500),
    unit_price DECIMAL(10,2) NOT NULL,
    quantity INT NOT NULL,
    total_price DECIMAL(10,2) NOT NULL,
    snapshot_json TEXT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS rider (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    phone VARCHAR(24) NOT NULL,
    id_card_no VARCHAR(32),
    id_card_front VARCHAR(500),
    id_card_back VARCHAR(500),
    vehicle_type VARCHAR(32),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    online TINYINT NOT NULL DEFAULT 0,
    rating DECIMAL(3,2) NOT NULL DEFAULT 5.00,
    order_count INT NOT NULL DEFAULT 0,
    reject_reason VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_rider_account UNIQUE (account_id)
);

CREATE TABLE IF NOT EXISTS payment_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    provider VARCHAR(20) NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    transaction_id VARCHAR(128),
    prepay_id VARCHAR(128),
    raw_response TEXT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS order_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    remark VARCHAR(255),
    operator_type VARCHAR(20),
    created_at DATETIME NOT NULL,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS merchant_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    merchant_id BIGINT NOT NULL,
    admin_id BIGINT,
    action VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME
);

CREATE TABLE IF NOT EXISTS storage_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    provider VARCHAR(20) NOT NULL,
    endpoint VARCHAR(500),
    region VARCHAR(100),
    bucket VARCHAR(128),
    access_key VARCHAR(255),
    secret_key VARCHAR(1024),
    public_base_url VARCHAR(500),
    path_prefix VARCHAR(128) NOT NULL DEFAULT 'uploads',
    local_dir VARCHAR(500),
    active_flag TINYINT NOT NULL DEFAULT 0,
    last_test_status VARCHAR(20),
    last_test_message VARCHAR(500),
    last_test_at DATETIME,
    updated_by BIGINT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_storage_provider UNIQUE (provider)
);

CREATE TABLE IF NOT EXISTS admin_permission (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    permission_key VARCHAR(64) NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_admin_permission UNIQUE (account_id, permission_key)
);

CREATE TABLE IF NOT EXISTS platform_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    commission_rate DECIMAL(5,2) NOT NULL DEFAULT 10.00,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS platform_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    escrow_balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    commission_income DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    withdrawn_total DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS platform_transaction (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    type VARCHAR(32) NOT NULL,
    amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    balance_after DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    escrow_after DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    order_no VARCHAR(32),
    remark VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS wallet_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    frozen_balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    total_income DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    total_withdrawn DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_wallet_account_role UNIQUE (account_id, role)
);

CREATE TABLE IF NOT EXISTS wallet_transaction (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wallet_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    order_id BIGINT,
    order_no VARCHAR(32),
    type VARCHAR(32) NOT NULL,
    amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    balance_after DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    remark VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS withdraw_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    amount DECIMAL(14,2) NOT NULL,
    account_name VARCHAR(100) NOT NULL,
    account_no VARCHAR(100) NOT NULL,
    bank_name VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reject_reason VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at DATETIME,
    paid_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS order_settlement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    merchant_id BIGINT NOT NULL,
    rider_id BIGINT,
    product_amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    packing_fee DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    delivery_fee DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    coupon_amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    commission_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    commission_base DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    platform_commission DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    merchant_income DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    rider_income DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_order_settlement_order UNIQUE (order_id)
);

CREATE INDEX IF NOT EXISTS idx_merchant_status ON merchant(status);
CREATE INDEX IF NOT EXISTS idx_product_merchant ON product(merchant_id);
CREATE INDEX IF NOT EXISTS idx_category_merchant ON merchant_category(merchant_id);
CREATE INDEX IF NOT EXISTS idx_cart_user ON cart_item(user_id);
CREATE INDEX IF NOT EXISTS idx_order_user ON biz_order(user_id);
CREATE INDEX IF NOT EXISTS idx_order_merchant ON biz_order(merchant_id);
CREATE INDEX IF NOT EXISTS idx_order_rider ON biz_order(rider_id);
CREATE INDEX IF NOT EXISTS idx_order_status ON biz_order(status);
CREATE INDEX IF NOT EXISTS idx_user_coupon_user ON user_coupon(user_id);
