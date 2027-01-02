// Browser edition only. Drafts move through files the student chooses.
// Keep the values in the same form used for the live preview and PDF.
(() => {
  const byId=id=>document.getElementById(id);
  const save=byId('save-draft'), open=byId('open-draft'), picker=byId('draft-file');
  const confirm=byId('replace-draft'), message=byId('draft-message');
  const maxBytes=1000000, maxRows=100;
  const fields=[...form.querySelectorAll('[name]')].filter(field=>!field.closest('fieldset'));
  const groups=[...form.querySelectorAll('.entries')].map(group=>{
    const inputs=[...group.querySelectorAll('fieldset:first-of-type [name]')];
    return {group,key:inputs[0].name.split('[')[0],names:inputs.map(input=>input.name.split('.')[1])};
  });
  let pending;
  const library=byId('device-library'), fileList=byId('draft-files'), choose=byId('choose-drafts');
  const search=byId('library-search'), list=byId('library-list'), status=byId('library-status');
  const collection=new Map();

  function notify(text,error=false) {
    message.textContent=text;
    message.classList.toggle('error',error);
  }
  function values(row) {
    return Object.fromEntries([...row.querySelectorAll('[name]')].map(field=>[field.name.split('.')[1],field.value]));
  }
  function snapshot() {
    const details=Object.fromEntries(fields.map(field=>[field.name,field.value]));
    const rows=Object.fromEntries(groups.map(({group,key})=>[key,[...group.querySelectorAll('fieldset')].map(values)]));
    return {format:'student-resume-builder',version:1,layout:layout.value,details,rows};
  }

  // Derive the schema from known builder fields. No file-provided keys go into
  // selectors, markup or actions. Validate the whole file before changing the form.
  const record=obj=>obj!==null && typeof obj==='object' && !Array.isArray(obj);
  function hasFields(obj,keys) {
    return record(obj) && Object.keys(obj).length===keys.length &&
      keys.every(key=>Object.hasOwn(obj,key) && typeof obj[key]==='string');
  }
  function valid(data) {
    return record(data) && data.format==='student-resume-builder' && data.version===1 &&
      typeof data.layout==='string' && Object.hasOwn(layouts,data.layout) &&
      hasFields(data.details,fields.map(f=>f.name)) && record(data.rows) &&
      Object.keys(data.rows).length===groups.length &&
      groups.every(({key,names})=>{
        const rows=data.rows[key];
        return Array.isArray(rows) && rows.length>=1 && rows.length<=maxRows && rows.every(row=>hasFields(row,names));
      });
  }

  function updateButtons(group) {
    const rows=group.querySelectorAll('fieldset');
    for (const [i,row] of rows.entries()) {
      const toolbar=row.querySelector('.row-tools');
      toolbar.hidden=rows.length===1;
      toolbar.querySelector('[data-move="up"]').disabled=i===0;
      toolbar.querySelector('[data-move="down"]').disabled=i===rows.length-1;
    }
    group.querySelector('.add-entry').disabled=rows.length>=maxRows;
  }
  for (const {group} of groups) {
    // appendEntry clones the first fieldset, including these controls.
    const remove=group.querySelector('.remove-entry');
    const tools=element(remove.parentElement,'div','','row-tools');
    for (const [direction,label] of [['up','↑ Move up'],['down','↓ Move down']]) {
      const button=element(tools,'button',label);
      button.type='button';
      button.dataset.move=direction;
    }
    tools.append(remove);
    updateButtons(group);
    group.addEventListener('click',event=>{
      const move=event.target.dataset.move;
      if (move) {
        const row=event.target.closest('fieldset');
        if (move==='up') group.insertBefore(row,row.previousElementSibling);
        else group.insertBefore(row.nextElementSibling,row);
        numberEntries(group);
        schedulePreview();
      }
      if (move || event.target.matches('.add-entry,.remove-entry')) {
        updateButtons(group);
        if (move) {
          const tools=event.target.closest('.row-tools');
          (event.target.disabled ? tools.querySelector('[data-move]:enabled') : event.target).focus();
        }
        notify('');
      }
    });
  }

  function apply(data) {
    for (const field of fields) field.value=data.details[field.name];
    layout.value=data.layout;
    for (const {group,key} of groups) {
      const rows=data.rows[key];
      const first=group.querySelector('fieldset');
      for (const row of group.querySelectorAll('fieldset')) if (row!==first) row.remove();
      const copies=[first];
      while (copies.length<rows.length) copies.push(appendEntry(group));
      copies.forEach((row,i)=>{
        for (const input of row.querySelectorAll('[name]')) input.value=rows[i][input.name.split('.')[1]];
      });
      numberEntries(group);
      updateButtons(group);
    }
    restoreDraft();
    layout.dispatchEvent(new Event('change',{bubbles:true}));
    notify('Draft opened. Check your details in the live preview.');
  }

  save.onclick=()=>{
    const blob=new Blob([JSON.stringify(snapshot(),null,2)],{type:'application/json'});
    if (blob.size>maxBytes) return notify('This draft is over 1 MB. Shorten the text before saving.',true);
    const url=URL.createObjectURL(blob);
    const link=document.createElement('a');
    link.href=url;
    link.download='Resume_Draft_'+new Date().toISOString().slice(0,10).replaceAll('-','')+'.json';
    link.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
    notify('Download requested. Use Open draft to resume from your JSON file.');
  };

  async function readDraft(file) {
    if (!/\.json$/i.test(file.name) || !file.size || file.size>maxBytes) {
      throw Error('Choose a JSON draft from this builder, up to 1 MB.');
    }
    try {
      const data=JSON.parse(await file.text());
      if (valid(data)) return data;
    } catch { /* Only show a generic message, never the file contents. */ }
    throw Error('Cannot open this draft. Choose a file saved by this builder. Your details are unchanged.');
  }

  function openDraft(data,name) {
    const current=snapshot();
    if (Object.values(current.details).some(Boolean) ||
      Object.values(current.rows).some(rows=>rows.length>1 || rows.some(row=>Object.values(row).some(Boolean)))) {
      pending=data;
      byId('draft-summary').textContent=name+' · '+(data.details.name.trim() || 'Unnamed draft');
      confirm.showModal();
    } else apply(data);
  }
  open.onclick=()=>picker.click();
  picker.onchange=async()=>{
    const file=picker.files[0];
    picker.value='';
    if (!file) return;
    open.disabled=true;
    try {
      openDraft(await readDraft(file),file.name);
    } catch (e) {
      notify(e.message,true);
    } finally {
      open.disabled=false;
    }
  };

  // Files are a temporary working set. Do not store copies on a shared device.
  function renderList() {
    list.replaceChildren();
    search.hidden=byId('library-clear').hidden=!collection.size;
    const term=search.value.trim().toLowerCase();
    for (const {file,data} of [...collection.values()].sort((a,b)=>b.file.lastModified-a.file.lastModified)) {
      const template=[...layout.options].find(o=>o.value===data.layout).textContent;
      const {role,name}=data.details;
      if (![role,name,template,file.name].some(s=>s.toLowerCase().includes(term))) continue;
      const row=element(list,'li');
      const meta=element(row,'div');
      element(meta,'strong',role.trim() || 'Untitled résumé');
      element(meta,'small',[name.trim(),template].filter(Boolean).join(' · '));
      element(meta,'small',file.name+' · '+new Date(file.lastModified).toLocaleDateString());
      const edit=element(row,'button','Open','outline');
      edit.type='button';
      edit.setAttribute('aria-label','Open '+file.name);
      edit.onclick=()=>{
        library.close();
        openDraft(data,file.name);
      };
    }
    status.textContent=collection.size ? (list.children.length
      ? 'Showing '+list.children.length+' of '+collection.size+'. Clearing the list keeps your downloaded files.'
      : 'No drafts match this search.') : 'Start in the builder and use Save draft to create your first file.';
  }
  byId('my-resumes').onclick=()=>library.showModal();
  byId('library-close').onclick=()=>library.close();
  function clearLibrary() {
    collection.clear();
    search.value='';
    renderList();
  }
  byId('library-clear').onclick=clearLibrary;
  window.addEventListener('pagehide',clearLibrary);
  search.oninput=renderList;
  choose.onclick=()=>fileList.click();
  fileList.onchange=async()=>{
    const files=[...fileList.files];
    fileList.value='';
    if (!files.length) return;
    if (files.length>20) {
      status.textContent='Choose up to 20 drafts at a time.';
      return;
    }
    choose.disabled=byId('library-clear').disabled=true;
    let skipped=0;
    for (const file of files) {
      const key=[file.name,file.size,file.lastModified].join('/');
      if (collection.size>=20 && !collection.has(key)) { skipped++; continue; }
      try {
        collection.set(key,{file,data:await readDraft(file)});
      } catch { skipped++; }
    }
    choose.disabled=byId('library-clear').disabled=false;
    search.value='';
    renderList();
    if (skipped) status.textContent+=' Skipped '+skipped+'. Use up to 20 builder JSON drafts under 1 MB each.';
  };
  if (location.hash==='#my-resumes') {
    history.replaceState(null,'',location.pathname+location.search);
    library.showModal();
  }
  byId('cancel-open').onclick=()=>confirm.close();
  byId('confirm-open').onclick=()=>{
    apply(pending);
    confirm.close();
  };
  confirm.onclose=()=>{pending=null;};
  form.addEventListener('input',()=>notify(''));
  save.disabled=open.disabled=false;
})();
