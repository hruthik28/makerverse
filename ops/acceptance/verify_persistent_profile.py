"""Disposable TLS PostgreSQL and browser verification. Never connects to a hosted service."""
import argparse
import base64
from datetime import datetime, timedelta, timezone
import http.client
import http.server
import json
import os
from pathlib import Path
import secrets
import socket
import ssl
import subprocess
import tempfile
import threading
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser()
mode = parser.add_mutually_exclusive_group(required=True)
mode.add_argument("--local-desktop", action="store_true")
mode.add_argument("--github", action="store_true")
parser.add_argument("--production-studios", action="store_true", help="exercise production studio profile against disposable resources")
parser.add_argument("--screenshots", action="store_true", help="retain local synthetic browser screenshots")
args = parser.parse_args()
database = "makerverse_production" if args.production_studios else "makerverse_acceptance"
login = "makerverse_production_app" if args.production_studios else "makerverse_acceptance_app"
profile = "production,production-studios" if args.production_studios else "persistent-acceptance"
validator = "Production studios configuration" if args.production_studios else "Persistent acceptance configuration"
if args.github and (os.environ.get("GITHUB_ACTIONS") != "true"
                    or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"):
    raise SystemExit("A GitHub-hosted runner is required.")
if os.environ.get("DOCKER_HOST") or os.environ.get("DOCKER_CONTEXT"):
    raise SystemExit("Explicit Docker endpoints are not permitted.")
DOCKER = ["docker", "--context", "desktop-linux"] if args.local_desktop else ["docker"]
suffix = uuid.uuid4().hex
IMAGE = "makerverse-persistent-smoke:" + suffix
network, db, app = ["makerverse-profile-" + part + "-" + suffix for part in ("net", "db", "app")]
env = dict(os.environ)


def docker(*args, data=None, check=True):
    p = subprocess.run(DOCKER + list(args), input=data, text=True, capture_output=True, env=env)
    if check and p.returncode:
        detail = (p.stderr + "\n" + p.stdout)[-3500:]
        for value in env.values():
            if len(value) >= 8:
                detail = detail.replace(value, "[redacted]")
        raise RuntimeError("Local Docker operation failed: " + args[0] + "\n" + detail)
    return p.stdout.strip() if p.returncode == 0 else ""


def sql(text):
    return docker("exec", "-i", db, "psql", "-X", "-v", "ON_ERROR_STOP=1",
                  "-U", "postgres", "-d", database, data=text)


class Proxy(http.server.BaseHTTPRequestHandler):
    def forward(self):
        upstream = http.client.HTTPConnection("127.0.0.1", self.server.app_port, timeout=30)
        try:
            body = self.rfile.read(int(self.headers.get("Content-Length", 0)))
            upstream.request(self.command, self.path, body=body, headers=dict(self.headers))
            response = upstream.getresponse()
            payload = response.read()
            self.send_response(response.status)
            for key, value in response.getheaders():
                if key.lower() not in ("transfer-encoding", "connection", "content-length"):
                    self.send_header(key, value)
            self.send_header("Content-Length", str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)
        finally:
            upstream.close()

    do_GET = do_POST = do_PUT = do_PATCH = do_DELETE = forward

    def log_message(self, *_):
        pass


browser_script = r"""
import { chromium } from 'playwright';
import AxeBuilder from '@axe-core/playwright';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
const browser = await chromium.launch(process.env.SMOKE_PROXY_PORT ? {args:['--host-resolver-rules=MAP studio.example.test:443 127.0.0.1:'+process.env.SMOKE_PROXY_PORT]} : {});
const origin = process.env.SMOKE_ORIGIN;
const password = process.env.SMOKE_PASSWORD;
const context = await browser.newContext({ignoreHTTPSErrors:true, acceptDownloads:true});
const page = await context.newPage();
page.setDefaultTimeout(30000);
async function screenshot(name) {
 const result=await new AxeBuilder({page}).withTags(['wcag2a','wcag2aa','wcag21a','wcag21aa','wcag22aa']).analyze();
 assert.deepEqual(result.violations.map(({id,impact})=>({id,impact})),[],name+' accessibility');
 if (process.env.SMOKE_SCREENSHOT_DIR) await page.screenshot({path:process.env.SMOKE_SCREENSHOT_DIR+'/'+name+'.png',fullPage:true});
}
async function login(email) {
 await page.goto(origin+'/#/auth');
 await page.getByLabel('Email address').fill(email);
 await page.getByLabel('Password').fill(password);
 await page.getByRole('button',{name:'Sign in',exact:true}).click();
 await page.getByRole('heading',{name:'Your account'}).waitFor();
}
try {
 if (process.env.SMOKE_STAGE === 'register') {
  for (const email of ['owner@example.invalid','other@example.invalid']) {
   await page.goto(origin+'/#/auth');
   await page.getByRole('button',{name:'Create an account'}).click();
   await page.getByLabel('Email address').fill(email);
   await page.getByLabel('Password').fill(password);
   await page.getByRole('button',{name:'Create account'}).click();
   await page.getByRole('status').filter({hasText:'If this address can be registered'}).waitFor();
  }
 } else if (process.env.SMOKE_STAGE === 'save') {
  await login('owner@example.invalid');
  if (process.env.SMOKE_PRODUCTION_STUDIOS) {
   const created=await page.evaluate(async () => {
    const csrf=await (await fetch('/api/v1/auth/csrf')).json();
    const deadline=new Date(Date.now()+60000).toISOString().replace(/(\.\d{3})Z$/, (_, ms)=>ms+'000Z');
    const response=await fetch('/api/v1/projects',{method:'POST',headers:{
     'Content-Type':'application/json','X-CSRF-TOKEN':csrf.csrfToken,'Mutation-Not-After':deadline},
     body:JSON.stringify({operationId:crypto.randomUUID(),name:'Disposable Paper acceptance',studio:'PAPER'})});
    return {status:response.status};
   });
   assert.equal(created.status,201);
  }
  await page.goto(origin+'/#/book-calculation');
  await page.getByRole('button',{name:'A5 saddle notebook',exact:true}).click();
  await page.getByRole('button',{name:'Calculate Book'}).click();
  await page.getByRole('button',{name:'Save Book project'}).click();
  await page.getByRole('status').filter({hasText:'Project ID:'}).waitFor();
  const id = await page.getByLabel('Project ID').inputValue();
  await page.getByLabel('Paper thickness (mm)').fill('0.15');
  await page.getByRole('button',{name:'Save new revision'}).click();
  await page.getByRole('status').filter({hasText:'revision 2'}).waitFor();
  await page.goto(origin+'/#/brick-calculation');
  await page.getByRole('button',{name:'Start empty design'}).click();
  await page.getByRole('button',{name:'Add placement'}).click();
  const addBox=await page.getByRole('button',{name:'Add placement'}).boundingBox();
  assert.ok(addBox && addBox.height <= 48, 'Add placement must retain a compact height');
  await page.getByRole('button',{name:'Calculate Brick design'}).click();
  await page.getByRole('button',{name:'Save as Brick project'}).click();
  await page.getByText(/Saved project .* revision 1/).waitFor();
  const brick=await page.getByLabel('Brick project ID').inputValue();
  console.log(JSON.stringify({id,brick}));
 } else {
  await login('owner@example.invalid');
  const {id,brick}=JSON.parse(process.env.SMOKE_PROJECT);
  await page.goto(origin+'/#/projects');
  await page.locator('[data-project-id="'+id+'"]').waitFor();
  const openStudio = page.getByRole('link',{name:'Open studio'}).first();
  const openBox = await openStudio.boundingBox();
  assert.ok(openBox && openBox.width >= 90 && openBox.height <= 48, 'Open studio must fit on one line');
  const desktopViewport = page.viewportSize();
  await page.setViewportSize({width:390,height:844});
  const mobileBox = await openStudio.boundingBox();
  assert.ok(mobileBox && mobileBox.width >= 90 && mobileBox.height >= 44, 'Mobile studio action must remain readable');
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), true, 'Project list must reflow');
  await page.setViewportSize(desktopViewport);
  await screenshot('project-list');
  await page.locator('[data-project-id="'+id+'"]').getByRole('link',{name:'Open studio'}).click();
  await page.getByRole('button',{name:'Reopen Book'}).click();
  await page.getByRole('status').filter({hasText:'Opened revision 2'}).waitFor();
  await screenshot('book-revision');
  await page.reload();
  await page.getByRole('button',{name:'Reopen Book'}).click();
  await page.getByRole('status').filter({hasText:'Opened revision 2'}).waitFor();
  const downloadPromise=page.waitForEvent('download');
  await page.getByRole('button',{name:'Download PDF'}).click();
  const download=await downloadPromise;
  const bytes=await readFile(await download.path());
  assert.equal(bytes.subarray(0,4).toString(),'%PDF');
  assert.equal(download.suggestedFilename(),'book-'+id+'-r2.pdf');
  assert.ok(bytes.includes(Buffer.from('MAKERVERSE Book construction guide')));
  assert.ok(bytes.toString('latin1').trimEnd().endsWith('%%EOF'));
  await page.goto(origin+'/#/projects');
  await page.locator('[data-project-id="'+brick+'"]').getByRole('link',{name:'Open studio'}).click();
  await page.getByRole('button',{name:'Reopen saved revision'}).click();
  await page.getByRole('button',{name:'Download parts CSV'}).waitFor();
  await screenshot('brick-revision');
  for (const [button,magic] of [['Download parts CSV',null],['Download stage PDF','%PDF']]) {
   const pending=page.waitForEvent('download');
   await page.getByRole('button',{name:button}).click();
   const file=await pending;
   const content=await readFile(await file.path());
   assert.ok(content.length>0);
   if (magic) {
    assert.equal(content.subarray(0,4).toString(),magic);
    assert.ok(content.includes(Buffer.from('Project ID: '+brick)));
    assert.ok(content.includes(Buffer.from('Revision version: 1')));
    assert.ok(content.toString('latin1').trimEnd().endsWith('%%EOF'));
   } else {
    const csv=content.toString('utf8');
    assert.ok(csv.includes('# projectId: '+brick+'\r\n'));
    assert.ok(csv.includes('# revisionVersion: 1\r\n'));
    assert.ok(csv.includes('partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n'));
    assert.ok(csv.trimEnd().split('\r\n').at(-1).split(',').length>=6);
   }
  }
  await page.goto(origin+'/#/auth');
  await page.getByRole('button',{name:'Sign out'}).click();
  await login('other@example.invalid');
  const status=await page.evaluate(async id => (await fetch('/api/v1/book/saved-configurations/'+id+'/revisions/2')).status,id);
  assert.equal(status,404);
  const brickStatus=await page.evaluate(async id => (await fetch('/api/v1/brick/saved-configurations/'+id+'/revisions/1')).status,brick);
  assert.equal(brickStatus,404);
 }
} finally {await browser.close();}
"""


def browser(stage, origin, project=""):
    e = dict(env, SMOKE_STAGE=stage, SMOKE_ORIGIN=origin, SMOKE_PROJECT=project,
             SMOKE_PASSWORD=secrets_password)
    if args.production_studios:
        e["SMOKE_PRODUCTION_STUDIOS"] = "true"
    if screenshot_dir:
        e["SMOKE_SCREENSHOT_DIR"] = str(screenshot_dir)
    p = subprocess.run(["node", "--input-type=module", "-e", browser_script], cwd=ROOT / "frontend",
                       env=e, capture_output=True, text=True, timeout=150)
    if p.returncode:
        detail = p.stderr[-3000:]
        for value in e.values():
            if len(value) >= 8:
                detail = detail.replace(value, "[redacted]")
        raise RuntimeError("Local browser stage failed: " + stage + "\n" + detail)
    return p.stdout.strip()


server = None
serving = False
local_engine_verified = False
secrets_password = secrets.token_urlsafe(32)
screenshot_dir = None
if args.screenshots:
    screenshot_dir = ROOT / ".local" / ("persistent-acceptance-screenshots-" + suffix)
    screenshot_dir.mkdir(parents=True, exist_ok=False)


def startup_categories():
    logs = docker("logs", app, check=False)
    lines = [line[:500] for line in logs.splitlines()
             if "Caused by:" in line or "Exception encountered" in line]
    result = "\n".join(lines[-6:])
    for value in env.values():
        if len(value) >= 8:
            result = result.replace(value, "[redacted]")
    return result

try:
    context = ["context", "inspect"] + (["desktop-linux"] if args.local_desktop else [])
    endpoint = docker(*context, "--format", "{{.Endpoints.docker.Host}}")
    if ((args.local_desktop and endpoint != "npipe:////./pipe/dockerDesktopLinuxEngine")
            or (args.github and not endpoint.startswith("unix:///var/run/docker.sock"))):
        raise RuntimeError("A local Docker engine is required")
    local_engine_verified = True
    docker("build", "--build-arg", ("MAKERVERSE_PRODUCTION_STUDIOS_UI=true" if args.production_studios else "MAKERVERSE_PERSISTENT_ACCEPTANCE_UI=true"),
           "--tag", IMAGE, str(ROOT))
    for name in ("POSTGRES_PASSWORD", "APP_PASSWORD", "MIGRATION_PASSWORD"):
        env[name] = secrets.token_hex(32)
    docker("network", "create", network)
    pg_image = "docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7"
    cert_command = ("openssl req -x509 -newkey rsa:2048 -nodes -days 1 -keyout /tmp/server.key "
                    "-out /tmp/server.crt -subj /CN=db -addext subjectAltName=DNS:db,DNS:localhost,IP:127.0.0.1 "
                    ">/dev/null 2>&1 && chown postgres:postgres /tmp/server.key /tmp/server.crt "
                    "&& chmod 600 /tmp/server.key && exec docker-entrypoint.sh postgres -c ssl=on "
                    "-c ssl_cert_file=/tmp/server.crt -c ssl_key_file=/tmp/server.key")
    docker("run", "-d", "--name", db, "--network", network, "--network-alias", "db",
           "--tmpfs", "/var/lib/postgresql/data", "-e", "POSTGRES_PASSWORD", "-e",
           "POSTGRES_DB=" + database, "--entrypoint", "sh", pg_image, "-c", cert_command)
    for _ in range(90):
        if docker("exec", db, "pg_isready", "-U", "postgres", "-d", database, check=False):
            break
        time.sleep(1)
    else:
        raise RuntimeError("Disposable database did not start")
    with tempfile.TemporaryDirectory(prefix="makerverse-profile-") as temp:
        cert, key = Path(temp) / "server.crt", Path(temp) / "server.key"
        docker("cp", db + ":/tmp/server.crt", str(cert))
        docker("cp", db + ":/tmp/server.key", str(key))
        sql("CREATE ROLE makerverse_app NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;\n"
            "CREATE ROLE " + login + " LOGIN INHERIT NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD '"
            + env["APP_PASSWORD"] + "';\nGRANT makerverse_app TO " + login + ";\n"
            "CREATE ROLE makerverse_migrator LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS PASSWORD '"
            + env["MIGRATION_PASSWORD"] + "';\n")
        grants = "\\set confirm_database makerverse_acceptance\n" + (ROOT / "ops/acceptance/reconcile_persistent_roles.sql").read_text()
        if args.production_studios: grants = grants.replace("makerverse_acceptance", "makerverse_production")
        sql(grants)
        mount = "type=bind,source=" + str(cert) + ",target=/run/acceptance-ca.crt,readonly"
        url = "jdbc:postgresql://db:5432/" + database + "?sslmode=verify-full&sslrootcert=/run/acceptance-ca.crt"
        env.update(MAKERVERSE_DATABASE_URL=url, MAKERVERSE_DATABASE_USER="makerverse_migrator",
                   MAKERVERSE_DATABASE_PASSWORD=env["MIGRATION_PASSWORD"], SPRING_PROFILES_ACTIVE="")
        common = ["--network", network, "--mount", mount]
        dbkeys = ["-e", "MAKERVERSE_DATABASE_URL", "-e", "MAKERVERSE_DATABASE_USER",
                  "-e", "MAKERVERSE_DATABASE_PASSWORD", "-e", "SPRING_PROFILES_ACTIVE"]
        docker("run", "--rm", *common, *dbkeys, IMAGE, "--spring.main.web-application-type=none",
               "--makerverse.migrations.run=true")
        sql(grants)
        lineage, epoch = str(uuid.uuid4()), str(uuid.uuid4())
        clock_sql = (ROOT / "ops/postgres/provision-disposable-cursor-clock.sql").read_text()
        sql("SELECT set_config('makerverse.e2e.lineage','" + lineage + "',false);\n"
            "SELECT set_config('makerverse.e2e.epoch','" + epoch + "',false);\n"
            "SELECT set_config('makerverse.e2e.evidence','local-disposable-profile-test',false);\n"
            + clock_sql[clock_sql.index("DO $provision$"):])
        server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Proxy)
        origin = "https://studio.example.test" if args.production_studios else "https://localhost:" + str(server.server_port)
        if args.production_studios: env["SMOKE_PROXY_PORT"] = str(server.server_port)
        tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        tls.load_cert_chain(str(cert), str(key))
        server.socket = tls.wrap_socket(server.socket, server_side=True)
        env.update(SPRING_PROFILES_ACTIVE=profile, MAKERVERSE_DATABASE_USER=login,
                   MAKERVERSE_DATABASE_PASSWORD=env["APP_PASSWORD"], MAKERVERSE_ACCEPTANCE_DATABASE_NAME="makerverse_acceptance",
                   MAKERVERSE_ACCEPTANCE_DATABASE_HOST="db", MAKERVERSE_ACCEPTANCE_DATABASE_ROLE="makerverse_acceptance_app",
                   MAKERVERSE_ACCEPTANCE_DATABASE_PORT="5432",
                   MAKERVERSE_APP_ORIGIN=origin, MAKERVERSE_PUBLIC_ORIGIN=origin, MAKERVERSE_EMAIL_DISPATCH_ENABLED="true",
                   MAKERVERSE_SMTP_STARTTLS="true", MAKERVERSE_SMTP_HOST="127.0.0.1", MAKERVERSE_SMTP_PORT="1",
                   MAKERVERSE_SMTP_USERNAME="local-test", MAKERVERSE_SMTP_PASSWORD=secrets.token_hex(32),
                   MAKERVERSE_EMAIL_FROM="test@example.invalid", MAKERVERSE_CSRF_KEY_ID="local-csrf",
                   MAKERVERSE_EMAIL_OUTBOX_KEY_ID="local-outbox", MAKERVERSE_CURSOR_ACTIVE_KEY_ID="local-cursor",
                   MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT=(datetime.now(timezone.utc) - timedelta(days=1)).strftime("%Y-%m-%dT%H:%M:%SZ"),
                   MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID=lineage, MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH=epoch)
        if args.production_studios:
            env['MAKERVERSE_PAPER_INTEGRATION_ENABLED'] = 'true'
            for suffix_key, value in (("NAME", database), ("HOST", "db"), ("ROLE", login), ("PORT", "5432")):
                env["MAKERVERSE_PRODUCTION_DATABASE_" + suffix_key] = value
        for name in ("MAKERVERSE_CSRF_KEY", "MAKERVERSE_EMAIL_OUTBOX_KEY", "MAKERVERSE_RATE_LIMIT_HMAC_KEY",
                     "MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64"):
            env[name] = base64.b64encode(secrets.token_bytes(32)).decode()
        names = ["SPRING_PROFILES_ACTIVE", "MAKERVERSE_DATABASE_URL", "MAKERVERSE_DATABASE_USER",
                 "MAKERVERSE_DATABASE_PASSWORD", "MAKERVERSE_ACCEPTANCE_DATABASE_NAME",
                 "MAKERVERSE_ACCEPTANCE_DATABASE_HOST", "MAKERVERSE_ACCEPTANCE_DATABASE_ROLE",
                 "MAKERVERSE_ACCEPTANCE_DATABASE_PORT",
                 "MAKERVERSE_APP_ORIGIN", "MAKERVERSE_PUBLIC_ORIGIN", "MAKERVERSE_EMAIL_DISPATCH_ENABLED",
                 "MAKERVERSE_SMTP_STARTTLS", "MAKERVERSE_SMTP_HOST", "MAKERVERSE_SMTP_PORT",
                 "MAKERVERSE_SMTP_USERNAME", "MAKERVERSE_SMTP_PASSWORD", "MAKERVERSE_EMAIL_FROM",
                 "MAKERVERSE_CSRF_KEY_ID", "MAKERVERSE_CSRF_KEY", "MAKERVERSE_EMAIL_OUTBOX_KEY_ID",
                 "MAKERVERSE_EMAIL_OUTBOX_KEY", "MAKERVERSE_RATE_LIMIT_HMAC_KEY",
                 "MAKERVERSE_CURSOR_ACTIVE_KEY_ID", "MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT",
                 "MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID", "MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH",
                 "MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64"]
        if args.production_studios:
            names = [name.replace("MAKERVERSE_ACCEPTANCE_DATABASE_", "MAKERVERSE_PRODUCTION_DATABASE_") for name in names]
            names.append('MAKERVERSE_PAPER_INTEGRATION_ENABLED')
        # A reachable database with the right name must still reject excessive
        # privileges. Exercise both direct and inherited grants on the real server.
        for grant, revoke in [
            ("GRANT UPDATE ON public.project_revision TO makerverse_acceptance_app;",
             "REVOKE UPDATE ON public.project_revision FROM makerverse_acceptance_app;"),
            ("GRANT UPDATE ON public.project_revision TO makerverse_app;",
             "REVOKE UPDATE ON public.project_revision FROM makerverse_app;"),
            ("GRANT SELECT ON public.project_revision TO makerverse_app WITH GRANT OPTION;",
             "REVOKE GRANT OPTION FOR SELECT ON public.project_revision FROM makerverse_app;"),
            ("GRANT EXECUTE ON FUNCTION public.prune_project_revisions_core(timestamptz,integer,uuid,boolean) TO makerverse_app;",
             "REVOKE EXECUTE ON FUNCTION public.prune_project_revisions_core(timestamptz,integer,uuid,boolean) FROM makerverse_app;"),
            ("ALTER DATABASE makerverse_acceptance OWNER TO makerverse_acceptance_app;",
             "ALTER DATABASE makerverse_acceptance OWNER TO postgres;")]:
            grant = grant.replace("makerverse_acceptance", database).replace("makerverse_production_app", login)
            revoke = revoke.replace("makerverse_acceptance", database).replace("makerverse_production_app", login)
            sql(grant)
            try:
                rejected = subprocess.run(DOCKER + ["run", "--rm", *common,
                    *[part for name in names for part in ("-e", name)], IMAGE], env=env, text=True,
                    capture_output=True, timeout=120)
                expected = ["database ownership or object privileges"]
                if grant.startswith("ALTER DATABASE"):
                    expected.append("database identity or privileges")
                if (rejected.returncode == 0 or not any(
                        validator + " is invalid: " + reason in rejected.stdout + rejected.stderr
                        for reason in expected)):
                    lines = [line[:500] for line in (rejected.stdout + rejected.stderr).splitlines()
                             if "Caused by:" in line or "Exception encountered" in line]
                    detail = "\n".join(lines[-5:])
                    for value in env.values():
                        if len(value) >= 8:
                            detail = detail.replace(value, "[redacted]")
                    raise RuntimeError("Disposable privilege rejection was not established\n" + detail)
            finally:
                sql(revoke)
        docker("run", "-d", "--name", app, *common, "-p", "127.0.0.1::8080",
               *[part for name in names for part in ("-e", name)], IMAGE)
        if docker("inspect", "--format", "{{.State.Running}}", app) != "true":
            raise RuntimeError("Local startup: " + startup_categories())
        server.app_port = int(docker("port", app, "8080/tcp").rsplit(":", 1)[1])
        threading.Thread(target=server.serve_forever, daemon=True).start()
        serving = True
        for _ in range(90):
            if docker("inspect", "--format", "{{.State.Running}}", app) != "true":
                raise RuntimeError("Disposable application exited during startup: " + startup_categories())
            try:
                connection = http.client.HTTPConnection("127.0.0.1", server.app_port, timeout=2)
                connection.request("GET", "/api/v1/health/ready")
                ready = connection.getresponse().status == 200
                connection.close()
                if ready: break
            except OSError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError("Persistent application did not become ready")
        browser("register", origin)
        sql((ROOT / "ops/postgres/verify-migrations.sql").read_text(encoding="utf-8"))
        sql("UPDATE app_user SET registration_status='ACTIVE', email_verified_at=now(), "
            "registration_expires_at=NULL WHERE email_normalized IN ('owner@example.invalid','other@example.invalid');")
        project = browser("save", origin)
        docker("restart", app)
        server.app_port = int(docker("port", app, "8080/tcp").rsplit(":", 1)[1])
        for _ in range(90):
            try:
                c = http.client.HTTPConnection("127.0.0.1", server.app_port, timeout=2)
                c.request("GET", "/api/v1/health/ready")
                ready = c.getresponse().status == 200
                c.close()
                if ready: break
            except OSError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError("Restarted application did not become ready")
        browser("reopen", origin, project)
        if screenshot_dir:
            def git_output(*arguments):
                return subprocess.check_output(["git", *arguments], cwd=ROOT, text=True).strip()
            metadata = {"source_commit": git_output("rev-parse", "HEAD"),
                        "working_tree_clean": not bool(git_output("status", "--porcelain")),
                        "image_id": docker("image", "inspect", "--format", "{{.Id}}", IMAGE),
                        "scope": "Local disposable TLS PostgreSQL and synthetic accounts; manual approval outstanding"}
            (screenshot_dir / "build.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
            print("Screenshots: " + str(screenshot_dir))
        print("PASS_LOCAL: " + profile + " TLS database, registration, save/update, restart, reopen, exports and ownership denial")
finally:
    if server:
        if serving: server.shutdown()
        server.server_close()
    if local_engine_verified:
        docker("rm", "-f", app, db, check=False)
        docker("network", "rm", network, check=False)
        docker("image", "rm", IMAGE, check=False)
