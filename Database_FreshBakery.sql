-- ============================================================================
-- FRESH BAKERY 販売管理システム - Database DDL Script (MySQL 8.0)
-- Generated from: 成果物_PROJECT 2_3.xlsx (Full 8 Tables)
-- Database: bake_db (Aiven Cloud MySQL 8.0)
-- ============================================================================

USE bake_db;

-- ----------------------------------------------------------------------------
-- 1. categories (商品分類)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
    category_id   INT          NOT NULL AUTO_INCREMENT COMMENT '分類ID',
    category_name VARCHAR(50)  NOT NULL COMMENT '分類名（食事パン／菓子パン／調理パン・惣菜パン／その他／ドリンク）',
    product_type  VARCHAR(10)  NOT NULL COMMENT '商品種別（BREAD／DRINK）',
    sort_order    INT          NOT NULL DEFAULT 0 COMMENT '表示順',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    deleted_at    DATETIME     NULL DEFAULT NULL COMMENT '削除日時（論理削除）',
    PRIMARY KEY (category_id),
    UNIQUE KEY uk_categories_name (category_name),
    CONSTRAINT chk_categories_product_type CHECK (product_type IN ('BREAD', 'DRINK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品分類';

-- ----------------------------------------------------------------------------
-- 2. products (商品)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS products (
    product_id        INT          NOT NULL AUTO_INCREMENT COMMENT '商品ID',
    category_id       INT          NOT NULL COMMENT '分類ID',
    product_name      VARCHAR(50)  NOT NULL COMMENT '商品名',
    product_name_kana VARCHAR(100) NOT NULL COMMENT '商品名かな（ひらがな検索用）',
    price             INT          NOT NULL COMMENT '価格（税込・円）',
    is_alcohol        TINYINT      NOT NULL DEFAULT 0 COMMENT 'アルコールフラグ（1=アルコール）',
    description       VARCHAR(200) NULL DEFAULT NULL COMMENT '商品説明',
    image_path        VARCHAR(255) NULL DEFAULT NULL COMMENT '画像パス（CSS Spriteクラス名）',
    sold_out_date     DATE         NULL DEFAULT NULL COMMENT '売切日（ドリンクのみ使用）',
    sort_order        INT          NOT NULL DEFAULT 0 COMMENT '表示順',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    deleted_at        DATETIME     NULL DEFAULT NULL COMMENT '削除日時（論理削除）',
    PRIMARY KEY (product_id),
    INDEX idx_products_category (category_id),
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories (category_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品';

-- ----------------------------------------------------------------------------
-- 3. daily_stocks (日別在庫)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS daily_stocks (
    stock_date DATE     NOT NULL COMMENT '在庫日（営業日）',
    product_id INT      NOT NULL COMMENT '商品ID（パンのみ対象）',
    quantity   INT      NOT NULL DEFAULT 0 COMMENT '在庫数（0以上）',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (stock_date, product_id),
    CONSTRAINT chk_daily_stocks_quantity CHECK (quantity >= 0),
    CONSTRAINT fk_daily_stocks_product
        FOREIGN KEY (product_id) REFERENCES products (product_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日別在庫';

-- ----------------------------------------------------------------------------
-- 4. orders (注文)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
    order_id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '注文ID',
    order_date       DATE        NOT NULL COMMENT '注文日（営業日）',
    order_no         INT         NOT NULL COMMENT '注文番号（日別1から採番）',
    dining_type      VARCHAR(10) NOT NULL COMMENT 'ご利用区分（EAT_IN／TAKE_OUT）',
    status           VARCHAR(10) NOT NULL DEFAULT 'UNPAID' COMMENT 'ステータス（UNPAID／PAID／CANCELLED／REFUNDED）',
    total_quantity   INT         NOT NULL COMMENT '点数',
    total_amount     INT         NOT NULL COMMENT '合計金額（税込）',
    target_amount_8  INT         NOT NULL DEFAULT 0 COMMENT '8%対象額（税込）',
    tax_amount_8     INT         NOT NULL DEFAULT 0 COMMENT '8%消費税額',
    target_amount_10 INT         NOT NULL DEFAULT 0 COMMENT '10%対象額（税込）',
    tax_amount_10    INT         NOT NULL DEFAULT 0 COMMENT '10%消費税額',
    payment_method   VARCHAR(10) NULL DEFAULT NULL COMMENT '支払方法（CASH／CARD）',
    received_amount  INT         NULL DEFAULT NULL COMMENT 'お預かり金額（現金のみ）',
    change_amount    INT         NULL DEFAULT NULL COMMENT 'お釣り（現金のみ）',
    ordered_at       DATETIME    NOT NULL COMMENT '注文確定日時',
    paid_at          DATETIME    NULL DEFAULT NULL COMMENT '会計完了日時',
    cancelled_at     DATETIME    NULL DEFAULT NULL COMMENT '取消日時',
    cancel_type      VARCHAR(10) NULL DEFAULT NULL COMMENT '取消区分（MANUAL／AUTO）',
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    updated_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (order_id),
    UNIQUE KEY uk_orders_date_no (order_date, order_no),
    INDEX idx_orders_status (order_date, status),
    INDEX idx_orders_status_paid_at (status, paid_at),
    CONSTRAINT chk_orders_dining_type CHECK (dining_type IN ('EAT_IN', 'TAKE_OUT')),
    CONSTRAINT chk_orders_status CHECK (status IN ('UNPAID', 'PAID', 'CANCELLED', 'REFUNDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='注文';

-- ----------------------------------------------------------------------------
-- 5. order_details (注文明細)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_details (
    order_detail_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '注文明細ID',
    order_id        BIGINT      NOT NULL COMMENT '注文ID',
    line_no         INT         NOT NULL COMMENT '行番号（1から連番）',
    product_id      INT         NOT NULL COMMENT '商品ID',
    product_name    VARCHAR(50) NOT NULL COMMENT '商品名（注文時点スナップショット）',
    unit_price      INT         NOT NULL COMMENT '単価（税込・注文時点スナップショット）',
    quantity        INT         NOT NULL COMMENT '数量（1以上）',
    subtotal        INT         NOT NULL COMMENT '小計（税込）',
    tax_rate        INT         NOT NULL COMMENT '税率（8 または 10）',
    note            VARCHAR(50) NULL DEFAULT NULL COMMENT '備考',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    PRIMARY KEY (order_detail_id),
    UNIQUE KEY uk_order_details_line (order_id, line_no),
    INDEX idx_order_details_product (product_id),
    CONSTRAINT chk_order_details_quantity CHECK (quantity >= 1),
    CONSTRAINT chk_order_details_tax_rate CHECK (tax_rate IN (8, 10)),
    CONSTRAINT fk_order_details_order
        FOREIGN KEY (order_id) REFERENCES orders (order_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_order_details_product
        FOREIGN KEY (product_id) REFERENCES products (product_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='注文明細';

-- ----------------------------------------------------------------------------
-- 6. refunds (返金)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS refunds (
    refund_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '返金ID',
    order_id      BIGINT       NOT NULL COMMENT '注文ID（1注文につき最大1件）',
    refund_amount INT          NOT NULL COMMENT '返金額（全額）',
    refund_method VARCHAR(10)  NOT NULL COMMENT '返金方法（CASH／CARD）',
    reason        VARCHAR(20)  NOT NULL COMMENT '返金理由（WRONG_ORDER／CUSTOMER／OTHER）',
    reason_note   VARCHAR(100) NULL DEFAULT NULL COMMENT '理由詳細',
    refunded_at   DATETIME     NOT NULL COMMENT '返金日時',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '作成日時',
    PRIMARY KEY (refund_id),
    UNIQUE KEY uk_refunds_order (order_id),
    CONSTRAINT chk_refunds_method CHECK (refund_method IN ('CASH', 'CARD')),
    CONSTRAINT chk_refunds_reason CHECK (reason IN ('WRONG_ORDER', 'CUSTOMER', 'OTHER')),
    CONSTRAINT fk_refunds_order
        FOREIGN KEY (order_id) REFERENCES orders (order_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='返金';

-- ----------------------------------------------------------------------------
-- 7. stock_ins (入庫履歴) -- đặt sau orders vì có FK order_id -> orders
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS stock_ins (
    stock_in_id   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '入庫ID',
    stock_date    DATE        NOT NULL COMMENT '入庫日（営業日）',
    product_id    INT         NOT NULL COMMENT '商品ID（パンのみ対象）',
    stock_in_type VARCHAR(20) NOT NULL DEFAULT 'FACTORY' COMMENT '入庫区分（FACTORY／CANCEL_RESTORE／REFUND_RESTORE）',
    order_id      BIGINT      NULL DEFAULT NULL COMMENT '注文ID（戻し元の注文。FACTORY時はNULL、戻し時はNOT NULL）',
    quantity      INT         NOT NULL COMMENT '入庫数（FACTORY: 1〜30／戻し: 1以上）',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入庫日時',
    PRIMARY KEY (stock_in_id),
    INDEX idx_stock_ins_date_product (stock_date, product_id),
    INDEX idx_stock_ins_order (order_id),
    CONSTRAINT chk_stock_ins_type
        CHECK (stock_in_type IN ('FACTORY', 'CANCEL_RESTORE', 'REFUND_RESTORE')),
    CONSTRAINT chk_stock_ins_quantity
        CHECK (
            (stock_in_type = 'FACTORY' AND quantity BETWEEN 1 AND 30)
            OR (stock_in_type IN ('CANCEL_RESTORE', 'REFUND_RESTORE') AND quantity >= 1)
        ),
    CONSTRAINT fk_stock_ins_product
        FOREIGN KEY (product_id) REFERENCES products (product_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_stock_ins_order
        FOREIGN KEY (order_id) REFERENCES orders (order_id)
        ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='入庫履歴';

-- ----------------------------------------------------------------------------
-- 8. order_sequences (注文採番)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_sequences (
    order_date DATE     NOT NULL COMMENT '注文日（営業日）',
    last_no    INT      NOT NULL DEFAULT 0 COMMENT '最終注文番号（当日採番済みの最大番号）',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時（最終採番日時）',
    PRIMARY KEY (order_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='注文採番';
