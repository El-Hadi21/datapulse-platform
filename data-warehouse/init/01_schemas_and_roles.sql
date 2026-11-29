-- 1. Création des 3 schémas Medallion
CREATE SCHEMA IF NOT EXISTS bronze;
CREATE SCHEMA IF NOT EXISTS silver;
CREATE SCHEMA IF NOT EXISTS gold;

-- 2. Rôle dédié au moteur Java : lecture seule, schéma Gold uniquement
CREATE ROLE datapulse_ro WITH LOGIN PASSWORD 'datapulse_ro_pwd';

-- Retirer tout accès au schéma public par défaut
REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON SCHEMA public FROM datapulse_ro;

-- Autoriser uniquement la lecture sur gold (présent et futur)
GRANT USAGE ON SCHEMA gold TO datapulse_ro;
GRANT SELECT ON ALL TABLES IN SCHEMA gold TO datapulse_ro;
ALTER DEFAULT PRIVILEGES IN SCHEMA gold GRANT SELECT ON TABLES TO datapulse_ro;

-- Résoudre les noms de tables non préfixés (ex: fact_orders) directement dans gold
ALTER ROLE datapulse_ro SET search_path = gold;