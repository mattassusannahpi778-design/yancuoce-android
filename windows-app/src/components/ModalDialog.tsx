import React, { useEffect, useRef } from 'react';
import { X } from 'lucide-react';

interface ModalDialogProps {
  open: boolean;
  onClose: () => void;
  title: string;
  night?: boolean;
  maxWidth?: number;
  children: React.ReactNode;
}

export const ModalDialog: React.FC<ModalDialogProps> = ({
  open,
  onClose,
  title,
  night = false,
  maxWidth,
  children,
}) => {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  if (!open) return null;

  return (
    <dialog
      ref={ref}
      className={`app-modal ${night ? 'night' : ''}`}
      style={maxWidth ? { maxWidth: `min(92vw, ${maxWidth}px)` } : undefined}
      aria-labelledby="modal-heading"
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === ref.current) onClose();
      }}
    >
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          padding: '15px 20px',
          borderBottom: night ? '1px solid rgba(244,239,230,0.12)' : '1px solid var(--hairline)',
          flexShrink: 0,
        }}
      >
        <h1
          id="modal-heading"
          className="font-serif"
          style={{ margin: 0, fontSize: 17.5, fontWeight: 700 }}
        >
          {title}
        </h1>
        <button
          type="button"
          className="icon-btn"
          aria-label="关闭窗口"
          onClick={onClose}
        >
          <X size={17} />
        </button>
      </div>
      <div className="scroller" style={{ padding: '18px 20px', flex: 1 }}>
        {children}
      </div>
    </dialog>
  );
};
