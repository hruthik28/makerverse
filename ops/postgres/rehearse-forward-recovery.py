"""Rehearse read-only forward recovery on a disposable PostgreSQL database."""
import base64
import collections
import datetime
import hashlib
import http.client
import http.cookies
import json
import os
from pathlib import Path
import secrets
import subprocess
import sys
import threading
import time
import uuid

import argparse
import re
import tempfile
from forward_recovery_database import (provision as provision_database, verify_migrations,
                                       project_fingerprints, verify_foreign_keys)

ROOT = Path(__file__).resolve().parents[2]
RUN = "mv-forward-" + uuid.uuid4().hex[:12]
DB, APP = RUN + "-db", RUN + "-app"
OUT = IMAGE = SOURCE = RECOVERY_IMAGE = RECOVERY_SOURCE = None
OPTIONS = None
stage = "setup"

def client_environment():
    # Docker needs the local executable search path and user configuration.
    allowed = ("PATH", "PATHEXT", "SYSTEMROOT", "WINDIR", "USERPROFILE", "HOME",
               "APPDATA", "LOCALAPPDATA", "TEMP", "TMP", "HOMEDRIVE", "HOMEPATH")
    return {key: os.environ[key] for key in allowed if key in os.environ}

def run(args, data=None, env=None, allow=False):
    p = subprocess.run(args, input=data, capture_output=True, env=env or client_environment(),
                       timeout=300)
    if p.returncode and not allow:
        raise RuntimeError("command failed")
    return p.stdout

def dx(*args, data=None):
    return run(["docker", "exec", *args], data)

def verify_local_docker():
    overrides = ("DOCKER_HOST", "DOCKER_CONTEXT", "DOCKER_CONFIG", "DOCKER_TLS_VERIFY",
                 "DOCKER_CERT_PATH", "DOCKER_API_VERSION")
    if any(os.environ.get(key) for key in overrides):
        raise ValueError("Docker connection overrides are not permitted")
    context = run(["docker", "context", "show"]).decode().strip()
    if not re.fullmatch(r"[A-Za-z0-9_.-]+", context):
        raise ValueError("Invalid Docker context")
    endpoint = json.loads(run(["docker", "context", "inspect", context,
                               "--format", "{{json .Endpoints.docker.Host}}"]))
    local_pipe = endpoint == "npipe:////./pipe/dockerDesktopLinuxEngine"
    local_socket = endpoint == "unix:///var/run/docker.sock" or bool(
        re.fullmatch(r"unix:///run/user/[0-9]+/docker\.sock", endpoint))
    if not (local_pipe or local_socket):
        raise ValueError("A local Docker Linux endpoint is required")
    if run(["docker", "info", "--format", "{{.OSType}}"]).decode().strip() != "linux":
        raise ValueError("A local Linux Docker engine is required")

def verify_background_profiles(commit):
    paths = ("identity/AccountDataCleanup.java", "identity/EmailOutboxDispatcher.java",
             "platform/projects/ProjectReceiptRetentionJob.java",
             "platform/projects/ProjectRevisionRetentionJob.java")
    for path in paths:
        source = run(["git", "-C", str(ROOT), "show",
                      commit + ":backend/src/main/java/com/makerverse/" + path]).decode("utf-8")
        if '@Profile("!forward-recovery")' not in source or "@Scheduled" not in source:
            raise ValueError("Scheduled job recovery profile exclusion missing")

def sql(query, database="makerverse_production"):
    return dx("-i", DB, "psql", "-X", "-q", "-A", "-t", "-v", "ON_ERROR_STOP=1",
              "-h", "/var/run/postgresql", "-U", "postgres", "-d", database, data=query.encode())

def stop(name):
    label = run(["docker", "inspect", "--format", '{{index .Config.Labels "makerverse.forward-recovery"}}', name], allow=True)
    if label.decode().strip() == RUN:
        run(["docker", "rm", "-f", "-v", name])
        remaining = run(["docker", "inspect", "--format",
                         '{{index .Config.Labels "makerverse.forward-recovery"}}', name], allow=True)
        if remaining.decode().strip() == RUN:
            raise RuntimeError("Disposable container cleanup failed")

def provision():
    global stage
    stage = "isolated database restore"
    return provision_database(run=run, dx=dx, sql=sql, db=DB, root=ROOT, output=OUT,
                              snapshot_dir=OPTIONS.snapshot_dir, snapshot_sha256=OPTIONS.snapshot_sha256,
                              project=OPTIONS.project, docker_env=client_environment())

def start(pwd, recovery=False):
    global stage
    stage = "application startup"
    clock = json.loads(sql("SELECT jsonb_build_object('state',lifecycle_state,'lineage',lineage_id,'epoch',authority_epoch) FROM database_clock_watermark;"))
    if clock["state"] == "FENCED":
        lineage, epoch = str(uuid.uuid4()), str(uuid.uuid4())
        provision = (ROOT / "ops/postgres/provision-disposable-cursor-clock.sql").read_text(encoding="utf-8")
        sql("SELECT set_config('makerverse.e2e.lineage','" + lineage + "',false); SELECT set_config('makerverse.e2e.epoch','" + epoch + "',false); SELECT set_config('makerverse.e2e.evidence','isolated-forward-recovery',false);" + provision[provision.index("DO $provision$"):])
        clock = {"state":"ACTIVE", "lineage":lineage, "epoch":epoch}
    assert clock["state"] == "ACTIVE"
    env = {"SPRING_PROFILES_ACTIVE":"production,production-studios",
        "JAVA_TOOL_OPTIONS":"-Duser.timezone=UTC",
        "MAKERVERSE_DATABASE_URL":"jdbc:postgresql://localhost:5432/makerverse_production?sslmode=verify-full&sslrootcert=/run/test-ca.crt",
        "MAKERVERSE_DATABASE_USER":"makerverse_production_app", "MAKERVERSE_DATABASE_PASSWORD":pwd,
        "MAKERVERSE_PRODUCTION_DATABASE_NAME":"makerverse_production", "MAKERVERSE_PRODUCTION_DATABASE_HOST":"localhost",
        "MAKERVERSE_PRODUCTION_DATABASE_PORT":"5432", "MAKERVERSE_PRODUCTION_DATABASE_ROLE":"makerverse_production_app",
        "MAKERVERSE_APP_ORIGIN":"https://studio.example.test", "MAKERVERSE_PUBLIC_ORIGIN":"https://studio.example.test",
        "MAKERVERSE_EMAIL_DISPATCH_ENABLED":"true", "MAKERVERSE_SMTP_STARTTLS":"true",
        "MAKERVERSE_SMTP_HOST":"127.0.0.1", "MAKERVERSE_SMTP_PORT":"1", "MAKERVERSE_SMTP_USERNAME":"local-test",
        "MAKERVERSE_SMTP_PASSWORD":secrets.token_hex(32), "MAKERVERSE_EMAIL_FROM":"test@example.invalid",
        "MAKERVERSE_CSRF_KEY_ID":"local-csrf", "MAKERVERSE_EMAIL_OUTBOX_KEY_ID":"local-outbox",
        "MAKERVERSE_CURSOR_ACTIVE_KEY_ID":"local-cursor",
        "MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT":(datetime.datetime.now(datetime.timezone.utc)-datetime.timedelta(days=1)).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID":clock["lineage"], "MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH":clock["epoch"]}
    for key in ("MAKERVERSE_CSRF_KEY","MAKERVERSE_EMAIL_OUTBOX_KEY","MAKERVERSE_RATE_LIMIT_HMAC_KEY","MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64"):
        env[key] = base64.b64encode(secrets.token_bytes(32)).decode()
    for key in ("MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED","MAKERVERSE_PROJECT_DETAIL_ENABLED","MAKERVERSE_PROJECT_RENAME_ENABLED","MAKERVERSE_BOOK_CALCULATION_ENABLED","MAKERVERSE_BOOK_PERSISTENCE_ENABLED","MAKERVERSE_BOOK_EXPORT_ENABLED","MAKERVERSE_BRICK_CALCULATION_ENABLED","MAKERVERSE_BRICK_PERSISTENCE_ENABLED","MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED","MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED","MAKERVERSE_CURSOR_ENABLED","MAKERVERSE_CURSOR_LISTING_ENABLED"):
        env[key] = "true"
    env["MAKERVERSE_PAPER_INTEGRATION_ENABLED"] = "false"
    if recovery:
        env.update(SPRING_PROFILES_ACTIVE="production,production-studios,forward-recovery",
                   MAKERVERSE_RECOVERY_READ_ONLY="true",
                   MAKERVERSE_RECOVERY_READ_ONLY_ACK="read-only-forward-recovery")
    args = ["docker","run","--name",APP,"--label","makerverse.forward-recovery="+RUN,"--pull","never",
            "--network","container:"+DB,"--log-driver","none","--mount",
            "type=bind,source="+str(OUT/"server.crt")+",target=/run/test-ca.crt,readonly"]
    for key in env:
        if key.startswith("MAKERVERSE_") or key in ("SPRING_PROFILES_ACTIVE","JAVA_TOOL_OPTIONS"):
            args += ["-e",key]
    proc=subprocess.Popen(args+[RECOVERY_IMAGE if recovery else IMAGE],env={**client_environment(), **env},
                          stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    lines=collections.deque(maxlen=1000)
    def drain():
        for line in iter(proc.stdout.readline,b""): lines.append(line.decode(errors="replace"))
    threading.Thread(target=drain,daemon=True).start()
    for _ in range(60):
        try:
            if call("/api/v1/health/ready")[0] == 200:
                return
        except Exception:
            pass
        if proc.poll() is not None: break
        time.sleep(1)
    import re
    log="".join(lines)
    patterns=("Production studios configuration is invalid: [a-zA-Z ._-]+",
        "Production configuration is incomplete", "SSLHandshakeException", "PKIX",
        "permission denied", "Connection refused", "Caused by: [a-zA-Z0-9_.]+Exception")
    print("Startup categories", [pat for pat in patterns if re.search(pat,log,re.I)])
    print("Studio reason",re.findall(patterns[0],log))
    raise RuntimeError("application startup timeout")

class Socket:
    def __init__(self, data): self.data=data
    def makefile(self, *args, **kwargs):
        import io
        return io.BytesIO(self.data)

cookies = {}
token = ""
def call(path, method="GET", body=None, deadline=False):
    headers = {"Host":"studio.example.test","Origin":"https://studio.example.test","Connection":"close"}
    if cookies: headers["Cookie"] = "; ".join(k+"="+v for k,v in cookies.items())
    if method == "POST": headers["X-CSRF-TOKEN"] = token
    if deadline: headers["Mutation-Not-After"] = (datetime.datetime.now(datetime.timezone.utc)+datetime.timedelta(seconds=120)).strftime("%Y-%m-%dT%H:%M:%S.000000Z")
    raw = json.dumps(body).encode() if body is not None else b""
    if body is not None: headers.update({"Content-Type":"application/json","Content-Length":str(len(raw))})
    request = (method+" "+path+" HTTP/1.1\r\n"+"".join(k+": "+v+"\r\n" for k,v in headers.items())+"\r\n").encode()+raw
    result = dx("-i",DB,"bash","-c","exec 3<>/dev/tcp/127.0.0.1/8080; cat >&3; cat <&3",data=request)
    response = http.client.HTTPResponse(Socket(result)); response.begin()
    for key,value in response.getheaders():
        if key.lower()=="set-cookie":
            parsed=http.cookies.SimpleCookie(); parsed.load(value)
            for k,v in parsed.items(): cookies[k]=v.value
    payload=response.read()
    try: obj=json.loads(payload)
    except (ValueError,UnicodeDecodeError): obj={}
    return response.status,obj,payload

def require(path, expected=200, method="GET", body=None, deadline=False):
    status,obj,raw = call(path,method,body,deadline)
    if status != expected: raise AssertionError("HTTP status "+str(status)+" expected "+str(expected))
    return obj,raw

def csrf():
    global token
    token=require("/api/v1/auth/csrf")[0]["csrfToken"]

def login(email,password):
    global token
    cookies.clear(); csrf()
    token=require("/api/v1/auth/login",method="POST",body=dict(email=email,password=password))[0]["csrfToken"]

def exercise(pwd):
    global stage
    stage = "candidate writes"
    email="forward-"+uuid.uuid4().hex+"@example.invalid"; password=secrets.token_urlsafe(32)
    csrf()
    status,_,_=call("/api/v1/auth/registrations","POST",dict(email=email,password=password))
    assert status in (200,202)
    sql("UPDATE app_user SET registration_status='ACTIVE', email_verified_at=now(), registration_expires_at=NULL WHERE email_normalized='"+email+"';")
    login(email,password)
    bookcfg=dict(bindingType="SADDLE_STITCH",printedPageCount=24,signatureCapacity=24,trimWidthMm="148",trimHeightMm="210",sheetWidthMm="320",sheetHeightMm="230",stockThicknessMm="0.10",margins=dict(topMm="5",rightMm="5",bottomMm="5",leftMm="5"))
    brickcfg=dict(studio="BRICK",catalogueVersion=1,placements=[dict(placementId=str(uuid.uuid4()),partCode="unit",color="red",x=0,y=0,z=0,rotationCode="0")],inventory=[])
    book=require("/api/v1/book/saved-configurations",201,"POST",dict(operationId=str(uuid.uuid4()),configuration=bookcfg),True)[0]
    brick=require("/api/v1/brick/saved-configurations",201,"POST",dict(configuration=brickcfg))[0]
    bookcfg["printedPageCount"]=32
    book2=require("/api/v1/book/saved-configurations/"+book["projectId"]+"/revisions",200,"POST",dict(requestId=str(uuid.uuid4()),expectedVersion=1,configuration=bookcfg),True)[0]
    # Brick save contract uses the same project revision endpoint.
    brickcfg["placements"][0]["color"]="blue"
    brick2=require("/api/v1/brick/saved-configurations/"+brick["projectId"]+"/revisions",200,"POST",dict(expectedVersion=1,configuration=brickcfg))[0]
    stage = "candidate restart"
    stop(APP)
    start(pwd)
    login(email,password)
    for studio, record in (("book",book2),("brick",brick2)):
        saved,_=require("/api/v1/"+studio+"/saved-configurations/"+record["projectId"]+"/revisions/2")
        assert saved["revisionId"] == record["revisionId"]
        assert saved["configuration"] == record["configuration"]
    stage = "interrupted deployment and forward restart"
    stop(APP)
    start(pwd, recovery=True)
    login(email,password)
    stage = "recovery reads and exports"
    status, problem, _ = call("/api/v1/brick/saved-configurations","POST",dict(configuration=brickcfg))
    assert status == 503 and problem.get("code") == "RECOVERY_READ_ONLY"
    status, problem, _ = call("/api/v1/book/saved-configurations","POST",dict(operationId=str(uuid.uuid4()),configuration=bookcfg),True)
    assert status == 503 and problem.get("code") == "RECOVERY_READ_ONLY"
    for studio,original,record in (("book",book,book2),("brick",brick,brick2)):
        pid=record["projectId"]
        for version in (1,2):
            saved,_=require("/api/v1/"+studio+"/saved-configurations/"+pid+"/revisions/"+str(version))
            expected = original if version == 1 else record
            assert saved["revisionVersion"]==version
            assert saved["revisionId"] == expected["revisionId"]
            assert saved["configuration"] == expected["configuration"]
        for fmt in ("PDF","SVG") if studio=="book" else ("PDF","CSV"):
            _,raw=require("/api/v1/projects/"+pid+"/exports",200,"POST",dict(revisionId=record["revisionId"],format=fmt))
            assert len(raw)>20
            if fmt == "PDF": assert raw.startswith(b"%PDF-")
            if fmt == "SVG": assert raw.startswith(b"PK")
    stage = "integrity"
    counts=json.loads(sql("SELECT jsonb_build_object('book',(SELECT count(*) FROM book_configuration b JOIN project_revision r ON r.id=b.revision_id WHERE r.project_id='"+book["projectId"]+"'),'brick',(SELECT count(*) FROM brick_configuration b JOIN project_revision r ON r.id=b.revision_id WHERE r.project_id='"+brick["projectId"]+"'));"))
    assert counts=={"book":2,"brick":2}
    return counts, (book["projectId"], brick["projectId"])

def main():
    global OUT, IMAGE, SOURCE, RECOVERY_IMAGE, RECOVERY_SOURCE, OPTIONS, stage
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate-image", required=True, help="Local Docker configuration ID")
    parser.add_argument("--candidate-commit", required=True)
    parser.add_argument("--recovery-image", required=True, help="Local Docker configuration ID")
    parser.add_argument("--recovery-commit", required=True)
    parser.add_argument("--snapshot-dir", type=Path)
    parser.add_argument("--snapshot-sha256")
    parser.add_argument("--project")
    parser.add_argument("--clean", action="store_true", help="Use a fresh synthetic database")
    parser.add_argument("--output", type=Path, help="Write sanitized JSON evidence to a new file")
    OPTIONS = parser.parse_args()
    if OPTIONS.clean == bool(OPTIONS.snapshot_dir):
        parser.error("Select exactly one of --clean or --snapshot-dir")
    for image in (OPTIONS.candidate_image, OPTIONS.recovery_image):
        if not re.fullmatch(r"sha256:[0-9a-f]{64}", image):
            parser.error("Image must be an immutable local Docker configuration ID")
    for commit in (OPTIONS.candidate_commit, OPTIONS.recovery_commit):
        if not re.fullmatch(r"[0-9a-f]{40}", commit):
            parser.error("Full source commit required")
    IMAGE, SOURCE = OPTIONS.candidate_image, OPTIONS.candidate_commit
    RECOVERY_IMAGE, RECOVERY_SOURCE = OPTIONS.recovery_image, OPTIONS.recovery_commit
    local_verified = False
    try:
        verify_local_docker()
        local_verified = True
        verify_background_profiles(RECOVERY_SOURCE)
        for image, commit in ((IMAGE, SOURCE), (RECOVERY_IMAGE, RECOVERY_SOURCE)):
            actual=run(["docker","image","inspect","--format",'{{.Id}} {{index .Config.Labels "org.opencontainers.image.revision"}}',image]).decode().strip()
            if actual != image+" "+commit:
                raise ValueError("Image revision mismatch")
        with tempfile.TemporaryDirectory(prefix="makerverse-recovery-") as temp:
            OUT = Path(temp)
            pwd=provision()
            migration_count=verify_migrations(sql, ROOT)
            existing=project_fingerprints(sql)
            start(pwd)
            counts, created_projects=exercise(pwd)
            if project_fingerprints(sql, created_projects) != existing:
                raise ValueError("Pre-existing project records changed")
            verify_foreign_keys(sql)
            if verify_migrations(sql, ROOT) != migration_count:
                raise ValueError("Migration history changed")
            report=dict(schemaVersion=1,status="PASS_LOCAL",evidenceKind="unsigned-local-rehearsal",
                mode="forward",recoveryMode="read-only",
                state="clean" if OPTIONS.clean else "populated",
                candidate=dict(commit=SOURCE,localDockerConfigId=IMAGE),
                recovery=dict(commit=RECOVERY_SOURCE,localDockerConfigId=RECOVERY_IMAGE),
                snapshotSha256=OPTIONS.snapshot_sha256, migrationCount=migration_count,
                checks=dict(isolatedRestore=not OPTIONS.clean,candidateCreateUpdateRestart=True,
                    recoveryReadExports=True,dataIntegrity=True,migrationCompatibility=True,
                    interruptedDeploymentRecovery=True,businessWritesRejected=True,
                    backgroundJobsDisabled=True,preExistingProjectsPreserved=True,
                    foreignKeysValidated=True,tcpPasswordRequired=True,roleSeparationVerified=True),
                preExistingCounts={table: value["count"] for table, value in existing.items()},
                counts=counts,completedAt=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                limitations=["Scheduled-job exclusions checked in source; no independent runtime bean inventory",
                             "Local Docker configuration IDs are not published manifest digests",
                             "Read-only forward recovery is not historical-artifact rollback",
                             "No production connection or writes"])
    except Exception as exc:
        print("FAIL_LOCAL at",stage,"category",type(exc).__name__)
        safe = ("TCP authentication is not restricted to SCRAM",
                "Unauthenticated TCP superuser access was accepted",
                "Application password accepted for a privileged role",
                "Application TCP identity verification failed",
                "Pre-existing project records changed")
        if str(exc) in safe:
            print(str(exc))
        return 1
    finally:
        if local_verified:
            try:
                stop(APP)
            finally:
                stop(DB)
            remaining = run(["docker", "ps", "-a", "--filter", "label=makerverse.forward-recovery=" + RUN,
                             "--format", "{{.Names}}"])
            if remaining.strip():
                raise RuntimeError("Disposable resources remain")
    report["cleanupConfirmed"] = True
    encoded=json.dumps(report,indent=2)+"\n"
    if OPTIONS.output:
        with OPTIONS.output.open("x",encoding="utf-8") as file: file.write(encoded)
    print(encoded, end="")
    return 0

if __name__ == "__main__":
    sys.exit(main())
