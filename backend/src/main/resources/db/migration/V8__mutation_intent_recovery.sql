CREATE TABLE mutation_recovery_record (
    intent_id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES app_user(id),
    kind VARCHAR NOT NULL CHECK (kind IN ('CREATE','COPY','SAVE')),
    operation_id UUID,
    request_id UUID,
    project_id UUID,
    source_project_id UUID,
    route_scope VARCHAR NOT NULL,
    request_hash BYTEA NOT NULL CHECK (octet_length(request_hash) = 32),
    not_after TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    state_changed_at TIMESTAMPTZ NOT NULL,
    state VARCHAR NOT NULL CHECK (state IN ('PREPARED','IN_PROGRESS','OUTCOME_UNKNOWN','COMMITTED','CLOSED_NOT_COMMITTED')),
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    result_project_id UUID,
    result_project_state VARCHAR CHECK (result_project_state IN ('ACTIVE','DELETED')),
    result_version BIGINT CHECK (result_version IS NULL OR result_version > 0),
    result_revision_id UUID,
    result_revision_state VARCHAR CHECK (result_revision_state IN ('AVAILABLE','PRUNED','DELETED')),
    committed_at TIMESTAMPTZ,
    CHECK (
      (kind IN ('CREATE','COPY') AND operation_id IS NOT NULL AND request_id IS NULL)
      OR (kind = 'SAVE' AND operation_id IS NULL AND request_id IS NOT NULL AND project_id IS NOT NULL)
    ),
    CHECK ((result_project_id IS NULL AND result_project_state IS NULL AND result_version IS NULL
              AND result_revision_id IS NULL AND result_revision_state IS NULL AND committed_at IS NULL)
        OR (result_project_id IS NOT NULL AND result_project_state IS NOT NULL AND result_version IS NOT NULL
              AND result_revision_id IS NOT NULL AND result_revision_state IS NOT NULL AND committed_at IS NOT NULL)),
    CHECK ((state = 'PREPARED' AND attempt_count = 0 AND committed_at IS NULL)
        OR (state IN ('IN_PROGRESS','OUTCOME_UNKNOWN') AND attempt_count > 0 AND committed_at IS NULL)
        OR (state = 'CLOSED_NOT_COMMITTED' AND committed_at IS NULL)
        OR (state = 'COMMITTED' AND attempt_count > 0 AND committed_at = state_changed_at))
);
CREATE UNIQUE INDEX mutation_recovery_create_copy_identity_uq
    ON mutation_recovery_record(owner_user_id, kind, operation_id)
    WHERE kind IN ('CREATE','COPY');
CREATE UNIQUE INDEX mutation_recovery_save_identity_uq
    ON mutation_recovery_record(owner_user_id, project_id, request_id)
    WHERE kind = 'SAVE';
CREATE INDEX mutation_recovery_owner_state_idx
    ON mutation_recovery_record(owner_user_id, state, created_at, intent_id);

CREATE TABLE mutation_recovery_attempt (
    intent_id UUID NOT NULL REFERENCES mutation_recovery_record(intent_id),
    attempt_number INTEGER NOT NULL CHECK (attempt_number > 0),
    delivery_request_id UUID NOT NULL,
    request_hash BYTEA NOT NULL CHECK (octet_length(request_hash) = 32),
    state VARCHAR NOT NULL CHECK (state IN ('IN_PROGRESS','OUTCOME_UNKNOWN','NOT_COMMITTED','COMMITTED')),
    started_at TIMESTAMPTZ NOT NULL,
    state_changed_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    PRIMARY KEY (intent_id, attempt_number),
    UNIQUE (delivery_request_id),
    CHECK ((state IN ('IN_PROGRESS','OUTCOME_UNKNOWN') AND finished_at IS NULL)
        OR (state IN ('NOT_COMMITTED','COMMITTED') AND finished_at IS NOT NULL))
);
CREATE UNIQUE INDEX mutation_recovery_one_active_attempt_uq
    ON mutation_recovery_attempt(intent_id) WHERE state = 'IN_PROGRESS';
CREATE INDEX mutation_recovery_attempt_state_idx
    ON mutation_recovery_attempt(intent_id, attempt_number DESC);

CREATE FUNCTION guard_mutation_recovery_record() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'mutation recovery evidence is retained' USING ERRCODE = '55000';
    END IF;
    IF ROW(NEW.intent_id, NEW.owner_user_id, NEW.kind, NEW.operation_id, NEW.request_id,
           NEW.project_id, NEW.source_project_id, NEW.route_scope, NEW.request_hash,
           NEW.not_after, NEW.created_at)
       IS DISTINCT FROM
       ROW(OLD.intent_id, OLD.owner_user_id, OLD.kind, OLD.operation_id, OLD.request_id,
           OLD.project_id, OLD.source_project_id, OLD.route_scope, OLD.request_hash,
           OLD.not_after, OLD.created_at) THEN
        RAISE EXCEPTION 'mutation intent identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF NEW.attempt_count IS DISTINCT FROM OLD.attempt_count
       AND NOT (OLD.state='PREPARED' AND NEW.state='IN_PROGRESS' AND OLD.attempt_count=0 AND NEW.attempt_count=1) THEN
        RAISE EXCEPTION 'mutation attempt count is immutable after first admission' USING ERRCODE = '55000';
    END IF;
    IF ROW(NEW.result_project_id, NEW.result_project_state, NEW.result_version,
           NEW.result_revision_id, NEW.result_revision_state, NEW.committed_at)
       IS DISTINCT FROM
       ROW(OLD.result_project_id, OLD.result_project_state, OLD.result_version,
           OLD.result_revision_id, OLD.result_revision_state, OLD.committed_at)
       AND NOT (OLD.state IN ('IN_PROGRESS','OUTCOME_UNKNOWN') AND NEW.state='COMMITTED') THEN
        RAISE EXCEPTION 'mutation result evidence changes only on commit' USING ERRCODE = '55000';
    END IF;
    IF NEW.state IS DISTINCT FROM OLD.state THEN
        IF NOT ((OLD.state = 'PREPARED' AND NEW.state IN ('IN_PROGRESS','CLOSED_NOT_COMMITTED'))
             OR (OLD.state = 'IN_PROGRESS' AND NEW.state IN ('OUTCOME_UNKNOWN','COMMITTED','CLOSED_NOT_COMMITTED'))
             OR (OLD.state = 'OUTCOME_UNKNOWN' AND NEW.state IN ('COMMITTED','CLOSED_NOT_COMMITTED'))) THEN
            RAISE EXCEPTION 'invalid mutation intent transition' USING ERRCODE = '55000';
        END IF;
        IF NEW.state_changed_at < OLD.state_changed_at THEN
            RAISE EXCEPTION 'mutation intent time cannot regress' USING ERRCODE = '55000';
        END IF;
    ELSIF NEW.state_changed_at IS DISTINCT FROM OLD.state_changed_at THEN
        RAISE EXCEPTION 'state timestamp changes only with a state transition' USING ERRCODE = '55000';
    END IF;
    IF NEW.attempt_count <> (SELECT count(*) FROM mutation_recovery_attempt a WHERE a.intent_id=NEW.intent_id) THEN
        RAISE EXCEPTION 'mutation attempt count must match retained attempt evidence' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER mutation_recovery_record_guard
    BEFORE UPDATE OR DELETE ON mutation_recovery_record
    FOR EACH ROW EXECUTE FUNCTION guard_mutation_recovery_record();

CREATE FUNCTION guard_mutation_recovery_attempt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'mutation attempt evidence is retained' USING ERRCODE = '55000';
    END IF;
    IF ROW(NEW.intent_id, NEW.attempt_number, NEW.delivery_request_id, NEW.request_hash, NEW.started_at)
       IS DISTINCT FROM ROW(OLD.intent_id, OLD.attempt_number, OLD.delivery_request_id, OLD.request_hash, OLD.started_at) THEN
        RAISE EXCEPTION 'mutation attempt identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF NEW.state IS DISTINCT FROM OLD.state THEN
        IF NOT ((OLD.state = 'IN_PROGRESS' AND NEW.state IN ('OUTCOME_UNKNOWN','NOT_COMMITTED','COMMITTED'))
             OR (OLD.state = 'OUTCOME_UNKNOWN' AND NEW.state IN ('NOT_COMMITTED','COMMITTED'))) THEN
            RAISE EXCEPTION 'invalid mutation attempt transition' USING ERRCODE = '55000';
        END IF;
        IF NEW.state_changed_at < OLD.state_changed_at THEN
            RAISE EXCEPTION 'mutation attempt time cannot regress' USING ERRCODE = '55000';
        END IF;
    ELSIF NEW.state_changed_at IS DISTINCT FROM OLD.state_changed_at THEN
        RAISE EXCEPTION 'state timestamp changes only with a state transition' USING ERRCODE = '55000';
    END IF;
    IF NEW.finished_at IS DISTINCT FROM OLD.finished_at AND NEW.state IS NOT DISTINCT FROM OLD.state THEN
        RAISE EXCEPTION 'attempt finish time changes only with a terminal transition' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER mutation_recovery_attempt_guard
    BEFORE UPDATE OR DELETE ON mutation_recovery_attempt
    FOR EACH ROW EXECUTE FUNCTION guard_mutation_recovery_attempt();

CREATE FUNCTION check_mutation_recovery_attempt_count() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE target_intent UUID;
BEGIN
    target_intent := COALESCE(NEW.intent_id, OLD.intent_id);
    IF EXISTS (SELECT 1 FROM mutation_recovery_record i
                WHERE i.intent_id=target_intent
                  AND i.attempt_count <> (SELECT count(*) FROM mutation_recovery_attempt a WHERE a.intent_id=target_intent)) THEN
        RAISE EXCEPTION 'mutation intent count disagrees with retained attempts' USING ERRCODE = '23514';
    END IF;
    RETURN NULL;
END;
$$;
CREATE CONSTRAINT TRIGGER mutation_recovery_record_attempt_count_consistency
    AFTER INSERT OR UPDATE ON mutation_recovery_record DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_mutation_recovery_attempt_count();
CREATE CONSTRAINT TRIGGER mutation_recovery_attempt_count_consistency
    AFTER INSERT OR UPDATE ON mutation_recovery_attempt DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_mutation_recovery_attempt_count();

REVOKE ALL ON TABLE mutation_recovery_record, mutation_recovery_attempt FROM PUBLIC;
GRANT SELECT, INSERT, UPDATE ON TABLE mutation_recovery_record, mutation_recovery_attempt TO makerverse_app;
REVOKE ALL ON FUNCTION guard_mutation_recovery_record(), guard_mutation_recovery_attempt(),
    check_mutation_recovery_attempt_count() FROM PUBLIC;
