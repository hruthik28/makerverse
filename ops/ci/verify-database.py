"""Run migration, persistence and packaged browser checks on disposable CI Docker."""
import base64
import json
from datetime import datetime, timedelta, timezone
import os
import re
import secrets
import socket
import subprocess
import sys
import tempfile
import uuid
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "readiness"))
import ci_regression as receipt
from evaluate import ROOT, load, source_identity


def disposable_environment(environ):
    """Keep host feature flags and Compose overrides out of disposable runs."""
    env = {key: value for key, value in environ.items()
           if not key.upper().startswith(("MAKERVERSE_", "SPRING_", "COMPOSE_"))}
    env["COMPOSE_DISABLE_ENV_FILE"] = "1"
    return env


def browser_environment(env):
    """Enable private Book/Brick journeys only in the generated disposable project."""
    project = env.get("MAKERVERSE_E2E_PROJECT", "")
    if not re.fullmatch(r"makerverse-e2e-[0-9a-f]{32}", project):
        raise ValueError("A generated disposable project is required.")
    return dict(env, MAKERVERSE_SPRING_PROFILES_ACTIVE="makerverse-disposable-e2e",
                MAKERVERSE_APP_ORIGIN="http://127.0.0.1:5173",
                MAKERVERSE_PUBLIC_ORIGIN="https://mailpit-test.makerverse.invalid",
                MAKERVERSE_EMAIL_FROM="no-reply@makerverse.invalid",
                MAKERVERSE_EMAIL_DISPATCH_ENABLED="true",
                MAKERVERSE_CURSOR_ENABLED="true", MAKERVERSE_CURSOR_LISTING_ENABLED="true",
                MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64=env["MAKERVERSE_TEST_CURSOR_KEY"],
                MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED="true",
                MAKERVERSE_PROJECT_DETAIL_ENABLED="true", MAKERVERSE_PROJECT_RENAME_ENABLED="true",
                MAKERVERSE_PROJECT_LISTING_UI_ENABLED="true", MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE="2",
                MAKERVERSE_BOOK_CALCULATION_ENABLED="true", MAKERVERSE_BOOK_PERSISTENCE_ENABLED="true",
                MAKERVERSE_BOOK_EXPORT_ENABLED="true", MAKERVERSE_BRICK_CALCULATION_ENABLED="true",
                MAKERVERSE_BRICK_PERSISTENCE_ENABLED="true", MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED="true",
                MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED="true", MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED="true",
                MAKERVERSE_PAPER_INTEGRATION_ENABLED="true", MAKERVERSE_API_TARGET="http://127.0.0.1:8080")


BROWSER_SPECS = (
    "tests/accessibility.spec.ts", "tests/auth-flow.spec.ts", "tests/auth-pacing.spec.ts",
    "tests/book-calculation.spec.ts", "tests/brick-calculation.spec.ts", "tests/prototype.spec.ts",
    "tests/qa-accessibility-closure.spec.ts", "tests/visual-matrix.spec.ts",
)
BROWSER_SPECS = tuple('tests/' + name for name in receipt.required_specs())


def failed_browser_locations(report):
    """Return only allowlisted spec locations and result states from a JSON report."""
    locations = set()

    def visit(suite):
        for spec in suite.get("specs", []):
            name = str(spec.get("file", "")).replace("\\", "/").split("/")[-1]
            line = spec.get("line")
            if "tests/" + name not in BROWSER_SPECS or type(line) is not int or not 0 < line < 100000:
                continue
            for test in spec.get("tests", []):
                if test.get("status") != "expected":
                    locations.add((name, line))
        for child in suite.get("suites", []):
            visit(child)

    for suite in report.get("suites", []):
        visit(suite)
    return sorted(locations)[:100]


def failed_browser_assertions(report):
    """Extract repository-relative assertion locations without printing error text."""
    locations = set()

    def visit(suite):
        for spec in suite.get("specs", []):
            for test in spec.get("tests", []):
                if test.get("status") == "expected":
                    continue
                for result in test.get("results", []):
                    for error in result.get("errors", []):
                        location = error.get("location") or {}
                        name = str(location.get("file", "")).replace("\\", "/").split("/")[-1]
                        line = location.get("line")
                        if "tests/" + name in BROWSER_SPECS and type(line) is int and 0 < line < 100000:
                            locations.add((name, line))
                        for name, line in re.findall(r"tests[\\/]([a-z0-9.-]+\.ts):(\d+):\d+", str(error.get("stack", ""))):
                            if "tests/" + name in BROWSER_SPECS and 0 < int(line) < 100000:
                                locations.add((name, int(line)))
        for child in suite.get("suites", []):
            visit(child)

    for suite in report.get("suites", []):
        visit(suite)
    return sorted(locations)[:100]


def surefire_inventory(directory, total):
    """Read per-suite Surefire XML instead of relying on console formatting."""
    files = sorted(directory.glob("TEST-*.xml"))
    if not files or len(files) > 1000:
        raise RuntimeError("Missing or excessive backend test reports.")
    cases = {}
    for path in files:
        if path.is_symlink() or not path.is_file() or path.stat().st_size > 16 * 1024 * 1024:
            raise RuntimeError("Unsafe backend test report.")
        try:
            suite = ET.parse(path).getroot()
            name = suite.attrib["name"]
            count = int(suite.attrib["tests"])
            failures = [int(suite.attrib[key]) for key in ("failures", "errors", "skipped")]
            flakes = int(suite.attrib.get("flakes", "0"))
        except (ET.ParseError, KeyError, ValueError) as error:
            raise RuntimeError("Invalid backend test report.") from error
        if (suite.tag != "testsuite" or not re.fullmatch(r"[A-Za-z0-9_.$]+Test(?:\$[A-Za-z0-9_$]+)?", name)
                or name in cases or count < 1 or any(failures) or flakes != 0
                or len(suite.findall("testcase")) != count
                or any(child.tag in {"failure", "error", "skipped", "flakyFailure", "flakyError",
                                      "rerunFailure", "rerunError"}
                       for case in suite.findall("testcase") for child in case)):
            raise RuntimeError("Incomplete or duplicate backend test report.")
        cases[name] = count
    if sum(cases.values()) != total:
        raise RuntimeError("Backend class inventory does not match totals.")
    return cases


def main():
    arguments = sys.argv[1:]
    desktop = arguments == ["--local-desktop"] or arguments == ["--local-desktop", "--operations"]
    operations = arguments == ["--local-desktop", "--operations"]
    receipt_path = os.environ.get("MAKERVERSE_CI_REGRESSION_PATH")
    if receipt_path and (desktop or os.environ.get("GITHUB_ACTIONS") != "true"):
        raise SystemExit("Regression receipts require hosted CI.")
    if receipt_path:
        start = datetime.now(timezone.utc).isoformat()
        commit = receipt.git(ROOT, "rev-parse", "HEAD").decode().strip()
        identity = source_identity()
        committed, tool_identity = receipt.committed_identities(ROOT, commit)
        if identity != committed or receipt.working_tool_identity(ROOT) != tool_identity:
            raise SystemExit("Regression requires exact committed source and tooling.")
        run_id = os.environ["GITHUB_RUN_ID"]
    stages, backend = [], {}
    if arguments and not desktop:
        raise SystemExit("Use --local-desktop with optional --operations.")
    if not desktop and (os.environ.get("GITHUB_ACTIONS") != "true"
                        or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"):
        raise SystemExit("Use a GitHub-hosted runner or explicitly select local desktop.")
    if os.environ.get("DOCKER_HOST") or os.environ.get("DOCKER_CONTEXT"):
        raise SystemExit("Explicit Docker endpoints are not permitted.")
    docker = ["docker", "--context", "desktop-linux"] if desktop else ["docker"]
    context = ["docker", "context", "inspect"] + (["desktop-linux"] if desktop else [])
    endpoint = subprocess.check_output(
        context + ["--format", "{{.Endpoints.docker.Host}}"], text=True
    ).strip()
    if desktop and endpoint != "npipe:////./pipe/dockerDesktopLinuxEngine":
        raise SystemExit("Expected the local Docker Desktop Linux named pipe.")
    if not desktop and not endpoint.startswith("unix:///var/run/docker.sock"):
        raise SystemExit("Expected the GitHub-hosted local Docker socket.")
    for port in (8080, 8025, 5173):
        with socket.socket() as probe:
            try:
                probe.bind(("127.0.0.1", port))
            except OSError:
                raise SystemExit(f"Local port {port} is already in use.") from None
    project = "makerverse-e2e-" + uuid.uuid4().hex
    env = disposable_environment(os.environ)
    for name in (
        "MAKERVERSE_DB_ADMIN_PASSWORD", "MAKERVERSE_DATABASE_PASSWORD",
        "MAKERVERSE_MIGRATION_DATABASE_PASSWORD", "MAKERVERSE_RATE_LIMIT_HMAC_KEY",
        "MAKERVERSE_TEST_CSRF_KEY", "MAKERVERSE_TEST_OUTBOX_KEY",
        "MAKERVERSE_TEST_RATE_LIMIT_KEY", "MAKERVERSE_TEST_CURSOR_KEY",
    ):
        env[name] = base64.b64encode(secrets.token_bytes(32)).decode()
    env.update({
        "MAKERVERSE_E2E_PROJECT": project,
        "MAKERVERSE_TEST_DISPOSABLE_DATABASES": "true",
        "MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID": str(uuid.uuid4()),
        "MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH": str(uuid.uuid4()),
        "MAKERVERSE_CURSOR_ACTIVE_KEY_ID": "ci-cursor",
        "MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT": (datetime.now(timezone.utc) - timedelta(days=1)).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "MAKERVERSE_CSRF_KEY_ID": "integration-v1",
        "MAKERVERSE_CSRF_KEY": env["MAKERVERSE_TEST_CSRF_KEY"],
        "MAKERVERSE_EMAIL_OUTBOX_KEY_ID": "integration-outbox-v1",
        "MAKERVERSE_EMAIL_OUTBOX_KEY": env["MAKERVERSE_TEST_OUTBOX_KEY"],
        "MAKERVERSE_APP_ORIGIN": "http://127.0.0.1:8080",
    })
    compose = docker + ["compose", "--project-name", project, "--profile", "tests",
               "-f", "compose.yaml", "-f", "ops/ci/compose.packaged.yaml"]

    def run(label, command, report_directory=None):
        print("Checking " + label, flush=True)
        result = subprocess.run(command, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        # Logs can contain database diagnostics. Keep them out of public CI output.
        summaries = re.findall(r"(?m)^\[INFO\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)\s*$", result.stdout)
        if summaries:
            total, failures, errors, skipped = map(int, summaries[-1])
            print(f"Maven totals: reported={total} passed={total-failures-errors-skipped} skipped={skipped} failures={failures} errors={errors}", flush=True)
        for count, outcome in re.findall(r"(?m)^\s*(\d+) (passed|failed|skipped) \([^)]+\)", result.stdout):
            print(f"Browser tests {outcome}={count}", flush=True)
        if result.returncode:
            report_path = env.get("PLAYWRIGHT_JSON_OUTPUT_FILE")
            if label == "disposable authenticated browser suite" and report_path:
                try:
                    report = json.loads(Path(report_path).read_text(encoding="utf-8"))
                    for name, line in failed_browser_locations(report):
                        print(f"Failed browser location: tests/{name}:{line}", flush=True)
                    for name, line in failed_browser_assertions(report):
                        print(f"Browser assertion location: tests/{name}:{line}", flush=True)
                except (OSError, ValueError, TypeError, AttributeError):
                    print("Browser diagnostic report unavailable.", flush=True)
            for location in sorted(set(re.findall(r"\[chromium\] › (tests/[a-z0-9.-]+\.ts:\d+:\d+)", result.stdout))):
                if re.search(r"\d+\) \[chromium\] › " + re.escape(location), result.stdout):
                    print("Failed browser test:", location, flush=True)
            for matcher in sorted(set(re.findall(r"Error: expect\([^\n]*?\)\.(to[A-Za-z]+)\(", result.stdout))):
                print("Browser assertion:", matcher, flush=True)
            for clue in ("no space left on device", "failed to solve", "failed to fetch",
                         "failed to compute cache key", "connection refused", "connection reset", "timed out",
                         "non-resolvable parent POM", "checksum validation failed", "too many requests",
                         "failed to download", "TLS handshake timeout", "no matching manifest",
                         "temporary failure in name resolution", "service did not complete successfully",
                         "unhealthy", "not found", "pull access denied", "no such file or directory",
                         "Distinct disposable clusters required", "Restored structure or privileges differ",
                         "Restored table data mismatch", "password authentication failed", "connection refused",
                         "permission denied", "does not exist", "could not translate host name",
                         "Archive integrity mismatch", "cleanup failed"):
                if clue.lower() in result.stdout.lower():
                    print("Diagnostic category:", clue, flush=True)
            for line in result.stdout.splitlines():
                match = re.search(r"Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+(?:.*?<<< (?:FAILURE|ERROR)!)?", line)
                if match and ("<<<" in line or "[ERROR] Tests run:" in line):
                    class_name = re.search(r"-- in ([A-Za-z0-9_.$]+)", line)
                    print(match.group(0), class_name.group(1) if class_name else "", flush=True)
                failure = re.search(r"\[ERROR\] (?:Failures|Errors): [0-9]+", line)
                if failure:
                    print(failure.group(0), flush=True)
                case = re.search(r"\[ERROR\]\s+([A-Za-z0-9_.$]+(?:\[[0-9]+\])?):[0-9]+.*?»\s+([A-Za-z0-9_.$]+)", line)
                if case:
                    print("Failed test", case.group(1), case.group(2), flush=True)
            if "BUILD FAILURE" in result.stdout:
                print("Maven build failed.", flush=True)
            raise RuntimeError(f"{label} failed with exit code {result.returncode}; inspect in an isolated reproduction.")
        if receipt_path and label in receipt.STAGES:
            stages.append(label)
        if report_directory is not None:
            group = "ordinary" if label == "PostgreSQL backend tests" else label
            if len(summaries) != 1 or any(int(n) for n in summaries[0][1:]):
                raise RuntimeError("Incomplete backend Maven totals.")
            backend[group] = surefire_inventory(report_directory, int(summaries[0][0]))

    def run_backend(label, selection, build=False):
        command = compose + ["run"] + (["--build"] if build else []) + ["--rm"]
        if not receipt_path:
            run(label, command + ["backend-tests", "mvn", "-B", "-Dtest=" + selection, "test"])
            return
        # Each invocation gets an empty private directory, so stale reports cannot
        # contribute to the inventory. The container writes only disposable reports.
        with tempfile.TemporaryDirectory(prefix="makerverse-surefire-") as temporary:
            reports = Path(temporary).resolve()
            mount = str(reports) + ":/workspace/target/surefire-reports"
            run(label, command + ["--volume", mount, "backend-tests", "mvn", "-B",
                                  "-Dtest=" + selection, "test"], reports)

    try:
        run("migrations and schema privileges", compose + ["run", "--build", "--rm", "migration-check"])
        # Clock tests require a fenced schema. HTTP listing tests require a provisioned
        # clock and fence it on completion, so run those suites separately.
        ordinary = "*,!PaperProjectHttpPostgresIntegrationTest,!CursorProjectListingPostgresIntegrationTest"
        run_backend("PostgreSQL backend tests", ordinary, build=True)
        for suite in ("PaperProjectHttpPostgresIntegrationTest", "CursorProjectListingPostgresIntegrationTest"):
            run("disposable clock provisioning", compose + ["run", "--rm", "cursor-clock-provisioner"])
            run_backend(suite, suite)
        run("disposable backup and restore", compose + ["exec", "-T", "-e", "MAKERVERSE_TEST_DISPOSABLE_DATABASES=true", "database", "sh",
            "/ops/postgres/verify-disposable-backup.sh", project])
        run("disposable recovery cluster", compose + ["up", "--detach", "--wait", "--wait-timeout", "120", "recovery-db"])
        run("cross-cluster backup and restore", compose + ["exec", "-T", "recovery-db", "sh",
            "/ops/postgres/verify-cross-cluster-disposable.sh", project])
        run("restore disposable clock for packaged startup", compose + ["run", "--rm", "cursor-clock-provisioner"])
        run("packaged application readiness", compose + ["up", "--build", "--detach", "--wait",
            "--wait-timeout", "180", "app"])
        env["MAKERVERSE_SMOKE_URL"] = "http://127.0.0.1:8080"
        npm = "npm.cmd" if os.name == "nt" else "npm"
        run("packaged browser smoke", [npm, "--prefix", "frontend", "run", "test:smoke"])
        # The public Paper runtime stays disabled. Its private domain and
        # persistence suites run above. Exercise the remaining browser journeys
        # against this isolated app and its loopback-only Mailpit.
        browser_env = browser_environment(env)
        env.update(browser_env)
        run("disposable browser application", compose + ["up", "--detach", "--wait", "--wait-timeout", "180",
                                                          "--force-recreate", "app", "mailpit"])
        browser_command = [npm, "--prefix", "frontend", "run", "test:e2e:browser", "--", *BROWSER_SPECS]
        if receipt_path:
            with tempfile.TemporaryDirectory() as temp:
                import json
                report = Path(temp) / "browser.json"
                env["PLAYWRIGHT_JSON_OUTPUT_FILE"] = str(report)
                run("browser discovery", browser_command + ["--list", "--reporter=json"])
                discovered = receipt.browser_cases(json.loads(report.read_text(encoding="utf-8")), discovery=True)
                report.unlink()
                run("disposable authenticated browser suite", browser_command + ["--reporter=json"])
                passed = receipt.browser_cases(json.loads(report.read_text(encoding="utf-8")))
                if passed != discovered:
                    raise RuntimeError("Executed browser tests differ from discovery.")
                print(f"Verified browser cases={len(passed)}", flush=True)
                del env["PLAYWRIGHT_JSON_OUTPUT_FILE"]
        else:
            run("disposable authenticated browser suite", browser_command + ["--reporter=line"])
        if operations:
            run("disposable operational probes", ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                "-Command", "& './ops/readiness/Test-DisposableOperations.ps1' "
                "-Project $env:MAKERVERSE_E2E_PROJECT -DockerContextArgs @('--context','desktop-linux')"])
    finally:
        # The name is generated here and belongs only to this run.
        run("disposable cleanup", compose + ["down", "--volumes", "--remove-orphans", "--rmi", "local"])
        for arguments in (["ps", "--all", "--quiet"], ["volume", "ls", "--quiet"], ["network", "ls", "--quiet"]):
            remaining = subprocess.check_output(docker + arguments + ["--filter", "label=com.docker.compose.project=" + project], text=True)
            if remaining.strip():
                raise RuntimeError("Disposable Compose resources remain.")
        print("Disposable containers, volumes and networks removed.", flush=True)
    if receipt_path:
        record = dict(schemaVersion=1, repository="hruthik28/makerverse", runId=run_id,
                      sourceCommit=commit, sourceIdentity=identity, sourceIdentityAfterRun=source_identity(),
                      toolIdentity=tool_identity, startUtc=start, endUtc=datetime.now(timezone.utc).isoformat(),
                      exitCode=0, cleanupVerified=True, stages=stages, backend=backend,
                      browser=dict(discovered=discovered, passed=passed))
        receipt.validate(ROOT, record, identity)
        output = Path(receipt_path)
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
