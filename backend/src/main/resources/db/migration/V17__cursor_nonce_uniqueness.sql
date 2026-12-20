CREATE SEQUENCE cursor_nonce_counter_seq AS BIGINT START WITH 1 MINVALUE 1 NO CYCLE;

CREATE TABLE cursor_nonce_key_prefix (
    key_id VARCHAR(64) PRIMARY KEY CHECK (key_id ~ '^[A-Za-z0-9_-]{1,64}$'),
    nonce_prefix BYTEA NOT NULL CHECK (octet_length(nonce_prefix) = 4)
);

CREATE FUNCTION allocate_cursor_nonce(p_key_id TEXT, p_candidate_prefix BYTEA) RETURNS BYTEA
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    stable_prefix BYTEA;
    counter_value BIGINT;
BEGIN
    IF p_key_id IS NULL OR p_key_id !~ '^[A-Za-z0-9_-]{1,64}$'
       OR p_candidate_prefix IS NULL OR octet_length(p_candidate_prefix) <> 4 THEN
        RAISE EXCEPTION 'invalid cursor nonce allocation request' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.cursor_nonce_key_prefix(key_id, nonce_prefix)
    VALUES (p_key_id, p_candidate_prefix)
    ON CONFLICT (key_id) DO NOTHING;

    SELECT nonce_prefix INTO STRICT stable_prefix
      FROM public.cursor_nonce_key_prefix WHERE key_id = p_key_id;
    counter_value := nextval('public.cursor_nonce_counter_seq'::regclass);
    RETURN stable_prefix || pg_catalog.int8send(counter_value);
END;
$$;

REVOKE ALL ON TABLE cursor_nonce_key_prefix FROM PUBLIC, makerverse_app;
REVOKE ALL ON SEQUENCE cursor_nonce_counter_seq FROM PUBLIC, makerverse_app;
REVOKE ALL ON FUNCTION allocate_cursor_nonce(TEXT, BYTEA) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION allocate_cursor_nonce(TEXT, BYTEA) TO makerverse_app;
