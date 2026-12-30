-- Paper Canvas V2 has a distinct mutation endpoint.  Keep the existing V1
-- configuration receipt contract while allowing the exact V2 route key too.
ALTER TABLE idempotency_record
    DROP CONSTRAINT idempotency_record_check;

ALTER TABLE idempotency_record
    ADD CONSTRAINT idempotency_record_check
    CHECK (route_key IN (
        'PUT /projects/' || resource_id::VARCHAR || '/configuration',
        'PUT /projects/' || resource_id::VARCHAR || '/canvas-v2'
    ));
