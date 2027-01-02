import { describe, expect, it } from 'vitest';
import { findStudioTemplates } from '../src/studios/StudioTemplates';
import { readCurrentRevision } from '../src/studios/RevisionRecovery';

describe('bounded studio suggestions', () => {
  const templates = [
    { id: 'a', revision: 1, label: 'A5 notebook', aliases: ['a5', 'notebook'], inputs: '24 pages' },
    { id: 'b', revision: 1, label: 'A6 booklet', aliases: ['a6', 'notebook'], inputs: '32 pages' },
  ];
  it('matches only curated phrases and preserves ambiguity', () => {
    expect(findStudioTemplates(templates, '  A5  ').map(item => item.id)).toEqual(['a']);
    expect(findStudioTemplates(templates, 'notebook')).toHaveLength(2);
    expect(findStudioTemplates(templates, 'make a 500 page notebook')).toEqual([]);
    expect(findStudioTemplates(templates, '')).toEqual([]);
  });
});

describe('revision reconciliation', () => {
  it('follows the server reported head without mutating it', async () => {
    const calls: number[] = [];
    const result = await readCurrentRevision(async version => {
      calls.push(version);
      return { revisionVersion: version, currentVersion: 4, current: version === 4 };
    }, 2);
    expect(calls).toEqual([2, 4]);
    expect(result.revisionVersion).toBe(4);
  });
  it('stops if the head keeps changing or the response is inconsistent', async () => {
    await expect(readCurrentRevision(async version => ({ revisionVersion: version,
      currentVersion: version + 1, current: false }), 1)).rejects.toThrow('changed again');
    await expect(readCurrentRevision(async version => ({ revisionVersion: version,
      currentVersion: version, current: false }), 1)).rejects.toThrow();
    await expect(readCurrentRevision(async version => ({ revisionVersion: version,
      currentVersion: version, current: true }), 0)).rejects.toThrow('Invalid revision');
  });
});
