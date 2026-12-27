-- ============================================================================
-- EFSS (E-commerce Flash Sale System) - 15-Table Relational Schema (PostgreSQL 16)
-- Matches Section 3.5.2 (Table 3.12 & Figure 3.8 ERD)
-- ============================================================================

-- 1. users (owner: com.efss.user)
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'BUYER'
        CHECK (role IN ('BUYER', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS', 'ADMIN')),
    two_factor_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    two_factor_secret VARCHAR(128),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 2. products (owner: com.efss.product)
CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    sku_code VARCHAR(64) NOT NULL UNIQUE,
    product_name VARCHAR(255) NOT NULL,
    category_code VARCHAR(128) NOT NULL DEFAULT 'Điện thoại & Tablet',
    brand VARCHAR(128) NOT NULL DEFAULT 'Apple',
    supplier_code VARCHAR(64) NOT NULL DEFAULT 'SUP-APPLE',
    supplier_name VARCHAR(255) NOT NULL DEFAULT 'Apple Vietnam Authorized',
    original_price NUMERIC(14, 2) NOT NULL CHECK (original_price > 0),
    safety_floor_price NUMERIC(14, 2) NOT NULL CHECK (safety_floor_price >= 0 AND safety_floor_price <= original_price),
    master_stock INTEGER NOT NULL DEFAULT 0 CHECK (master_stock >= 0),
    image_url VARCHAR(512),
    description TEXT,
    specs_json TEXT,
    rating NUMERIC(3, 1) NOT NULL DEFAULT 4.8,
    review_count INTEGER NOT NULL DEFAULT 0,
    badge VARCHAR(64),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 3. flash_sale_campaigns (owner: com.efss.campaign)
CREATE TABLE IF NOT EXISTS flash_sale_campaigns (
    id BIGSERIAL PRIMARY KEY,
    campaign_name VARCHAR(255) NOT NULL,
    slug VARCHAR(160) NOT NULL UNIQUE,
    start_at TIMESTAMP WITH TIME ZONE NOT NULL,
    end_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'UPCOMING'
        CHECK (status IN ('UPCOMING', 'ACTIVE', 'ENDED', 'CANCELLED')),
    is_combinable BOOLEAN NOT NULL DEFAULT FALSE,
    banner_desktop_url VARCHAR(512),
    banner_mobile_url VARCHAR(512),
    created_by BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CHECK (end_at > start_at)
);

-- 4. campaign_items (owner: com.efss.campaign)
CREATE TABLE IF NOT EXISTS campaign_items (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES flash_sale_campaigns(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    sku_code VARCHAR(64) NOT NULL,
    original_price NUMERIC(14, 2) NOT NULL CHECK (original_price > 0),
    floor_price NUMERIC(14, 2) NOT NULL CHECK (floor_price >= 0),
    discount_type VARCHAR(32) NOT NULL DEFAULT 'FIXED_PRICE'
        CHECK (discount_type IN ('PERCENT', 'FIXED_AMOUNT', 'FIXED_PRICE')),
    discount_value NUMERIC(14, 2) NOT NULL DEFAULT 0,
    sale_price NUMERIC(14, 2) NOT NULL,
    max_qty_per_user INTEGER NOT NULL DEFAULT 2 CHECK (max_qty_per_user >= 1),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    UNIQUE (campaign_id, product_id),
    CHECK (sale_price < original_price),
    CHECK (sale_price >= floor_price)
);

-- 5. campaign_inventories (owner: com.efss.inventory)
CREATE TABLE IF NOT EXISTS campaign_inventories (
    id BIGSERIAL PRIMARY KEY,
    campaign_item_id BIGINT NOT NULL UNIQUE REFERENCES campaign_items(id) ON DELETE CASCADE,
    allocated_qty INTEGER NOT NULL CHECK (allocated_qty >= 0),
    remaining_qty INTEGER NOT NULL CHECK (remaining_qty >= 0),
    held_qty INTEGER NOT NULL DEFAULT 0 CHECK (held_qty >= 0),
    sold_qty INTEGER NOT NULL DEFAULT 0 CHECK (sold_qty >= 0),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_inventory_invariant CHECK (remaining_qty + held_qty + sold_qty = allocated_qty)
);

-- 6. carts (owner: com.efss.purchase)
CREATE TABLE IF NOT EXISTS carts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 7. cart_items (owner: com.efss.purchase)
CREATE TABLE IF NOT EXISTS cart_items (
    id BIGSERIAL PRIMARY KEY,
    cart_id BIGINT NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    campaign_item_id BIGINT NOT NULL REFERENCES campaign_items(id) ON DELETE CASCADE,
    quantity INTEGER NOT NULL CHECK (quantity >= 1),
    UNIQUE (cart_id, campaign_item_id)
);

-- 8. purchase_requests (owner: com.efss.purchase)
CREATE TABLE IF NOT EXISTS purchase_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    idempotency_key VARCHAR(128) NOT NULL,
    source_type VARCHAR(32) NOT NULL DEFAULT 'BUY_NOW'
        CHECK (source_type IN ('BUY_NOW', 'CART', 'RESERVATION')),
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING'
        CHECK (status IN ('QUEUED', 'PROCESSING', 'SUCCEEDED', 'REJECTED')),
    failure_reason TEXT,
    order_id BIGINT,
    processed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, idempotency_key)
);

-- 9. purchase_request_items (owner: com.efss.purchase)
CREATE TABLE IF NOT EXISTS purchase_request_items (
    id BIGSERIAL PRIMARY KEY,
    purchase_request_id BIGINT NOT NULL REFERENCES purchase_requests(id) ON DELETE CASCADE,
    campaign_item_id BIGINT NOT NULL REFERENCES campaign_items(id),
    requested_qty INTEGER NOT NULL CHECK (requested_qty >= 1)
);

-- 11. orders (owner: com.efss.order) -- created before inventory_holds for FK reference
CREATE TABLE IF NOT EXISTS orders (
    id BIGSERIAL PRIMARY KEY,
    order_code VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    purchase_request_id BIGINT NOT NULL UNIQUE REFERENCES purchase_requests(id),
    total_amount NUMERIC(14, 2) NOT NULL CHECK (total_amount >= 0),
    discount_amount NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_PAYMENT'
        CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'CANCELLED', 'EXPIRED', 'FAILED')),
    payment_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    paid_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 10. inventory_holds (owner: com.efss.inventory)
CREATE TABLE IF NOT EXISTS inventory_holds (
    id BIGSERIAL PRIMARY KEY,
    campaign_item_id BIGINT NOT NULL REFERENCES campaign_items(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    purchase_request_id BIGINT NOT NULL REFERENCES purchase_requests(id),
    order_id BIGINT REFERENCES orders(id),
    quantity INTEGER NOT NULL CHECK (quantity >= 1),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'CONFIRMED', 'RELEASED', 'EXPIRED', 'CANCELLED')),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    released_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 12. order_items (owner: com.efss.order)
CREATE TABLE IF NOT EXISTS order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    campaign_item_id BIGINT NOT NULL REFERENCES campaign_items(id),
    sku_code VARCHAR(64) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity >= 1),
    original_unit_price NUMERIC(14, 2) NOT NULL,
    locked_unit_price NUMERIC(14, 2) NOT NULL
);

-- 13. payment_transactions (owner: com.efss.payment)
CREATE TABLE IF NOT EXISTS payment_transactions (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    provider VARCHAR(64) NOT NULL DEFAULT 'MOCK_PAY',
    provider_txn_ref VARCHAR(128) NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'INITIATED'
        CHECK (status IN ('INITIATED', 'SUCCEEDED', 'FAILED', 'LATE_RECONCILE', 'TIMEOUT')),
    raw_webhook_payload TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    UNIQUE (provider, provider_txn_ref)
);

-- 14. outbox_messages (owner: com.efss.shared)
CREATE TABLE IF NOT EXISTS outbox_messages (
    id BIGSERIAL PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED', 'DLQ')),
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    processed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- 15. campaign_audit_logs (owner: com.efss.shared)
CREATE TABLE IF NOT EXISTS campaign_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT REFERENCES flash_sale_campaigns(id) ON DELETE SET NULL,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(64),
    old_data TEXT,
    new_data TEXT,
    note TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Performance Indexes
CREATE INDEX IF NOT EXISTS idx_campaigns_status_time ON flash_sale_campaigns(status, start_at, end_at);
CREATE INDEX IF NOT EXISTS idx_campaign_items_campaign ON campaign_items(campaign_id);
CREATE INDEX IF NOT EXISTS idx_campaign_items_product ON campaign_items(product_id);
CREATE INDEX IF NOT EXISTS idx_inventory_holds_expiry ON inventory_holds(status, expires_at);
CREATE INDEX IF NOT EXISTS idx_inventory_holds_user_item ON inventory_holds(user_id, campaign_item_id, status);
CREATE INDEX IF NOT EXISTS idx_inventory_holds_order ON inventory_holds(order_id);
CREATE INDEX IF NOT EXISTS idx_orders_user_status ON orders(user_id, status);
CREATE INDEX IF NOT EXISTS idx_orders_expiry ON orders(status, payment_expires_at);
CREATE INDEX IF NOT EXISTS idx_outbox_status ON outbox_messages(status, created_at);
CREATE INDEX IF NOT EXISTS idx_audit_logs_action_created ON campaign_audit_logs(action, created_at DESC);
