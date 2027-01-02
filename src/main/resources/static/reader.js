const limit = 40000;
const unreadable = 'Choose an unencrypted PDF or DOCX with selectable text, or paste your résumé.';
function validate(text) {
  if (text.length>limit) throw Error('Use up to 40,000 characters of résumé text.');
  if (!/\p{L}{2}/u.test(text)) throw Error(unreadable);
}

function wordDocument(xml) {
  if (!xml) throw Error(unreadable);
  const doc = new DOMParser().parseFromString(xml,'application/xml');
  const ns = doc.documentElement.namespaceURI;
  if (doc.documentElement.localName!=='document' || ![
    'http://schemas.openxmlformats.org/wordprocessingml/2006/main',
    'http://purl.oclc.org/ooxml/wordprocessingml/main'
  ].includes(ns)) throw Error(unreadable);
  const tags = (node,key)=>node.getElementsByTagNameNS(ns,key);
  const body = tags(doc,'body')[0];
  if (!body || tags(body,'p').length>4000) throw Error(unreadable);
  const lines = [];
  // Never insert any XML into the page. Ignore deleted revisions and nested
  // paragraphs inside text boxes when extracting the main reading order.
  for (const p of tags(body,'p')) {
    if (p.closest('txbxContent, del')) continue;
    let line = tags(p,'numPr').length ? '• ' : '';
    for (const item of p.getElementsByTagNameNS(ns,'*')) {
      if (item.closest('p')!==p || item.closest('del')) continue;
      if (item.localName==='t') line+=item.textContent;
      if (item.localName==='tab') line+=' ';
      if (item.localName==='br' || item.localName==='cr') line+='\n';
    }
    if (line.trim()) lines.push(line.trim());
  }
  const text = lines.join('\n');
  validate(text);
  return {text,word:true,tables:tags(body,'tbl').length>0,boxes:tags(body,'txbxContent').length>0,
    columns:[...tags(body,'cols')].some(el=>Number(el.getAttributeNS(ns,'num'))>1)};
}

async function pdfDocument(buffer,signal) {
  const pdfjs = await import('./readers/pdf.min.js');
  signal.throwIfAborted();
  const port = new Worker(new URL('./readers/pdf.worker.min.js',import.meta.url),{type:'module'});
  const worker = new pdfjs.PDFWorker({port});
  let task;
  const stop = ()=>port.terminate();
  signal.addEventListener('abort',stop,{once:true});
  try {
    task = pdfjs.getDocument({data:new Uint8Array(buffer),worker,disableFontFace:true,
      useWasm:false,useWorkerFetch:false,stopAtErrors:true,verbosity:0});
    const doc = await task.promise;
    if (doc.numPages>2) throw Error('Please shorten your résumé to at most two pages.');
    const pages=[];
    for (let n=1;n<=doc.numPages;n++) {
      const page=await doc.getPage(n);
      let text='', y, right;
      // Stop as soon as the text limit is exceeded, even on a single dense page.
      const stream=page.streamTextContent().getReader();
      while (true) {
        const {value,done}=await stream.read();
        if (done) break;
        for (const item of value.items) {
          if (typeof item.str!=='string') continue;
          const top=item.transform[5], left=item.transform[4];
          if (y!==undefined && Math.abs(top-y)>Math.max(3,item.height*.5) && !text.endsWith('\n')) text+='\n';
          else if (left>right+1.5 && !/\s$/.test(text)) text+=' ';
          text+=item.str;
          if (item.hasEOL) text+='\n';
          y=top;
          right=left+item.width;
          if (text.length>limit) {
            await stream.cancel();
            throw Error('Use up to 40,000 characters of résumé text.');
          }
        }
      }
      validate(text);
      pages.push(text.trim());
      page.cleanup();
    }
    return {text:pages.join('\n'),pages:doc.numPages};
  } catch (error) {
    if (/^Please shorten|^Use up to/.test(error.message)) throw error;
    throw Error(unreadable);
  } finally {
    signal.removeEventListener('abort',stop);
    if (!signal.aborted) await task?.destroy().catch(()=>{});
    worker.destroy();
    stop();
  }
}

export async function extract(file,signal) {
  if (!/\.(docx|pdf)$/i.test(file.name)) throw Error('Choose a PDF or Word DOCX file.');
  if (!file.size || file.size>=2000000) throw Error('Choose a nonempty file under 2 MB.');
  const buffer=await file.arrayBuffer();
  signal.throwIfAborted();
  const signature=String.fromCharCode(...new Uint8Array(buffer,0,Math.min(file.size,5)));
  const pdf=/\.pdf$/i.test(file.name);
  if (pdf ? signature!=='%PDF-' : !signature.startsWith('PK\x03\x04')) throw Error(unreadable);
  const deadline=AbortSignal.any([signal,AbortSignal.timeout(18000)]);
  let worker;
  try {
    const parsed=pdf ? pdfDocument(buffer,deadline) : new Promise((resolve,reject)=>{
      worker=new Worker(new URL('./word-worker.js',import.meta.url),{type:'module'});
      worker.onerror=()=>reject(Error(unreadable));
      worker.onmessage=({data})=>resolve(data);
      worker.postMessage(buffer,[buffer]);
    });
    const expired=new Promise((_,reject)=>deadline.addEventListener('abort',()=>
      reject(Error('Reading took too long. Try a smaller document or paste the text.')),{once:true}));
    const result=await Promise.race([parsed,expired]);
    const info=pdf ? result : wordDocument(result);
    validate(info.text);
    return {...info,name:file.name};
  } finally {
    worker?.terminate();
  }
}
