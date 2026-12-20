-- Version zero represents a metadata-only project shell with no studio revision.
ALTER TABLE public.project DROP CONSTRAINT project_current_version_check;
ALTER TABLE public.project ADD CONSTRAINT project_current_version_nonnegative_check
    CHECK (current_version >= 0);
