import { useEffect, useRef } from 'react';

export default function useRevealEditor(editor) {
  const ref = useRef(null);
  useEffect(() => {
    if (!editor || !ref.current) return;
    ref.current.focus({ preventScroll: true });
    ref.current.scrollIntoView({ block: 'start' });
  }, [editor]);
  return ref;
}
