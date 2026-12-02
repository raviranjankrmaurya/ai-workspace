-- Providers retire model ids (Gemini 2.5 Flash returned 404 for new keys). Keep the stable catalog key
-- and move the wire id into its own column so an operator can retarget a model without a redeploy.

alter table model_configurations add column if not exists upstream_model_key varchar(160);

update model_configurations set upstream_model_key = model_key where upstream_model_key is null;

-- Google: gemini-2.5-flash is no longer issued to new API keys; Google points new keys at 3.5 Flash Lite.
update model_configurations
   set upstream_model_key = 'gemini-3.5-flash-lite',
       display_name = 'Gemini 3.5 Flash Lite'
 where model_key = 'gemini-2.5-flash';

-- gemini-2.5-pro is retired for new keys too; disabled until an operator sets a current id
-- (POST /api/v1/admin/models/gemini-2.5-pro with {"upstreamModelKey": "...", "enabled": true}).
update model_configurations
   set enabled = false,
       display_name = 'Gemini 2.5 Pro (retired)'
 where model_key = 'gemini-2.5-pro';
