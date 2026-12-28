import { useState } from 'react';
import type { PaperConfiguration } from '../api/paperClient';
import { paperTemplates, suggestTemplates } from './templates';

/** Paper starters preserve the user's sheet, stock and copy settings. */
export default function PaperTemplateAssistance({ input, disabled, onApply }: {
  input: PaperConfiguration;
  disabled: boolean;
  onApply: (configuration: PaperConfiguration) => void;
}) {
  const [description, setDescription] = useState('');
  const [searched, setSearched] = useState(false);
  const [selected, setSelected] = useState('');
  const suggestion = searched ? suggestTemplates(description, paperTemplates) : null;
  const template = paperTemplates.find(item => item.id === selected);
  return <section aria-labelledby="paper-template-title">
    <h2 id="paper-template-title">Browse Paper templates</h2>
    <label>Describe your Paper model
      <input maxLength={240} value={description} onChange={event => {
        setDescription(event.target.value); setSearched(false); setSelected('');
      }} />
    </label>
    <button type="button" disabled={disabled} onClick={() => { setSearched(true); setSelected(''); }}>Suggest Paper templates</button>
    <div>{paperTemplates.map(item => <button key={item.id} type="button" disabled={disabled}
      onClick={() => setSelected(item.id)}>Preview {item.title}</button>)}</div>
    {suggestion && <p role="status">{suggestion.status === 'matches'
      ? `Matches ${suggestion.matches.map(match => match.template.title).join(', ')}. Select a preview to review its dimensions.`
      : suggestion.status === 'clarify' ? 'Describe the model or browse the starters.'
        : 'No supported model matched. Browse the available starters.'}</p>}
    {template && <div aria-label="Paper template preview">
      <h3>{template.title} · version {template.version}</h3>
      <p>{Object.entries(template.dimensions).map(([key, value]) => `${key} ${value} mm`).join(', ')}.</p>
      <p>Your sheet, stock and copy settings will be kept.</p>
      <button type="button" disabled={disabled} onClick={() => {
        onApply({ ...input, modelFamily: template.family,
          dimensions: { unit: 'mm', parameters: { ...template.dimensions } } });
        setSelected(''); setSearched(false);
      }}>Confirm and apply Paper template</button>
      <button type="button" onClick={() => setSelected('')}>Cancel Paper preview</button>
    </div>}
  </section>;
}
