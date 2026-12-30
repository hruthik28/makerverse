import type { PaperConfig } from '../../api/paperClient';
import type { CanvasDraft, CanvasItem } from './canvasDraft';

export type PaperCanvasV2 = {
  studio: 'PAPER';
  sheet: { widthUm:number; heightUm:number; topUm:number; rightUm:number; bottomUm:number; leftUm:number };
  objects: Array<{ id:string; modelFamily:PaperConfig['modelFamily']; dimensions:PaperConfig['dimensions'];
    centerXUm:number; centerYUm:number; quarterTurns:number; foldStage:number; foldDirection:CanvasItem['foldDirection'] }>;
};

/** Local representation of the approved configuration. Server validation remains authoritative. */
export function toCanvasV2(draft: CanvasDraft): PaperCanvasV2 {
  const s=draft.sheet;
  return {studio:'PAPER', sheet:{widthUm:s.width,heightUm:s.height,topUm:s.top,rightUm:s.right,bottomUm:s.bottom,leftUm:s.left},
    objects:draft.items.map(i=>({id:i.id,modelFamily:i.config.modelFamily,dimensions:i.config.dimensions,
      centerXUm:i.centerX,centerYUm:i.centerY,quarterTurns:i.quarterTurns,foldStage:i.foldStage,foldDirection:i.foldDirection}))};
}

export function fromCanvasV2(config: PaperCanvasV2): CanvasDraft {
  if (!config || config.studio!=='PAPER' || !config.sheet || !Array.isArray(config.objects) || config.objects.length<1 || config.objects.length>100)
    throw new Error('Unsupported Paper canvas configuration');
  const s=config.sheet;
  const numbers=[s.widthUm,s.heightUm,s.topUm,s.rightUm,s.bottomUm,s.leftUm];
  if (!numbers.every(Number.isSafeInteger) || s.widthUm<=0 || s.heightUm<=0 || s.widthUm>2000000 || s.heightUm>2000000
    || Math.min(s.topUm,s.rightUm,s.bottomUm,s.leftUm)<0 || s.leftUm+s.rightUm>=s.widthUm || s.topUm+s.bottomUm>=s.heightUm)
    throw new Error('Invalid sheet');
  const families=['CUBE','CUBOID','TRIANGULAR_PRISM','SQUARE_PYRAMID'];
  const ids=new Set<string>();
  for (const o of config.objects) {
    if (!o || typeof o.id!=='string' || !o.id || ids.has(o.id) || !families.includes(o.modelFamily)
      || o.dimensions?.unit!=='mm' || !o.dimensions.parameters
      || !Object.values(o.dimensions.parameters).every(v=>typeof v==='string' && /^\d+(\.\d+)?$/.test(v))
      || ![o.centerXUm,o.centerYUm,o.quarterTurns,o.foldStage].every(Number.isSafeInteger)
      || o.quarterTurns<0 || o.quarterTurns>3 || o.foldStage<0 || !['MOUNTAIN','VALLEY'].includes(o.foldDirection))
      throw new Error('Invalid canvas object');
    ids.add(o.id);
  }
  return {sheet:{width:s.widthUm,height:s.heightUm,top:s.topUm,right:s.rightUm,bottom:s.bottomUm,left:s.leftUm},
    items:config.objects.map(o=>({id:o.id,config:{studio:'PAPER',modelFamily:o.modelFamily,dimensions:o.dimensions},
      centerX:o.centerXUm,centerY:o.centerYUm,quarterTurns:o.quarterTurns,foldStage:o.foldStage,foldDirection:o.foldDirection}))};
}
