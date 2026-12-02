-- Model catalog seed. Model IDs are configuration data, not code: adjust here or in the DB.
insert into model_providers (id, provider_key, display_name, enabled) values
    ('11111111-1111-4111-8111-111111111111', 'openai', 'OpenAI', true),
    ('22222222-2222-4222-8222-222222222222', 'anthropic', 'Anthropic', true),
    ('33333333-3333-4333-8333-333333333333', 'google', 'Google Gemini', true),
    ('44444444-4444-4444-8444-444444444444', 'deepseek', 'DeepSeek', true),
    ('55555555-5555-4555-8555-555555555555', 'xai', 'xAI Grok', true),
    ('66666666-6666-4666-8666-666666666666', 'mistral', 'Mistral AI', true),
    ('77777777-7777-4777-8777-777777777777', 'groq', 'Groq', true);

insert into model_configurations (id, provider_id, model_key, display_name, context_window, max_output_tokens,
                                 input_cost_per_million, output_cost_per_million, capabilities, tier,
                                 supports_streaming, supports_tools, is_default, enabled) values
    ('a0000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'gpt-4o-mini', 'GPT-4o mini', 128000, 16384, 0.1500, 0.6000, 'chat,code,vision', 'FAST', true, true, false, true),
    ('a0000001-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'gpt-4o', 'GPT-4o', 128000, 16384, 2.5000, 10.0000, 'chat,code,vision', 'BALANCED', true, true, true, true),
    ('a0000001-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'gpt-4.1', 'GPT-4.1', 1000000, 32768, 2.0000, 8.0000, 'chat,code,long-context', 'POWERFUL', true, true, false, true),
    ('a0000002-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', 'claude-3-5-haiku-latest', 'Claude 3.5 Haiku', 200000, 8192, 0.8000, 4.0000, 'chat,code', 'FAST', true, false, false, true),
    ('a0000002-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', 'claude-sonnet-4-20250514', 'Claude Sonnet 4', 200000, 8192, 3.0000, 15.0000, 'chat,code,long-context', 'BALANCED', true, true, true, true),
    ('a0000002-0000-4000-8000-000000000003', '22222222-2222-4222-8222-222222222222', 'claude-opus-4-20250514', 'Claude Opus 4', 200000, 8192, 15.0000, 75.0000, 'chat,code,long-context', 'POWERFUL', true, true, false, true),
    ('a0000003-0000-4000-8000-000000000001', '33333333-3333-4333-8333-333333333333', 'gemini-2.5-flash', 'Gemini 2.5 Flash', 1048576, 8192, 0.3000, 2.5000, 'chat,code,vision,long-context', 'FAST', true, true, true, true),
    ('a0000003-0000-4000-8000-000000000002', '33333333-3333-4333-8333-333333333333', 'gemini-2.5-pro', 'Gemini 2.5 Pro', 1048576, 8192, 1.2500, 10.0000, 'chat,code,vision,long-context', 'POWERFUL', true, true, false, true),
    ('a0000004-0000-4000-8000-000000000001', '44444444-4444-4444-8444-444444444444', 'deepseek-chat', 'DeepSeek Chat', 64000, 8192, 0.2700, 1.1000, 'chat,code', 'BALANCED', true, true, false, true),
    ('a0000004-0000-4000-8000-000000000002', '44444444-4444-4444-8444-444444444444', 'deepseek-reasoner', 'DeepSeek Reasoner', 64000, 8192, 0.5500, 2.1900, 'chat,reasoning', 'POWERFUL', true, false, false, true),
    ('a0000005-0000-4000-8000-000000000001', '55555555-5555-4555-8555-555555555555', 'grok-3', 'Grok 3', 131072, 8192, 3.0000, 15.0000, 'chat,code', 'BALANCED', true, true, false, true),
    ('a0000005-0000-4000-8000-000000000002', '55555555-5555-4555-8555-555555555555', 'grok-3-mini', 'Grok 3 mini', 131072, 8192, 0.3000, 0.5000, 'chat', 'FAST', true, false, false, true),
    ('a0000006-0000-4000-8000-000000000001', '66666666-6666-4666-8666-666666666666', 'mistral-large-latest', 'Mistral Large', 131072, 8192, 2.0000, 6.0000, 'chat,code', 'BALANCED', true, true, false, true),
    ('a0000006-0000-4000-8000-000000000002', '66666666-6666-4666-8666-666666666666', 'mistral-small-latest', 'Mistral Small', 131072, 8192, 0.2000, 0.6000, 'chat', 'FAST', true, true, false, true),
    ('a0000007-0000-4000-8000-000000000001', '77777777-7777-4777-8777-777777777777', 'llama-3.3-70b-versatile', 'Llama 3.3 70B (Groq)', 131072, 8192, 0.5900, 0.7900, 'chat,code', 'FAST', true, true, false, true),
    ('a0000007-0000-4000-8000-000000000002', '77777777-7777-4777-8777-777777777777', 'llama-3.1-8b-instant', 'Llama 3.1 8B (Groq)', 131072, 8192, 0.0500, 0.0800, 'chat', 'FAST', true, true, false, true);
