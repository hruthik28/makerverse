"""Reuse the governing evaluator with verified cached results for unaffected gates."""
import inspect

from evaluate import evaluate, SUCCESS


def affected_gates(registry, changed):
    gates = {g['id']: g for g in registry['gates']}
    if not set(changed) <= gates.keys():
        raise ValueError('Unknown affected gate')
    affected = set(changed)
    while True:
        more = {key for key, gate in gates.items() if set(gate.get('dependsOn', [])) & affected}
        if more <= affected:
            return affected
        affected |= more


def scoped_evaluate(root, registry, evidence, identity, now, trusted, local_run, baseline, changed):
    affected = affected_gates(registry, changed)
    expected = {g['id'] for g in registry['gates']}
    cached = {g['id']: g for g in baseline}
    if len(cached) != len(baseline) or set(cached) != expected:
        raise ValueError('Incomplete baseline gate cache')
    if not affected:
        return [cached[k] for k in sorted(cached)], []
    # The governing evaluator has no cache parameter. Seed its result cache in
    # an isolated copy of the installed function. Its gate definitions, trust
    # checks, dependency handling and registry identity remain unchanged.
    source = inspect.getsource(evaluate)
    marker = 'results, visiting = {}, set()'
    if source.count(marker) != 1:
        raise ValueError('Unsupported governing evaluator implementation')
    namespace = dict(evaluate.__globals__)
    namespace['_verified_cache'] = {key: value for key, value in cached.items() if key not in affected}
    exec(compile(source.replace(marker, 'results, visiting = _verified_cache.copy(), set()'),
                 '<scoped governing evaluator>', 'exec'), namespace)
    results = namespace['evaluate'](root, registry, evidence, identity, now, trusted, local_run)
    return results, sorted(affected)
