-- Numeric verification code sent alongside the link
alter table users add column if not exists verification_otp_hash varchar(128);
