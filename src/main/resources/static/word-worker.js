import {unzipSync} from './readers/fflate.js';

// Only inflate the two parts needed for text extraction, in a disposable worker.
self.onmessage = ({data}) => {
  try {
    const allowed = new Set(['[Content_Types].xml','word/document.xml']);
    let entries = 0;
    const files = unzipSync(new Uint8Array(data),{filter(entry) {
      if (++entries>512 || /vbaProject\.bin$/i.test(entry.name)) throw Error();
      if (!allowed.has(entry.name)) return false;
      if (entry.originalSize > 2500000 || !allowed.delete(entry.name)) throw Error();
      return true;
    }});
    const decode = part=>new TextDecoder('utf-8',{fatal:true}).decode(files[part]);
    const xml=decode('word/document.xml');
    if (allowed.size || !decode('[Content_Types].xml').includes('wordprocessingml.document.main+xml') ||
        /<!DOCTYPE|<!ENTITY|<\?xml-stylesheet/i.test(xml)) throw Error();
    self.postMessage(xml);
  } catch {
    self.postMessage(null);
  }
};
