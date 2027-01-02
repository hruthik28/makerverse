set -eu
[ "${MAKERVERSE_DISPOSABLE_TLS_FIXTURE:-}" = network-disabled ] || { echo 'Disposable fixture required' >&2; exit 1; }
[ "$(psql -X -h /var/run/postgresql -U postgres -d makerverse -Atqc 'select current_database()')" = makerverse ] || exit 1
mkdir -p /tmp/mv-tls
chown postgres:postgres /tmp/mv-tls
su postgres -s /bin/sh -c 'openssl req -x509 -newkey rsa:2048 -nodes -keyout /tmp/mv-tls/server.key -out /tmp/mv-tls/server.crt -days 1 -subj /CN=localhost -addext subjectAltName=DNS:localhost >/dev/null 2>&1'
su postgres -s /bin/sh -c 'openssl req -x509 -newkey rsa:2048 -nodes -keyout /tmp/mv-tls/other.key -out /tmp/mv-tls/other.crt -days 1 -subj /CN=unrelated >/dev/null 2>&1'
chmod 600 /tmp/mv-tls/server.key /tmp/mv-tls/other.key
psql -X -h /var/run/postgresql -U postgres -d makerverse -v ON_ERROR_STOP=1 -c "ALTER SYSTEM SET ssl_cert_file='/tmp/mv-tls/server.crt'" -c "ALTER SYSTEM SET ssl_key_file='/tmp/mv-tls/server.key'" -c "ALTER SYSTEM SET ssl='on'" -c 'SELECT pg_reload_conf()' >/dev/null
i=0
while ! psql -X -w 'host=localhost hostaddr=127.0.0.1 dbname=makerverse user=postgres sslmode=verify-full sslrootcert=/tmp/mv-tls/server.crt gssencmode=disable' -Atqc 'select ssl from pg_stat_ssl where pid=pg_backend_pid()' 2>/dev/null | grep -qx t; do
  i=$((i+1)); [ "$i" -lt 20 ] || exit 1; sleep 1
done
if psql -X -w 'host=wrong.invalid hostaddr=127.0.0.1 dbname=makerverse user=postgres sslmode=verify-full sslrootcert=/tmp/mv-tls/server.crt gssencmode=disable' -Atqc 'select 1' >/dev/null 2>&1; then exit 1; fi
if psql -X -w 'host=localhost hostaddr=127.0.0.1 dbname=makerverse user=postgres sslmode=verify-full sslrootcert=/tmp/mv-tls/other.crt gssencmode=disable' -Atqc 'select 1' >/dev/null 2>&1; then exit 1; fi
echo 'PASS: disposable PostgreSQL TLS, hostname and CA rejection, server-visible encryption'
