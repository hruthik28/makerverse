"""Disposable loopback PostgreSQL TLS test. Never accepts a DSN."""
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import tempfile

from verify_runtime_tls import connection_info, statements, summarize


CREATE_CERT = """
$ErrorActionPreference = 'Stop'
foreach ($name in @('server', 'unrelated')) {
    $rsa = [System.Security.Cryptography.RSA]::Create(2048)
    try {
        $request = [System.Security.Cryptography.X509Certificates.CertificateRequest]::new(
            'CN=localhost', $rsa, [System.Security.Cryptography.HashAlgorithmName]::SHA256,
            [System.Security.Cryptography.RSASignaturePadding]::Pkcs1)
        $san = [System.Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
        $san.AddDnsName('localhost')
        $request.CertificateExtensions.Add($san.Build())
        $cert = $request.CreateSelfSigned([DateTimeOffset]::UtcNow.AddMinutes(-5), [DateTimeOffset]::UtcNow.AddDays(1))
        try {
            [IO.File]::WriteAllText((Join-Path $env:MV_FIXTURE_ROOT "$name.crt"), $cert.ExportCertificatePem())
            if ($name -eq 'server') {
                [IO.File]::WriteAllText((Join-Path $env:MV_FIXTURE_ROOT 'data/server.key'), $rsa.ExportPkcs8PrivateKeyPem())
            }
        } finally { $cert.Dispose() }
    } finally { $rsa.Dispose() }
}
"""


def run(bin_dir):
    suffix = ".exe" if os.name == "nt" else ""
    env = {k: v for k, v in os.environ.items() if not k.upper().startswith("PG")}

    def command(args, *, input=None, success=True, quiet=False, custom_env=None):
        output = subprocess.DEVNULL if quiet else subprocess.PIPE
        result = subprocess.run(list(map(str, args)), input=input, text=True, env=custom_env or env,
                                stdout=output, stderr=output, timeout=180)
        if (result.returncode == 0) != success:
            raise RuntimeError("Disposable command returned an unexpected status")
        return result.stdout

    with tempfile.TemporaryDirectory(prefix="makerverse-tls-") as tmp:
        root = Path(tmp)
        data = root / "data"
        command([bin_dir / ("initdb" + suffix), "-D", data, "-U", "postgres",
                 "--auth=trust", "--no-locale"])
        command(["pwsh", "-NoProfile", "-NonInteractive", "-Command", CREATE_CERT],
                custom_env={**env, "MV_FIXTURE_ROOT": str(root)})
        (data / "server.key").chmod(0o600)
        shutil.copyfile(root / "server.crt", data / "server.crt")
        with (data / "postgresql.conf").open("a", encoding="utf-8") as config:
            config.write("\nssl = on\n")
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            port = sock.getsockname()[1]
        ctl = bin_dir / ("pg_ctl" + suffix)
        psql = bin_dir / ("psql" + suffix)
        started = False
        try:
            command([ctl, "-D", data, "-l", root / "server.log", "-o",
                     f"-h 127.0.0.1 -p {port}", "-w", "start"], quiet=True)
            started = True
            service = root / "services.conf"
            service.write_text(f"[fixture]\nport={port}\nuser=postgres\n", encoding="ascii")
            probe_env = {**env, "PGSERVICEFILE": str(service)}
            info = connection_info("fixture", "localhost", "postgres", root / "server.crt")
            base = [psql, "-X", "-qAt", "-w", "-v", "ON_ERROR_STOP=1", "--dbname"]
            output = command([*base, info], input=statements("postgres"), custom_env=probe_env)
            if summarize(output)["status"] != "PASS":
                raise RuntimeError("Disposable TLS observation failed")
            # Resolve to the same local server while deliberately mismatching its name.
            wrong_host = info.replace("host=localhost", "host=wrong.invalid hostaddr=127.0.0.1")
            command([*base, wrong_host], input=statements("postgres"), success=False, custom_env=probe_env)
            wrong_ca = connection_info("fixture", "localhost", "postgres", root / "unrelated.crt")
            command([*base, wrong_ca], input=statements("postgres"), success=False, custom_env=probe_env)
        finally:
            if started:
                command([ctl, "-D", data, "-m", "fast", "-w", "stop"], quiet=True)
    print(json.dumps({"scope": "disposable-loopback-postgresql", "tls": "PASS",
                      "wrongHostnameRejected": True, "wrongCaRejected": True,
                      "runtimeSessionSampling": "PASS"}, sort_keys=True))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Supply the local PostgreSQL bin directory")
    run(Path(sys.argv[1]).resolve())
