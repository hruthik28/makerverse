-- Pin application trigger resolution. Keep pg_temp last to prevent relation shadowing.
ALTER FUNCTION public.validate_auth_email_outbox_token_expiry() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.enforce_paper_revision_snapshot() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.guard_mutation_recovery_record() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.check_mutation_recovery_attempt_count() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.guard_mutation_recovery_attempt() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.guard_paper_save_idempotency_record() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.guard_paper_profile_immutable() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.reject_brick_catalogue_release_mutation() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.enforce_brick_revision_snapshot() SET search_path = pg_catalog, public, pg_temp;
ALTER FUNCTION public.enforce_book_revision_snapshot() SET search_path = pg_catalog, public, pg_temp;
