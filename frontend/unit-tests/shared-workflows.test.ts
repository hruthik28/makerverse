import { describe, expect, it, vi } from 'vitest';
import { findStudioTemplates } from '../src/studios/StudioTemplates';
import { readCurrentRevision } from '../src/studios/RevisionRecovery';

describe('curated template matching', () => {
  const templates = [
    { id: 'cube', revision: 1, label: 'Cube starter', aliases: ['Paper  Cube'], inputs: 'explicit dimensions' },
    { id: 'box', revision: 1, label: 'Box starter', aliases: ['Paper Cube'], inputs: 'explicit dimensions' },
  ];

  it('normalizes whitespace and case on both sides while preserving ambiguity', () => {
    expect(findStudioTemplates(templates, '  PAPER cube  ').map(item => item.id)).toEqual(['cube', 'box']);
    expect(findStudioTemplates(templates, '  CUBE  STARTER ').map(item => item.id)).toEqual(['cube']);
    expect(findStudioTemplates(templates, 'cube')).toEqual([]);
  });
});

describe('revision conflict recovery', () => {
  it('follows a newer head when the project changes during review', async () => {
    const read = vi.fn(async (version: number) => ({
      revisionVersion: version, currentVersion: version === 4 ? 7 : 7, current: version === 7,
    }));
    await expect(readCurrentRevision(read, 4)).resolves.toEqual({ revisionVersion: 7, currentVersion: 7, current: true });
    expect(read.mock.calls.map(([version]) => version)).toEqual([4, 7]);
  });

  it('rejects inconsistent revision identities and invalid heads', async () => {
    await expect(readCurrentRevision(async () => ({ revisionVersion: 8, currentVersion: 8, current: true }), 4))
      .rejects.toThrow('could not be verified');
    await expect(readCurrentRevision(async () => ({ revisionVersion: 4, currentVersion: NaN, current: false }), 4))
      .rejects.toThrow('could not be verified');
  });

  it('stops after three moving heads without replacing the draft', async () => {
    const read = vi.fn(async (version: number) => ({ revisionVersion: version, currentVersion: version + 1, current: false }));
    await expect(readCurrentRevision(read, 1)).rejects.toThrow('changed again');
    expect(read).toHaveBeenCalledTimes(3);
  });
});
