-- V5__link_users_to_providers.sql
-- Links a login to the provider it acts as, for record-level access checks on patient data.

ALTER TABLE users ADD COLUMN provider_id BIGINT REFERENCES providers(id);
