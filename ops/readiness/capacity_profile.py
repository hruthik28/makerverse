"""Validate measured active-user acceptance evidence without inventing thresholds."""
import math

from evaluate import load, timestamp, verify_artifact


def validate(root, path, identity, environment, authorization, observed, minimum):
    data = load(path)
    fields = {'schemaVersion', 'sourceIdentity', 'environmentId', 'authorizationReference',
              'observedAt', 'profile', 'activeUsers', 'durationSeconds', 'throughput',
              'latencyMs', 'errors', 'timeouts', 'cpuPercent', 'memoryPeakBytes',
              'database', 'queue', 'recoveryVerified', 'isolationVerified', 'evidence'}
    if (set(data) != fields or data['schemaVersion'] != 1 or data['sourceIdentity'] != identity
            or data['environmentId'] != environment or data['authorizationReference'] != authorization
            or timestamp(data['observedAt']) > observed or data['profile'] != 'realistic-workflows'
            or type(data['activeUsers']) is not int or data['activeUsers'] < minimum
            or data['recoveryVerified'] is not True or data['isolationVerified'] is not True):
        raise ValueError('Bound 25-user workflow measurement required')
    def number(value, positive=False):
        return type(value) in (int, float) and math.isfinite(value) and (value > 0 if positive else value >= 0)
    if (not number(data['durationSeconds'], True) or not number(data['memoryPeakBytes'], True)
            or not number(data['cpuPercent']) or data['cpuPercent'] > 100
            or not number(data['errors']) or not number(data['timeouts'])
            or set(data['latencyMs']) != {'p50', 'p95', 'p99'}
            or not all(number(v, True) for v in data['latencyMs'].values())
            or not data['latencyMs']['p50'] <= data['latencyMs']['p95'] <= data['latencyMs']['p99']
            or set(data['throughput']) != {'sustained', 'burst'}
            or not all(number(v, True) for v in data['throughput'].values())):
        raise ValueError('Invalid capacity measurements')
    if (set(data['database']) != {'peakConnections', 'connectionLimit', 'saturationObserved'}
            or not number(data['database']['peakConnections'], True)
            or not number(data['database']['connectionLimit'], True)
            or data['database']['saturationObserved'] is not False
            or data['database']['peakConnections'] >= data['database']['connectionLimit']
            or not isinstance(data['queue'], str) or not data['queue'].strip()):
        raise ValueError('Unsafe database or missing queue observations')
    if (not isinstance(data['evidence'], dict) or set(data['evidence']) !=
            {'save', 'retrieval', 'generation', 'exports', 'load', 'database', 'recovery', 'isolation'}):
        raise ValueError('Real workflow evidence required')
    for ref in data['evidence'].values():
        verify_artifact(root, ref)
    return True
