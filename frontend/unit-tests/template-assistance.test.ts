import { describe, expect, it } from 'vitest';
import { bookTemplates, paperTemplates, copyBookTemplate, suggestTemplates } from '../src/assistance/templates';

describe('versioned template assistance', () => {
  it('matches whole words and explains matches without changing a baseline', () => {
    const result = suggestTemplates('A5 saddle notebook', bookTemplates);
    expect(result.status).toBe('matches');
    if (result.status === 'matches') {
      expect(result.matches[0].template.id).toBe('BOOK_A5_SADDLE');
      expect(result.matches[0].reasons).toEqual(['saddle', 'notebook', 'a5']);
    }
    expect(suggestTemplates('notebookcase', bookTemplates).status).toBe('unsupported');
    expect(suggestTemplates('', bookTemplates).status).toBe('clarify');
    expect(suggestTemplates('x'.repeat(241), bookTemplates).status).toBe('clarify');
  });
  it('returns all matching alternatives for explicit user selection', () => {
    const result = suggestTemplates('cube or triangular prism', paperTemplates);
    expect(result.status).toBe('matches');
    expect(result.matches).toHaveLength(2);
    expect(suggestTemplates('glass sculpture', paperTemplates).status).toBe('unsupported');
  });
  it('copies nested parameters and rejects unknown template identities', () => {
    const first = copyBookTemplate('BOOK_A5_SADDLE')!;
    first.margins.topMm = '99';
    expect(copyBookTemplate('BOOK_A5_SADDLE')?.margins.topMm).toBe('5');
    expect(copyBookTemplate('unknown')).toBeUndefined();
  });
});
