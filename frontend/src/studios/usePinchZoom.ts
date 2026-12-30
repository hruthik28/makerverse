import { useRef } from 'react';
import type { PointerEvent } from 'react';

/** Keep a two-finger gesture from committing an in-progress object drag. */
export function usePinchZoom(zoom: number, setZoom: (value: number) => void, cancelEdit: () => void) {
  const points = useRef(new Map<number, {x:number;y:number}>());
  const gesture = useRef<{distance:number;zoom:number} | null>(null);
  const distance = () => {
    const [a,b]=[...points.current.values()];
    return a && b ? Math.hypot(a.x-b.x,a.y-b.y) : 0;
  };
  function end(e: PointerEvent<SVGSVGElement>) {
    if (e.pointerType!=='touch') return;
    points.current.delete(e.pointerId);
    if (gesture.current) {
      e.stopPropagation();
      if (points.current.size===0) gesture.current=null;
    }
  }
  return {
    onPointerDownCapture(e: PointerEvent<SVGSVGElement>) {
      if (e.pointerType!=='touch') return;
      points.current.set(e.pointerId,{x:e.clientX,y:e.clientY});
      if (points.current.size===2) {
        gesture.current={distance:Math.max(1,distance()),zoom};
        cancelEdit(); e.currentTarget.setPointerCapture(e.pointerId); e.stopPropagation();
      }
    },
    onPointerMoveCapture(e: PointerEvent<SVGSVGElement>) {
      if (!points.current.has(e.pointerId)) return;
      points.current.set(e.pointerId,{x:e.clientX,y:e.clientY});
      if (gesture.current) {
        if (points.current.size>=2) setZoom(Math.max(.5,Math.min(3,gesture.current.zoom*distance()/gesture.current.distance)));
        e.stopPropagation();
      }
    },
    onPointerUpCapture: end,
    onPointerCancelCapture: end,
  };
}
