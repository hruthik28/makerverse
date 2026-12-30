import { useCallback, useEffect, useRef, useState } from 'react';

export function useEditHistory<T>(initial: T, onNavigate?: (value: T) => void, enabled = true) {
  const navigate = useRef(onNavigate);
  navigate.current = onNavigate;
  const [value, setValue] = useState(initial);
  const past = useRef<T[]>([]);
  const future = useRef<T[]>([]);
  const current = useRef(value);
  const [, refresh] = useState(0);
  const preview = useCallback((next: T) => { current.current = next; setValue(next); }, []);
  const commit = useCallback((next: T) => {
    if (JSON.stringify(current.current) === JSON.stringify(next)) return;
    past.current = [...past.current.slice(-99), current.current];
    future.current = [];
    preview(next);
  }, [preview]);
  const finish = useCallback((before: T) => {
    if (JSON.stringify(before) === JSON.stringify(current.current)) return;
    past.current = [...past.current.slice(-99), before]; future.current = []; refresh(n => n + 1);
  }, []);
  const undo = useCallback(() => {
    const previous = past.current.pop();
    if (previous === undefined) return;
    future.current.push(current.current); preview(previous); navigate.current?.(previous);
  }, [preview]);
  const redo = useCallback(() => {
    const next = future.current.pop();
    if (next === undefined) return;
    past.current.push(current.current); preview(next); navigate.current?.(next);
  }, [preview]);
  useEffect(() => {
    function key(event: KeyboardEvent) {
      if (!enabled) return;
      if (!(event.ctrlKey || event.metaKey) || (event.target instanceof HTMLElement &&
        /INPUT|TEXTAREA|SELECT/.test(event.target.tagName))) return;
      if (event.key.toLowerCase() === 'z') { event.preventDefault(); if (event.shiftKey) redo(); else undo(); }
      if (event.key.toLowerCase() === 'y') { event.preventDefault(); redo(); }
    }
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [undo, redo, enabled]);
  return { value, current, preview, commit, finish, undo, redo,
    canUndo: past.current.length > 0, canRedo: future.current.length > 0 };
}

export function svgPoint(svg: SVGSVGElement, x: number, y: number) {
  const matrix = svg.getScreenCTM();
  if (!matrix) return { x: 0, y: 0 };
  const point = new DOMPoint(x, y).matrixTransform(matrix.inverse());
  return { x: point.x, y: point.y };
}

