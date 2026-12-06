import { strToU8, zipSync } from 'fflate';

const header = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>';
const office = 'http://schemas.openxmlformats.org';
const sheetSchema = office + '/spreadsheetml/2006/main';
const documents = office + '/officeDocument/2006/relationships';
const packages = office + '/package/2006/';
const escape = value => String(value ?? '').replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/g, '')
  .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
  .replaceAll('"', '&quot;').replaceAll("'", '&apos;');

function worksheet(rows) {
  const content = rows.map((row, index) => '<row r="' + (index + 1) + '">' + row.map(value =>
    typeof value === 'number' && Number.isFinite(value) ? '<c><v>' + value + '</v></c>' :
      '<c t="inlineStr"><is><t xml:space="preserve">' + escape(value) + '</t></is></c>'
  ).join('') + '</row>').join('');
  return '<worksheet xmlns="' + sheetSchema + '"><sheetData>' + content + '</sheetData></worksheet>';
}

export function saveRevenueWorkbook(filename, summary, details) {
  saveWorkbook(filename, [{ name: 'Theo ngày', rows: summary }, { name: 'Giao dịch', rows: details }]);
}

export function saveWorkbook(filename, sheets) {
  const files = {
    '[Content_Types].xml': '<Types xmlns="' + packages + 'content-types">' +
      '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>' +
      '<Default Extension="xml" ContentType="application/xml"/>' +
      '<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>' +
      sheets.map((_, i) => '<Override PartName="/xl/worksheets/sheet' + (i + 1) + '.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>').join('') + '</Types>',
    '_rels/.rels': '<Relationships xmlns="' + packages + 'relationships"><Relationship Id="rId1" Type="' + documents + '/officeDocument" Target="xl/workbook.xml"/></Relationships>',
    'xl/workbook.xml': '<workbook xmlns="' + sheetSchema + '" xmlns:r="' + documents + '"><sheets>' +
      sheets.map(({ name }, i) => '<sheet name="' + escape(name) + '" sheetId="' + (i + 1) + '" r:id="rId' + (i + 1) + '"/>').join('') +
      '</sheets></workbook>',
    'xl/_rels/workbook.xml.rels': '<Relationships xmlns="' + packages + 'relationships">' + sheets.map((_, i) =>
      '<Relationship Id="rId' + (i + 1) + '" Type="' + documents + '/worksheet" Target="worksheets/sheet' + (i + 1) + '.xml"/>').join('') + '</Relationships>',
    ...Object.fromEntries(sheets.map(({ rows }, i) => ['xl/worksheets/sheet' + (i + 1) + '.xml', worksheet(rows)])),
  };
  const bytes = zipSync(Object.fromEntries(Object.entries(files).map(([name, xml]) => [name, strToU8(header + xml)])));
  const url = URL.createObjectURL(new Blob([bytes], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
