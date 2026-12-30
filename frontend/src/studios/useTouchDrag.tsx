import { useRef, useState } from 'react';
import type { PointerEvent } from 'react';

/** Touch equivalent of catalogue and page HTML drag events. */
export function useTouchDrag(onDrop: (id: string, target: Element, x: number, y: number) => void) {
  const start = useRef<{ id: string; x: number; y: number; moved: boolean } | null>(null);
  const [preview, setPreview] = useState<{ id: string; x: number; y: number } | null>(null);
  const suppressClick = useRef(false);
  function handlers(id: string) {
    return {
      onPointerDown(e: PointerEvent<HTMLElement>) {
        suppressClick.current = false;
        if (e.pointerType !== 'touch' && e.pointerType !== 'pen') return;
        start.current = { id, x: e.clientX, y: e.clientY, moved: false };
        e.currentTarget.setPointerCapture(e.pointerId);
      },
      onPointerMove(e: PointerEvent<HTMLElement>) {
        if (!start.current) return;
        if (Math.hypot(e.clientX-start.current.x, e.clientY-start.current.y)>6) start.current.moved = true;
        if (start.current.moved) setPreview({ id, x: e.clientX, y: e.clientY });
      },
      onPointerUp(e: PointerEvent<HTMLElement>) {
        if (!start.current) return;
        if (start.current.moved) {
          suppressClick.current = true;
          const target = document.elementFromPoint(e.clientX, e.clientY);
          if (target) onDrop(start.current.id, target, e.clientX, e.clientY);
        }
        start.current = null; setPreview(null);
      },
      onPointerCancel() { start.current = null; setPreview(null); },
      onClickCapture(e: React.MouseEvent<HTMLElement>) {
        if (suppressClick.current) { e.preventDefault(); e.stopPropagation(); suppressClick.current = false; }
      },
    };
  }
  const ghost = preview && <span aria-hidden="true" style={{ position: 'fixed', pointerEvents: 'none', zIndex: 1000,
    left: preview.x+12, top: preview.y+12, padding: '6px 10px', borderRadius: 4, background: '#244d39', color: 'white' }}>{preview.id}</span>;
  return { handlers, ghost };
}
