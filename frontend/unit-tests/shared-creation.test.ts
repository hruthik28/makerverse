import { afterEach, describe, expect, it, vi } from 'vitest';
import { runSharedCreation } from '../src/projects/sharedCreation';

afterEach(() => vi.unstubAllGlobals());

describe('shared creation recovery', () => {
  it('reuses the operation identity after a lost response and clears it after success', async () => {
    const entries = new Map<string, string>();
    vi.stubGlobal('sessionStorage', {
      getItem: (key: string) => entries.get(key) ?? null,
      setItem: (key: string, value: string) => entries.set(key, value),
      removeItem: (key: string) => entries.delete(key),
    });
    const ids: string[] = [];
    await expect(runSharedCreation('project', 'assistance', 'Review', async id => {
      ids.push(id); throw new Error('lost response');
    })).rejects.toThrow('lost response');
    expect(entries.size).toBe(1);
    expect([...entries.values()][0]).not.toContain('Review');
    await expect(runSharedCreation('project', 'assistance', 'Different', async () => {}))
      .rejects.toThrow('original text');
    await runSharedCreation('project', 'assistance', 'Review', async id => { ids.push(id); });
    expect(ids[1]).toBe(ids[0]);
    expect(entries.size).toBe(0);
  });
});
