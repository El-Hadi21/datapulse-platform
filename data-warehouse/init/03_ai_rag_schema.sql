-- 1. Activer l'extension pgvector (nécessite le superuser postgres)
CREATE EXTENSION IF NOT EXISTS vector;

-- 2. Créer le rôle dédié au RAG de manière idempotente
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'datapulse_rag') THEN
CREATE ROLE datapulse_rag WITH LOGIN PASSWORD 'datapulse_rag_pwd';
END IF;
END
$$;

-- 3. Créer le schéma dédié détenu par datapulse_rag
CREATE SCHEMA IF NOT EXISTS ai_rag AUTHORIZATION datapulse_rag;

-- 4. Droits minimaux : connexion + accès au type vector (dans public) + droits complets sur ai_rag
GRANT CONNECT ON DATABASE datapulse TO datapulse_rag;
GRANT USAGE ON SCHEMA public TO datapulse_rag;
GRANT ALL PRIVILEGES ON SCHEMA ai_rag TO datapulse_rag;

-- 5. Cloisonnement explicite des données métier
REVOKE ALL ON SCHEMA bronze, silver, gold FROM datapulse_rag;
REVOKE ALL ON SCHEMA ai_rag FROM datapulse_ro;