-- Bring-your-own-key for any OpenAI-compatible endpoint, not only the built-in providers
alter table user_provider_keys add column if not exists base_url varchar(400);
alter table user_provider_keys add column if not exists model_key varchar(200);
