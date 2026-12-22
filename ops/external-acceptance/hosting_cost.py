"""Illustrative hosting cost sensitivity. No procurement or provisioning."""
import argparse
from decimal import Decimal, InvalidOperation
import json
from pathlib import Path

MODEL = Path(__file__).with_name('hosting-model.json')


def amount(value):
    try:
        value = Decimal(str(value))
    except InvalidOperation as error:
        raise ValueError('Invalid cost') from error
    if not value.is_finite() or value < 0:
        raise ValueError('Nonnegative finite cost required')
    return value


def estimate(model, instances, extra):
    if type(instances) is not int or not 1 <= instances <= 1000:
        raise ValueError('Instance count must be between 1 and 1000 for this illustration')
    extra = amount(extra)
    result = {}
    for name, row in model['providers'].items():
        monthly = amount(row['perInstance']) * instances + sum(map(amount, row['fixed']), Decimal(0)) + extra
        result[name] = dict(monthlyUsd=str(monthly.quantize(Decimal('.01'))),
                            annualUsd=str((monthly * 12).quantize(Decimal('.01'))))
    return result


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--instances', type=int, required=True)
    p.add_argument('--extra-monthly-usd', required=True)
    a = p.parse_args()
    try:
        result = estimate(json.loads(MODEL.read_text(encoding='utf8')), a.instances, a.extra_monthly_usd)
        print(json.dumps(dict(scope='planning-allowances-not-quotes', estimates=result), indent=2))
    except ValueError as error:
        p.error(str(error))


if __name__ == '__main__':
    main()
