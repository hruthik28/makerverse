import { useState } from 'react';
import { bookTemplates, copyBookTemplate, suggestTemplates } from './templates';
import type { BookCalculationInput } from '../api/bookClient';

/** Selecting a suggestion only opens its preview. Applying requires a separate action. */
export default function BookTemplateAssistance({ onApply, disabled }: {
  onApply: (input: BookCalculationInput) => void;
  disabled: boolean;
}) {
  const [description, setDescription] = useState('');
  const [searched, setSearched] = useState(false);
  const [selected, setSelected] = useState('');
  const suggestion = searched ? suggestTemplates(description, bookTemplates) : null;
  const template = bookTemplates.find(item => item.id === selected);
  return <section className="book-calc-card book-calc-actions" aria-labelledby="book-template-title">
    <h2 id="book-template-title">Browse Book templates</h2>
    <p>Search by a short description or select a starter to preview its parameters.</p>
    <label>Describe your book
      <input maxLength={240} value={description} onChange={event => {
        setDescription(event.target.value); setSearched(false); setSelected('');
      }} />
    </label>
    <button type="button" disabled={disabled} onClick={() => { setSearched(true); setSelected(''); }}>Suggest templates</button>
    <div className="book-calc-action-row">
      {bookTemplates.map(item => <button key={item.id} type="button" disabled={disabled}
        onClick={() => setSelected(item.id)}>Preview {item.title}</button>)}
    </div>
    {suggestion && <div role="status">
      {suggestion.status === 'matches' ? <ul>{suggestion.matches.map(({ template: match, reasons }) =>
        <li key={match.id}><button type="button" disabled={disabled} onClick={() => setSelected(match.id)}>
          Preview {match.title}
        </button> Matched {reasons.join(', ')}.</li>)}</ul>
        : suggestion.status === 'clarify' ? 'Describe the binding or format, or browse the starters.'
          : 'This description did not match a supported Book template. Browse the available starters.'}
    </div>}
    {template && <div aria-label="Template preview">
      <h3>{template.title} · version {template.version}</h3>
      <p>Binding {template.configuration.bindingType === 'SADDLE_STITCH' ? 'saddle stitch' : 'pamphlet stitch'};
        {' '}{template.configuration.printedPageCount} pages; signature capacity {template.configuration.signatureCapacity}.
      </p>
      <p>Trim {template.configuration.trimWidthMm} × {template.configuration.trimHeightMm} mm.
        {' '}Sheet {template.configuration.sheetWidthMm} × {template.configuration.sheetHeightMm} mm.
        {' '}Margins 5 mm on all sides. Stock thickness {template.configuration.stockThicknessMm} mm.
      </p>
      <button type="button" disabled={disabled} onClick={() => {
        const input = copyBookTemplate(template.id);
        if (input) { onApply(input); setSelected(''); setSearched(false); }
      }}>Confirm and apply template</button>
      <button type="button" onClick={() => setSelected('')}>Cancel preview</button>
    </div>}
  </section>;
}
