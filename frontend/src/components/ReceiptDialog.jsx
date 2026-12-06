import React from 'react';
import ActionDialog from './ActionDialog.jsx';

export default function ReceiptDialog({ invoiceId, invoiceNumber, heading, onClose }) {
  const url = '/api/accounting/invoices/' + encodeURIComponent(invoiceId) + '/receipt';
  return <ActionDialog title="Xem trước biên lai" onClose={onClose}>
    {heading && <p role="status">{heading}</p>}
    <div className="action-row">
    <a href={url} target="_blank" rel="noreferrer">Mở PDF để in</a>
    <a href={url} download={invoiceNumber ? 'HD' + invoiceNumber + '.pdf' : 'bien-lai-hoc-phi.pdf'}>Xuất PDF</a>
    </div>
    <img alt="Trang xem trước của PDF biên lai học phí" src={url + '-preview'}
      style={{ display: 'block', width: '100%', maxHeight: '68dvh', objectFit: 'contain' }} />
  </ActionDialog>;
}
