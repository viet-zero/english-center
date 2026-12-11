import React from 'react';
import ActionDialog from './ActionDialog.jsx';
import { invoiceCode } from '../services/invoiceCode.js';

export default function ReceiptDialog({ invoiceId, invoiceNumber, heading, onClose }) {
  const url = '/api/accounting/invoices/' + encodeURIComponent(invoiceId) + '/receipt';
  return <ActionDialog title="Xem trước biên lai" onClose={onClose} className="receipt-dialog">
    {heading && <p role="status">{heading}</p>}
    <div className="action-row">
      <a className="button-link" href={url} target="_blank" rel="noreferrer" title="Mở biên lai PDF để in">In biên lai</a>
      <a className="button-link" href={url} download={invoiceNumber ? invoiceCode(invoiceNumber) + '.pdf' : 'bien-lai-hoc-phi.pdf'}>Tải PDF</a>
      <button type="button" className="outline" onClick={onClose}>Đóng</button>
    </div>
    <img alt="Trang xem trước của PDF biên lai học phí" src={url + '-preview'}
      style={{ display: 'block', width: '100%', maxHeight: '72dvh', objectFit: 'contain', background: '#f3f3f3', borderRadius: '.5rem' }} />
  </ActionDialog>;
}
