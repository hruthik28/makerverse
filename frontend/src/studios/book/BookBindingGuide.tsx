import { useState } from 'react';
import type { BookCalculation } from '../../api/bookClient';

export function BookBindingGuide({ result, signature }: { result: BookCalculation; signature: number }) {
  const [step, setStep] = useState(0);
  const saddle = result.design.imposition.bindingType === 'SADDLE_STITCH';
  const marks = result.design.marks.filter(m => m.signatureIndex === signature && m.sheetIndex === 1 && m.side === 'FRONT')
    .sort((a, b) => a.yOffsetNumerator / a.yOffsetDenominator - b.yOffsetNumerator / b.yOffsetDenominator);
  const ys = marks.map(m => 35 + 160 * m.yOffsetNumerator / m.yOffsetDenominator);
  const steps = [
    ['Fold', 'Fold each printed sheet at the centre, with the printed sides aligned.'],
    ['Nest', 'Nest the folded sheets in the order shown by the sheet inspector. Align their centre folds with the cover.'],
    [saddle ? 'Staple' : 'Sew', saddle
      ? 'Place two staples through the marked centre fold and cover. Check that the legs close inside.'
      : 'Pierce the three marked holes. From inside, pass out through the middle, in at one end, out at the other, then in through the middle. Tie around the long stitch.'],
    ['Check', 'Check the page order, centre fold and binding before trimming. Test duplex orientation on one sheet first.'],
  ];
  return <section className="book-binding-guide" aria-label="Binding guide">
    <div className="book-guide-heading"><div><p className="book-eyebrow">Assembly guide</p>
      <h3>{saddle ? 'Saddle stitch' : 'Pamphlet stitch'}</h3></div><span>Signature {signature}</span></div>
    <div className="book-guide-steps" aria-label="Assembly steps">{steps.map(([label], index) =>
      <button type="button" key={label} aria-pressed={step === index} onClick={() => setStep(index)}>{index + 1}. {label}</button>)}</div>
    <svg viewBox="0 0 340 230" role="img" aria-label={`${steps[step][0]} binding diagram`} className="book-binding-diagram">
      <defs><pattern id="book-guide-grid" width="12" height="12" patternUnits="userSpaceOnUse">
        <path d="M12 0H0V12" fill="none" stroke="#d9e4dd" strokeWidth=".6"/></pattern></defs>
      <rect width="340" height="230" fill="url(#book-guide-grid)" />
      {step < 2 ? <>
        {Array.from({ length: step === 0 ? 1 : 4 }, (_, i) => {
          const inset = i * 7, bottom = i * 4;
          return <g key={i}>
            <path d={`M${28+inset} ${66-inset/3} L166 ${96-bottom} L166 ${174-bottom} L${28+inset} ${144-inset/3} Z`}
              fill={i === 0 ? '#dfc291' : '#fff1d4'} stroke="#80684a"/>
            <path d={`M166 ${96-bottom} L${310-inset} ${63-inset/3} L${310-inset} ${141-inset/3} L166 ${174-bottom} Z`}
              fill={i === 0 ? '#f2d9aa' : '#fff6e2'} stroke="#80684a"/>
            <path d={`M166 ${96-bottom} V${174-bottom}`} stroke="#9d7040" strokeWidth="1.6" strokeDasharray="4 3"/>
          </g>;
        })}
        {step === 0 && <><path d="M250 42 Q210 20 176 65" fill="none" stroke="#47765a" strokeWidth="2.5"/>
          <path d="M176 65 L178 53 L187 61 Z" fill="#47765a"/></>}
        <text x="170" y="207" textAnchor="middle" fill="#395447" fontSize="12">{step === 0 ? 'Fold along the centre crease' : 'Align the nested centre folds'}</text>
      </> : <>
        <path d="M24 30 Q92 16 164 34 L164 194 Q92 176 24 190 Z" fill="#fff3d9" stroke="#887454"/>
        <path d="M164 34 Q237 16 316 30 L316 190 Q237 176 164 194 Z" fill="#f8e5bc" stroke="#887454"/>
        <path d="M164 34V194" stroke="#976b39" strokeWidth="2" strokeDasharray="4 3"/>
        {ys.map((y, i) => saddle
          ? <path key={i} d={`M161 ${y-6} H164 V${y+6} H161`} fill="none" stroke="#526d79" strokeWidth="2.5" strokeLinejoin="round"/>
          : <circle key={i} cx="164" cy={y} r="3.5" fill="#86512e"/>)}
        {!saddle && step === 2 && ys.length === 3 && <path d={`M164 ${ys[1]} Q179 ${ys[0]} 164 ${ys[0]} L164 ${ys[2]} Q179 ${ys[2]} 164 ${ys[1]}`}
          fill="none" stroke="#a94d2b" strokeWidth="2.5"/>}
        <text x="170" y="217" textAnchor="middle" fill="#395447" fontSize="12">Inside fold · mark positions</text>
      </>}
    </svg>
    <p className="book-guide-caption">{steps[step][1]}</p>
    <p className="book-guide-note">Assembly schematic. Mark positions come from the calculated sheet. Check a physical sample before binding.</p>
  </section>;
}
