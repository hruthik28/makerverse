import { useState } from 'react';
import './studio-templates.css';

export type StudioTemplate<T extends string> = {
  id: T;
  revision: number;
  label: string;
  aliases: readonly string[];
  inputs: string;
};

/** Only exact, curated phrases are supported. No inputs are inferred. */
export function findStudioTemplates<T extends string>(templates: readonly StudioTemplate<T>[], query: string) {
  const normalize = (value: string) => value.trim().toLowerCase().replace(/\s+/g, ' ');
  const phrase = normalize(query);
  if (!phrase) return [];
  return templates.filter(template => [template.label, ...template.aliases]
    .some(alias => normalize(alias) === phrase));
}

export function StudioTemplates<T extends string>({ templates, onApply, disabled = false, preview = false }: {
  templates: readonly StudioTemplate<T>[];
  onApply: (id: T) => void;
  disabled?: boolean;
  preview?: boolean;
}) {
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState<T | null>(null);
  const [confirmed, setConfirmed] = useState(false);
  const [feedback, setFeedback] = useState('');
  const template = templates.find(item => item.id === selected);
  function suggest() {
    const matches = findStudioTemplates(templates, query);
    setConfirmed(false);
    setSelected(matches.length === 1 ? matches[0].id : null);
    setFeedback(matches.length === 1 ? 'Review the preset inputs before applying.' : matches.length > 1
      ? 'Several templates match. Choose one from the list.'
      : 'No exact match. Browse the available templates or enter a listed name.');
  }
  return <section className="studio-templates" aria-label="Studio templates">
    <h2>Template library</h2>
    <p>Browse curated starting points or enter a listed name for a suggestion.</p>
    <div className="studio-template-controls">
      <label>Template name <input value={query} maxLength={80} disabled={disabled}
        onChange={event => { setQuery(event.target.value); setSelected(null); setConfirmed(false); setFeedback(''); }} /></label>
      <button type="button" disabled={disabled || !query.trim()} onClick={suggest}>Suggest</button>
      <label>Browse templates <select value={selected ?? ''} disabled={disabled}
        onChange={event => { setSelected((event.target.value || null) as T | null); setConfirmed(false); setFeedback(''); }}>
        <option value="">Choose a template</option>
        {templates.map(item => <option key={item.id} value={item.id}>{item.label}</option>)}
      </select></label>
    </div>
    {feedback && <p role="status">{feedback}</p>}
    {template && <div className="studio-template-confirm">
      <strong>{template.label}</strong><p>Template revision {template.revision}</p><p>{template.inputs}</p>
      <p>{preview ? 'Changes the local preview only.' : 'Replaces the current unsaved workspace with a new draft. Saved projects remain unchanged.'}</p>
      <label className="studio-template-ack"><input type="checkbox" checked={confirmed} disabled={disabled}
        onChange={event => setConfirmed(event.target.checked)} /> I have reviewed these parameters</label>
      <button type="button" disabled={disabled || !confirmed} onClick={() => {
        if (!confirmed) return;
        onApply(template.id); setSelected(null); setConfirmed(false); setFeedback('Template applied.');
      }}>Confirm and apply</button>
      <button type="button" disabled={disabled} onClick={() => { setSelected(null); setConfirmed(false); setFeedback(''); }}>Cancel</button>
    </div>}
  </section>;
}
