-- Read-only comparison of public schema definitions, ownership and effective
-- application-role privileges. Emit only a digest, never definitions or data.
WITH entries AS (
  SELECT 'column' AS kind, c.relname || '.' || a.attname AS identity,
         concat_ws('|', format_type(a.atttypid, a.atttypmod), a.attnotnull,
                   a.attidentity, a.attgenerated, pg_get_expr(d.adbin, d.adrelid)) AS detail
  FROM pg_class c
  JOIN pg_namespace n ON n.oid = c.relnamespace
  JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
  LEFT JOIN pg_attrdef d ON d.adrelid = c.oid AND d.adnum = a.attnum
  WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
  UNION ALL
  SELECT 'trigger', c.relname || '.' || t.tgname,
         concat_ws('|', pg_get_triggerdef(t.oid, true), t.tgenabled)
  FROM pg_trigger t JOIN pg_class c ON c.oid = t.tgrelid
  JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'public' AND NOT t.tgisinternal
  UNION ALL
  SELECT 'dependency', obj.identity,
         concat_ws('|', d.deptype, pg_identify_object(d.refclassid, d.refobjid, d.refobjsubid)::text)
  FROM pg_depend d
  CROSS JOIN LATERAL pg_identify_object(d.classid, d.objid, d.objsubid) obj
  WHERE obj.schema = 'public' AND d.deptype IN ('n', 'a')
  UNION ALL
  -- PostgreSQL can move unbounded text/varchar casts across array elements on restore.
  -- Compare definitions as well as structural catalog fields.
  SELECT 'constraint', c.relname || '.' || k.conname,
         concat_ws('|', k.contype, k.convalidated, k.condeferrable,
                   k.condeferred, k.conkey::text,
                   CASE WHEN k.confrelid <> 0 THEN k.confrelid::regclass::text END,
                   k.confkey::text, k.confupdtype, k.confdeltype)
  FROM pg_constraint k JOIN pg_class c ON c.oid = k.conrelid
  JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public'
  UNION ALL
  SELECT 'constraint-definition', c.relname || '.' || k.conname,
         CASE WHEN k.contype = 'c' THEN
           replace(replace(replace(replace(pg_get_constraintdef(k.oid, true), '::character varying[]', ''), '::text[]', ''), '::character varying', ''), '::text', '')
           ELSE pg_get_constraintdef(k.oid, true) END
  FROM pg_constraint k JOIN pg_class c ON c.oid = k.conrelid
  JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public'
  UNION ALL
  SELECT 'index-predicate', c.relname,
         CASE WHEN i.indpred IS NOT NULL
           THEN replace(replace(replace(replace(pg_get_expr(i.indpred, i.indrelid, true), '::character varying[]', ''), '::text[]', ''), '::character varying', ''), '::text', '')
           ELSE pg_get_expr(i.indpred, i.indrelid, true) END
  FROM pg_class c JOIN pg_index i ON i.indexrelid = c.oid
  JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'public' AND i.indpred IS NOT NULL
  UNION ALL
  SELECT 'index', c.relname,
         concat_ws('|', i.indrelid::regclass::text, i.indisunique, i.indisprimary,
                   i.indisvalid, i.indisready, i.indpred IS NOT NULL,
                   (SELECT string_agg(pg_get_indexdef(c.oid, k, true), ',' ORDER BY k)
                    FROM generate_series(1, i.indnatts) k))
  FROM pg_class c JOIN pg_index i ON i.indexrelid = c.oid
  JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'public' AND c.relkind = 'i'
  UNION ALL
  SELECT 'table-access', c.relname,
         concat_ws('|', pg_get_userbyid(c.relowner),
           has_table_privilege('makerverse_app', c.oid, 'SELECT'),
           has_table_privilege('makerverse_app', c.oid, 'INSERT'),
           has_table_privilege('makerverse_app', c.oid, 'UPDATE'),
           has_table_privilege('makerverse_app', c.oid, 'DELETE'),
           (SELECT string_agg(a.privilege_type || ':' || a.is_grantable, ',' ORDER BY a.privilege_type)
            FROM aclexplode(coalesce(c.relacl, acldefault('r', c.relowner))) a WHERE a.grantee = 0))
  FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
  UNION ALL
  SELECT 'schema-access', n.nspname,
         concat_ws('|', pg_get_userbyid(n.nspowner),
           has_schema_privilege('makerverse_app', n.oid, 'USAGE'),
           has_schema_privilege('makerverse_app', n.oid, 'CREATE'),
           (SELECT string_agg(a.privilege_type || ':' || a.is_grantable, ',' ORDER BY a.privilege_type)
            FROM aclexplode(coalesce(n.nspacl, acldefault('n', n.nspowner))) a WHERE a.grantee = 0))
  FROM pg_namespace n WHERE n.nspname = 'public'
  UNION ALL
  SELECT 'sequence-access', c.relname,
         concat_ws('|', pg_get_userbyid(c.relowner),
           has_sequence_privilege('makerverse_app', c.oid, 'USAGE'),
           has_sequence_privilege('makerverse_app', c.oid, 'SELECT'),
           has_sequence_privilege('makerverse_app', c.oid, 'UPDATE'))
  FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'public' AND c.relkind = 'S'
  UNION ALL
  SELECT 'function', p.proname || '(' || pg_get_function_identity_arguments(p.oid) || ')',
         concat_ws('|', pg_get_functiondef(p.oid), pg_get_userbyid(p.proowner),
                   has_function_privilege('makerverse_app', p.oid, 'EXECUTE'),
                   (SELECT string_agg(a.privilege_type || ':' || a.is_grantable, ',' ORDER BY a.privilege_type)
                    FROM aclexplode(coalesce(p.proacl, acldefault('f', p.proowner))) a WHERE a.grantee = 0))
  FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
  WHERE n.nspname = 'public' AND p.prokind IN ('f', 'p')
)
SELECT kind, identity, md5(detail) FROM entries ORDER BY kind, identity, detail;
