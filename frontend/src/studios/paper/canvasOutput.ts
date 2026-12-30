import { assessCanvasDraft, projectCanvasPoint } from './canvasDraft';
import type { CanvasDraft } from './canvasDraft';
import type { PaperDesign } from '../../api/paperClient';

/** Vector output uses the same sheet coordinates and projection as the editor. */
export function canvasLines(draft: CanvasDraft, designs: ReadonlyMap<string, PaperDesign>) {
  if (assessCanvasDraft(draft, designs).length) throw new Error('Invalid canvas layout');
  return draft.items.flatMap(item => {
    const design=designs.get(item.id)!;
    return [
      ...design.markings.cutLines.map(line=>({...line,fold:false})),
      ...design.markings.foldLines.map(line=>({...line,fold:true})),
    ].map(line=>({start:projectCanvasPoint(item,design,line.start),
      end:projectCanvasPoint(item,design,line.end),fold:line.fold}));
  });
}

const number=(n:number)=>String(Number(n.toFixed(5)));
export function canvasSvg(draft: CanvasDraft, designs: ReadonlyMap<string, PaperDesign>) {
  const w=number(draft.sheet.width/1000), h=number(draft.sheet.height/1000);
  const lines=canvasLines(draft,designs).map(({start:a,end:b,fold})=>
    `<path d="M ${number(a.x)} ${number(a.y)} L ${number(b.x)} ${number(b.y)}" fill="none" stroke="${fold?'#56758a':'#222'}" stroke-width="0.2"${fold?' stroke-dasharray="1 1"':''}/>`);
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}mm" height="${h}mm" viewBox="0 0 ${w} ${h}">${lines.join('')}</svg>`;
}

/** One-page vector PDF. PDF coordinates have their origin at the bottom left. */
export function canvasPdf(draft: CanvasDraft, designs: ReadonlyMap<string, PaperDesign>) {
  const scale=72/25.4, w=draft.sheet.width/1000*scale, h=draft.sheet.height/1000*scale;
  const commands=canvasLines(draft,designs).map(({start:a,end:b,fold})=>
    `${fold?'0.337 0.459 0.541 RG [2.835 2.835] 0 d':'0.133 0.133 0.133 RG [] 0 d'} ${number(a.x*scale)} ${number(h-a.y*scale)} m ${number(b.x*scale)} ${number(h-b.y*scale)} l S`);
  const stream=`0.567 w\n${commands.join('\n')}\n`;
  const objects=[
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    `<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${number(w)} ${number(h)}] /Resources << >> /Contents 4 0 R >>`,
    `<< /Length ${stream.length} >>\nstream\n${stream}endstream`,
  ];
  let pdf='%PDF-1.4\n';
  const offsets=[0];
  objects.forEach((object,index)=>{offsets.push(pdf.length); pdf+=`${index+1} 0 obj\n${object}\nendobj\n`;});
  const xref=pdf.length;
  pdf+=`xref\n0 ${offsets.length}\n0000000000 65535 f \n`;
  for (const offset of offsets.slice(1)) pdf+=`${String(offset).padStart(10,'0')} 00000 n \n`;
  return pdf+`trailer\n<< /Size ${offsets.length} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
}
