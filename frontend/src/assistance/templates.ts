import type { BookCalculationInput } from '../api/bookClient';

/** Local starter contracts. A version identifies the complete baseline, including its parameters. */
export const bookTemplates = [
  { id: 'BOOK_A5_SADDLE', version: 1, title: 'A5 saddle notebook', keywords: ['saddle', 'notebook', 'a5'],
    configuration: { bindingType: 'SADDLE_STITCH', printedPageCount: 24, signatureCapacity: 24,
      trimWidthMm: '148', trimHeightMm: '210', sheetWidthMm: '320', sheetHeightMm: '230',
      stockThicknessMm: '0.10', margins: { topMm: '5', rightMm: '5', bottomMm: '5', leftMm: '5' } } satisfies BookCalculationInput },
  { id: 'BOOK_A6_PAMPHLET', version: 1, title: 'A6 sewn booklet', keywords: ['sewn', 'pamphlet', 'booklet', 'a6'],
    configuration: { bindingType: 'PAMPHLET_STITCH', printedPageCount: 32, signatureCapacity: 16,
      trimWidthMm: '105', trimHeightMm: '148', sheetWidthMm: '230', sheetHeightMm: '170',
      stockThicknessMm: '0.12', margins: { topMm: '5', rightMm: '5', bottomMm: '5', leftMm: '5' } } satisfies BookCalculationInput },
] as const;

// Paper contracts remain local data until the separately gated Paper runtime is authorized.
export const paperTemplates = [
  { id: 'PAPER_CUBE_STARTER', version: 1, title: 'Cube', keywords: ['cube'], family: 'CUBE', dimensions: { edge: '20' } },
  { id: 'PAPER_CUBOID_BOX', version: 1, title: 'Cuboid box', keywords: ['cuboid', 'box', 'rectangular'], family: 'CUBOID', dimensions: { width: '30', depth: '20', height: '10' } },
  { id: 'PAPER_TRIANGULAR_PRISM', version: 1, title: 'Triangular prism', keywords: ['triangular', 'triangle', 'prism'], family: 'TRIANGULAR_PRISM', dimensions: { a: '30', b: '40', c: '50', length: '20' } },
  { id: 'PAPER_SQUARE_PYRAMID', version: 1, title: 'Square pyramid', keywords: ['pyramid'], family: 'SQUARE_PYRAMID', dimensions: { baseEdge: '20', height: '30' } },
] as const;

export type SearchableTemplate = { readonly id: string; readonly keywords: readonly string[] };
export type Suggestion<T> = { status: 'matches'; matches: Array<{ template: T; reasons: string[] }> }
  | { status: 'clarify' | 'unsupported'; matches: [] };

/** Match whole words only. Descriptions never change or infer configuration values. */
export function suggestTemplates<T extends SearchableTemplate>(description: string, templates: readonly T[]): Suggestion<T> {
  if (description.length > 240) return { status: 'clarify', matches: [] };
  const words = new Set(description.toLowerCase().match(/[a-z0-9]+/g) ?? []);
  if (!words.size) return { status: 'clarify', matches: [] };
  const matches = templates.map(template => ({ template, reasons: template.keywords.filter(word => words.has(word)) }))
    .filter(match => match.reasons.length > 0)
    .sort((a, b) => b.reasons.length - a.reasons.length || a.template.id.localeCompare(b.template.id, 'en'));
  return matches.length ? { status: 'matches', matches } : { status: 'unsupported', matches: [] };
}

export function copyBookTemplate(id: string): BookCalculationInput | undefined {
  const template = bookTemplates.find(item => item.id === id);
  return template && { ...template.configuration, margins: { ...template.configuration.margins } };
}
