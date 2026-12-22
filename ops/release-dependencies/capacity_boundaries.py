"""Inventory supplemental OD-07 evidence needs. This tool never executes load."""
import argparse
import importlib.util
import json
from pathlib import Path

import capacity as c

ROOT = c.ROOT
spec = importlib.util.spec_from_file_location('od07_variants', ROOT / 'ops/release-resolution/coverage.py')
variants = importlib.util.module_from_spec(spec)
spec.loader.exec_module(variants)


def inventory():
    cases = []

    def add(name, area, parameters, observations, source):
        cases.append(dict(id=name, area=area, parameters=parameters,
                          observations=observations, source=source))

    policy = 'docs/PRODUCTION_RESOURCE_POLICY.md'
    for area, size in (('json-body', 2 * 1024 * 1024), ('studio-configuration', 1024 * 1024)):
        for offset in (-1, 0, 1):
            add(f'{area}-{offset:+d}', area, dict(bytes=size + offset),
                ['serializedByteCount', 'ingressDisposition', 'applicationDisposition',
                 'resourceUsage', 'cleanup'], policy)
    for count in (1999, 2000, 2001):
        add(f'brick-placements-{count}', 'brick-boundary',
            dict(placements=count, catalogue='record-identity'),
            ['validationDisposition', 'geometryIdentity', 'latency', 'resourceUsage'],
            'backend/src/main/java/com/makerverse/platform/brick/BrickCalculationController.java')
    for limit in (19, 20, 21, 99, 100, 101):
        add(f'listing-limit-{limit}', 'listing-boundary', dict(limit=limit),
            ['ownerIsolation', 'paginationDisposition', 'latency', 'databasePlan'], policy)
    for format_name in ('CSV', 'PDF', 'SVG'):
        for action in ('size-boundary', 'deadline', 'cancellation', 'occupied-slots', 'recovery'):
            add(f'export-{format_name}-{action}', 'export-lifecycle',
                dict(format=format_name, action=action),
                ['artifactIdentity', 'outputBytes', 'elapsed', 'admissionDisposition',
                 'workerRelease', 'partialOutputCleanup', 'recoveryTimeline'], policy)
    return dict(schemaVersion=1, scope='supplemental-evidence-planning-only',
                sourceIdentity=c.source_identity(),
                workloadSha256=c.digest(ROOT / 'ops/release-dependencies/workloads.json'),
                existingVariantCases=len(variants.cases()), cases=cases,
                targetExecutionAuthorized=False, limitsApproved=False,
                limitations=['Byte counts refer to the serialized input at the specified boundary.',
                             'Valid payload construction and actual ingress behavior require independent verification.',
                             'Export size and timing cases need controlled fixtures; formats depend on authorized studio scope.',
                             'Paper requires separate private authorization. No target or collector is invoked.'])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    result = inventory()
    if args.output:
        c.write(args.output, result)
    else:
        print(json.dumps(result, indent=2))


if __name__ == '__main__':
    main()
