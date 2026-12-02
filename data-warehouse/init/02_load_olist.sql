-- Couche Bronze : ingestion brute en TEXT (fidèle aux CSV Kaggle)
CREATE TABLE bronze.olist_orders (
                                     order_id TEXT,
                                     customer_id TEXT,
                                     order_status TEXT,
                                     order_purchase_timestamp TEXT,
                                     order_approved_at TEXT,
                                     order_delivered_carrier_date TEXT,
                                     order_delivered_customer_date TEXT,
                                     order_estimated_delivery_date TEXT
);

CREATE TABLE bronze.olist_order_payments (
                                             order_id TEXT,
                                             payment_sequential TEXT,
                                             payment_type TEXT,
                                             payment_installments TEXT,
                                             payment_value TEXT
);

COPY bronze.olist_orders FROM '/data/raw/olist/olist_orders_dataset.csv' WITH (FORMAT csv, HEADER true);
COPY bronze.olist_order_payments FROM '/data/raw/olist/olist_order_payments_dataset.csv' WITH (FORMAT csv, HEADER true);

-- Couche Gold : table analytique agrégée par commande (sera remplacée par dbt au Palier 3)
CREATE TABLE gold.fact_orders AS
SELECT
    o.order_id,
    o.customer_id,
    o.order_status,
    NULLIF(o.order_purchase_timestamp, '')::TIMESTAMP AS purchase_timestamp,
    NULLIF(o.order_delivered_customer_date, '')::TIMESTAMP AS delivered_customer_date,
    COALESCE(p.total_payment, 0.0) AS payment_value
FROM bronze.olist_orders o
         LEFT JOIN (
    SELECT
        order_id,
        SUM(NULLIF(payment_value, '')::DOUBLE PRECISION) AS total_payment
    FROM bronze.olist_order_payments
    GROUP BY order_id
) p ON o.order_id = p.order_id;

CREATE INDEX idx_fact_orders_status ON gold.fact_orders (order_status);
CREATE INDEX idx_fact_orders_purchase_ts ON gold.fact_orders (purchase_timestamp);

-- Réappliquer le GRANT SELECT sur la table nouvellement créée
GRANT SELECT ON TABLE gold.fact_orders TO datapulse_ro;