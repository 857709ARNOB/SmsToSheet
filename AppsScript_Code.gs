/**
 * SMS to Sheet — Google Apps Script
 * Developer: M.M. Shofikul Islam Shanto
 *
 * ব্যবহার:
 * 1) নতুন Google Sheet খুলুন → Extensions → Apps Script → এই কোড পেস্ট করুন
 * 2) নিচের KEY বদলে নিজের একটা গোপন কী দিন (অ্যাপেও এটাই দেবেন)
 * 3) Deploy → New deployment → Web app
 *    Execute as: Me | Who has access: Anyone → Deploy → URL কপি করুন
 */
const KEY = 'CHANGE-ME-1234';
const SHEET_NAME = 'SMS';

function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    const data = JSON.parse(e.postData.contents);
    if (data.key !== KEY) return out({ ok: false, error: 'wrong key' });

    const sh = getSheet_();
    // আগে সেভ হওয়া ID — একই SMS দুইবার যেন না বসে
    const last = sh.getLastRow();
    const seen = new Set(last > 1 ? sh.getRange(2, 7, last - 1, 1).getValues().map(r => String(r[0])) : []);

    const rows = [];
    (data.items || []).forEach(it => {
      if (seen.has(String(it.id))) return;
      seen.add(String(it.id));
      rows.push([
        new Date(),                 // Sheet-এ আসার সময়
        new Date(Number(it.time)),  // SMS-এর সময়
        it.type || '',
        "'" + (it.from || ''),      // নাম্বারের সামনের + / 0 যেন না হারায়
        it.body || '',
        it.device || '',
        String(it.id)
      ]);
    });
    if (rows.length) sh.getRange(sh.getLastRow() + 1, 1, rows.length, 7).setValues(rows);
    return out({ ok: true, added: rows.length });
  } catch (err) {
    return out({ ok: false, error: String(err) });
  } finally {
    lock.releaseLock();
  }
}

function getSheet_() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let sh = ss.getSheetByName(SHEET_NAME);
  if (!sh) {
    sh = ss.insertSheet(SHEET_NAME);
    sh.appendRow(['Received At', 'SMS Time', 'Type', 'From', 'Message', 'Device', 'ID']);
    sh.setFrozenRows(1);
    sh.getRange('A:B').setNumberFormat('dd-mm-yyyy hh:mm:ss');
  }
  return sh;
}

function out(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}
