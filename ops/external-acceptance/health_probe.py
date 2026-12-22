"""Bounded HTTPS health probe. Requires independently signed, scoped authorization."""
import argparse
import datetime as dt
import http.client
import ipaddress
import json
import re
import socket
import ssl
import sys
from urllib.parse import urlsplit

from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import load, registry_identity, source_identity, timestamp, trusted_records, verify_artifact

PATHS = {'/api/v1/health/live', '/api/v1/health/ready'}


def validate_scope(record, scope, environment, identity, registry_sha, now):
    if (record.get('kind') != 'authorization' or record.get('gate') != 'deployment-configuration' or
            record.get('authorizedAction') != 'read-only-health-probe' or record.get('decision') != 'APPROVED' or
            record.get('sourceIdentity') != identity or record.get('registrySha256') != registry_sha or
            record.get('environmentKind') != 'target' or record.get('environmentId') != environment or
            not environment or not record.get('expiresAt') or
            not timestamp(record['verifiedAt']) <= now < timestamp(record['expiresAt'])):
        raise ValueError('Scoped, current probe authorization required')
    fields = {'schemaVersion', 'environmentId', 'sourceIdentity', 'origin', 'addresses', 'paths',
              'windowStart', 'windowEnd', 'egressPolicyReference', 'reviewReference'}
    if (set(scope) != fields or scope['schemaVersion'] != 1 or scope['environmentId'] != environment or
            scope['sourceIdentity'] != identity or not scope['egressPolicyReference'] or not scope['reviewReference'] or
            not timestamp(scope['windowStart']) <= now < timestamp(scope['windowEnd']) or
            timestamp(scope['windowEnd']) > timestamp(record['expiresAt'])):
        raise ValueError('Probe scope or window mismatch')
    url = urlsplit(scope['origin'])
    host = url.hostname
    if (url.scheme != 'https' or not host or url.netloc != host or url.path or url.query or url.fragment or
            not re.fullmatch(r'(?=.{1,253}$)[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?', host) or
            '.' not in host or host.endswith(('.localhost', '.local'))):
        raise ValueError('Exact HTTPS hostname required')
    try:
        ipaddress.ip_address(host)
    except ValueError:
        pass
    else:
        raise ValueError('Hostname required')
    if (not isinstance(scope['addresses'], list) or not 1 <= len(scope['addresses']) <= 8 or
            len(set(scope['addresses'])) != len(scope['addresses'])):
        raise ValueError('Pinned addresses required')
    for address in scope['addresses']:
        ip = ipaddress.ip_address(address)
        private = any(ip in network for network in (
            ipaddress.ip_network('10.0.0.0/8'), ipaddress.ip_network('172.16.0.0/12'),
            ipaddress.ip_network('192.168.0.0/16'), ipaddress.ip_network('fc00::/7'))
            if ip.version == network.version)
        if (not isinstance(address, str) or '%' in address or not (ip.is_global or private) or
                ip.is_loopback or ip.is_link_local or ip.is_multicast or ip.is_unspecified or ip.is_reserved):
            raise ValueError('Unsafe address')
    if (not isinstance(scope['paths'], list) or not scope['paths'] or
            len(set(scope['paths'])) != len(scope['paths']) or not set(scope['paths']) <= PATHS):
        raise ValueError('Only approved health paths allowed')
    return host


class PinnedHTTPS(http.client.HTTPSConnection):
    def __init__(self, host, address, timeout):
        super().__init__(host, port=443, timeout=timeout, context=ssl.create_default_context())
        self.address = address

    def connect(self):
        sock = socket.create_connection((self.address, 443), self.timeout)
        try:
            self.sock = self._context.wrap_socket(sock, server_hostname=self.host)
        except BaseException:
            sock.close()
            raise


def probe(host, address, paths, deadline):
    results = []
    for path in paths:
        remaining = (deadline - dt.datetime.now(dt.timezone.utc)).total_seconds()
        if remaining <= 0:
            raise ValueError('Probe window expired')
        connection = PinnedHTTPS(host, address, min(10, remaining))
        try:
            connection.request('GET', path, headers={'Accept': 'application/json'})
            response = connection.getresponse()
            results.append(dict(path=path, httpStatus=response.status, passed=response.status == 200))
            if dt.datetime.now(dt.timezone.utc) >= deadline:
                raise ValueError('Probe window expired')
        finally:
            connection.close()
    return results


def main():
    p = argparse.ArgumentParser()
    for name in ('trust-policy', 'trust-sha256', 'authorization-id', 'environment'):
        p.add_argument('--' + name, required=True)
    p.add_argument('--execute', action='store_true', help='Perform the authorized read-only HTTPS checks')
    a = p.parse_args()
    try:
        records = trusted_records(ROOT, a.trust_policy, a.trust_sha256)
        record = records[a.authorization_id][0]
        if len(record['evidence']) != 1:
            raise ValueError('One signed probe scope required')
        scope = load(verify_artifact(ROOT, record['evidence'][0]))
        now = dt.datetime.now(dt.timezone.utc)
        host = validate_scope(record, scope, a.environment, source_identity(),
                              registry_identity(load(ROOT / 'ops/readiness/requirements.json')), now)
        if not a.execute:
            print(json.dumps(dict(status='PREFLIGHT_VALID', executionPerformed=False, acceptanceGranted=False)))
            return 0
        results = probe(host, scope['addresses'][0], scope['paths'], timestamp(scope['windowEnd']))
        print(json.dumps(dict(status='PASS' if all(r['passed'] for r in results) else 'FAIL',
                              observedAt=now.isoformat(), sourceIdentity=record['sourceIdentity'],
                              environmentId=a.environment, authorizationId=a.authorization_id,
                              checks=results, acceptanceGranted=False)))
        return 0 if all(r['passed'] for r in results) else 1
    except (ValueError, KeyError, TypeError, OSError, http.client.HTTPException) as error:
        print('Probe rejected or failed:', type(error).__name__, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
