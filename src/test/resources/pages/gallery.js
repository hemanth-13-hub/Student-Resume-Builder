import {guides} from './guides.js';
import {criteria,assess,propose} from './rubric.js';
import {extract} from './reader.js';

const $=id=>document.getElementById(id);
const dialog=$('checker'), text=$('resume-text'), revision=$('revision');
const error=$('check-error'), result=$('result');
let reading, source, rules, baseline;
const reduced=matchMedia('(prefers-reduced-motion: reduce)');
function add(parent,tag,value,cls) {
  const item=document.createElement(tag);
  if (value!==undefined) item.textContent=value;
  if (cls) item.className=cls;
  parent.append(item);
  return item;
}
for (const name of Object.keys(guides).sort()) $('role-list').append(new Option(name,name));

function warn(message='') {
  error.hidden=!message;
  error.textContent=message;
  if (message) error.scrollIntoView({block:'nearest'});
}
function busy(on) {
  $('check').disabled=on;
  text.readOnly=on;
  $('file-state').setAttribute('aria-busy',String(on));
}
function resetFile() {
  reading?.abort();
  reading=null;
  source=null;
  $('resume-file').value='';
  $('file-state').replaceChildren();
  $('seniority').hidden=true;
  $('experienced').checked=false;
  $('text-caption').textContent='Or paste your résumé text';
  busy(false);
}
function showInputs() {
  warn();
  $('report').hidden=true;
  $('inputs').hidden=false;
  $('checktitle').textContent='Check ATS score';
  dialog.scrollTop=0;
  $('target').focus({preventScroll:true});
}
function clear() {
  resetFile();
  for (const id of ['target','job','terms','resume-text','revision']) $(id).value='';
  for (const id of ['result','suggestions','revision-status']) $(id).replaceChildren();
  rules=baseline=null;
  showInputs();
}
$('clear-check').onclick=clear;
$('close-check').onclick=()=>dialog.close();
dialog.addEventListener('close',()=>{
  if (reading) resetFile();
});
$('back-inputs').onclick=showInputs;

// In the builder, score a snapshot of the visible draft. Never write a wording
// suggestion back to the student's structured fields or the original document.
$('check-preview')?.addEventListener('click',()=>{
  clear();
  const form=$('details');
  $('target').value=form.elements.namedItem('role')?.value.trim() || '';
  const article=$('paper').querySelector('article');
  const rows=[];
  if (article) {
    for (const node of article.querySelectorAll('h1,h3,p,strong,.contact,.resume-entry a')) {
      if (node.classList.contains('contact')) rows.push([...node.children].map(c=>c.textContent).join(' | '));
      else if (!['Your name','Target role','College or university'].includes(node.textContent)) rows.push(node.textContent);
    }
  }
  text.value=rows.join('\n');
  dialog.showModal();
  $('text-caption').textContent='Your preview text';
  $('file-state').textContent='Copied from your live preview. Your builder fields stay unchanged.';
});

async function loadFile(file) {
  if (!file) return;
  resetFile();
  warn();
  const controller=new AbortController();
  reading=controller;
  busy(true);
  $('file-state').textContent='Reading on this device…';
  try {
    const parsed=await extract(file,controller.signal);
    if (controller.signal.aborted) return;
    source=parsed;
    text.value=parsed.text;
    $('text-caption').textContent='Review extracted text';
    $('file-state').textContent=parsed.name+' · '+(parsed.word?'Word document':parsed.pages+' page'+(parsed.pages===1?'':'s'));
    $('seniority').hidden=parsed.pages!==2;
  } catch (e) {
    if (controller.signal.aborted) return;
    $('file-state').textContent='';
    warn((e.message || 'Unable to read this file.')+(text.value?' The previous text is unchanged.':''));
  } finally {
    if (!controller.signal.aborted) {
      reading=null;
      busy(false);
    }
  }
}
$('resume-file').onchange=e=>loadFile(e.target.files[0]);
const zone=$('drop-zone');
zone.ondragover=e=>{ e.preventDefault();zone.classList.add('over'); };
zone.ondragleave=()=>zone.classList.remove('over');
zone.ondrop=e=>{
  e.preventDefault();
  zone.classList.remove('over');
  if (e.dataTransfer.files.length!==1) return warn('Choose one résumé at a time.');
  loadFile(e.dataTransfer.files[0]);
};
text.oninput=()=>{
  if (source && text.value!==source.text) {
    resetFile();
    $('file-state').textContent='Checking edited text only. Reopen the file to check its layout.';
  }
};

function scoreDial(parent,score) {
  const dial=add(parent,'div',undefined,'dial');
  const ns='http://www.w3.org/2000/svg';
  const svg=document.createElementNS(ns,'svg');
  svg.setAttribute('viewBox','0 0 120 120');
  svg.setAttribute('aria-hidden','true');
  dial.append(svg);
  for (const kind of ['track','score']) {
    const circle=document.createElementNS(ns,'circle');
    for (const [key,value] of Object.entries({cx:60,cy:60,r:53,pathLength:100,class:kind})) {
      circle.setAttribute(key,value);
    }
    svg.append(circle);
    if (kind==='score') {
      circle.setAttribute('stroke-dasharray','100');
      circle.setAttribute('stroke-dashoffset',String(100-score));
      if (!reduced.matches) circle.animate([{strokeDashoffset:'100'},{strokeDashoffset:String(100-score)}],
        {duration:730,easing:'ease-out'});
    }
  }
  const number=add(dial,'strong',score);
  add(number,'small','/100');
}
function keywordList(parent, label, terms, cls) {
  if (!terms.length) return;
  add(parent,'h4',label+' ('+terms.length+')');
  const tags=add(parent,'div',undefined,'tags '+cls);
  for (const term of terms) add(tags,'span',term);
}
function render(score,compared=false) {
  warn();
  $('inputs').hidden=true;
  $('report').hidden=false;
  $('checktitle').textContent=compared?'Score comparison':'Your ATS score';
  result.replaceChildren();
  const summary=add(result,'div',undefined,'score-summary');
  scoreDial(summary,score.score);
  const info=add(summary,'div');
  add(info,'h3',rules.role);
  if (compared) {
    const change=score.score-baseline.score;
    add(info,'strong','Before '+baseline.score+' → After '+score.score+
      (change ? ' ('+(change>0?'+':'')+change+' points)' : ' (unchanged)'),'change');
  }
  add(info,'p',score.passed+' of '+score.checks.length+' checks passed. Each applicable check counts equally.');
  if (source) add(info,'p',compared?'File checks still describe the original document.':'File checks use the original document. Verify reading order and formatting yourself.');
  const review=add(info,'button','Review edits ↓','check-link');
  review.type='button';
  review.onclick=()=>{
    const first=$('suggestions').querySelector('input') || revision;
    first.focus({preventScroll:true});
    dialog.scrollTop+=document.querySelector('.review-area').getBoundingClientRect().top
      -document.querySelector('.check-head').getBoundingClientRect().bottom;
  };
  const grid=add(result,'div',undefined,'check-grid');
  const groups=add(grid,'section');
  add(groups,'h3','Section breakdown');
  for (const group of new Set(score.checks.map(c=>c.group))) {
    const items=score.checks.filter(c=>c.group===group);
    const passed=items.filter(c=>c.passed).length;
    const details=add(groups,'details');
    const title=add(details,'summary',group);
    add(title,'span',passed+' / '+items.length,passed===items.length?'complete':'');
    const list=add(details,'ul');
    for (const item of items) {
      const row=add(list,'li',undefined,item.passed?'complete':'');
      add(row,'strong',(item.passed?'✓ ':'• ')+item.label);
      if (!item.passed) add(row,'p',item.hint);
    }
  }
  const notes=add(grid,'section');
  add(notes,'h3',rules.keywords.length?'Keyword match':'What to improve');
  if (rules.hasJob && !rules.detected) add(notes,'p','No known skills were detected in this posting. Add exact keywords in the input fields.');
  if (rules.keywords.length) {
    add(notes,'p',score.matched.length+' of '+rules.keywords.length+' terms found in Summary, Skills, Experience or Projects.');
    keywordList(notes,'Missing',score.missing,'missing');
    keywordList(notes,'Matched',score.matched,'matched');
    add(notes,'p','Checks use recognized terms and your extra keywords. Include only skills you have.');
  }
  const gaps=score.checks.filter(c=>!c.passed);
  if (gaps.length && rules.keywords.length) add(notes,'h4','Next steps');
  if (gaps.length) {
    const list=add(notes,'ol');
    for (const item of gaps.slice(0,3)) add(list,'li',item.hint);
  } else add(notes,'p','All applicable checks passed. Proofread names, dates and credentials before applying.');
  if (!rules.hasJob && !rules.keywords.length) add(notes,'p','Add a job description or keywords to check a particular opening.');
  $('revision-status').textContent='';
  suggest();
  result.focus({preventScroll:true});
  dialog.scrollTop=0;
}

function suggest() {
  const box=$('suggestions');
  const edits=propose(revision.value);
  const apply=$('apply-edits');
  box.replaceChildren();
  apply.hidden=!edits.length;
  apply.disabled=true;
  if (!edits.length) add(box,'p','No automatic wording edits to review. You can edit the copy below.');
  for (const edit of edits) {
    const row=add(box,'label',undefined,'edit-line');
    const check=add(row,'input');
    check.type='checkbox';
    const pair=add(row,'span');
    add(pair,'del',edit.original);
    add(pair,'strong','→ '+edit.after);
  }
  box.onchange=()=>{ apply.disabled=!box.querySelector(':checked'); };
  apply.onclick=()=>{
    const lines=revision.value.split('\n');
    let count=0;
    box.querySelectorAll('input').forEach((check,i)=>{
      const {index,original,after}=edits[i];
      if (check.checked && lines[index]===original) {
        lines[index]=after;
        count++;
      }
    });
    revision.value=lines.join('\n');
    $('revision-status').textContent=count+' selected edit'+(count===1?'':'s')+' applied. Compare when ready.';
    suggest();
  };
}
revision.oninput=()=>{
  $('revision-status').textContent='Copy changed. Compare again to update the score.';
  $('suggestions').replaceChildren();
  $('apply-edits').hidden=true;
};
$('check').onclick=()=>{
  if (reading) return;
  const role=$('target').value.trim();
  if (!/[\p{L}\p{N}]/u.test(role)) return warn('Enter a target role.');
  if (!text.value.trim()) return warn('Choose a résumé file or paste the text.');
  if (text.value.length>40000) return warn('Use up to 40,000 characters.');
  try {
    rules=criteria(role,$('job').value,$('terms').value,guides);
  } catch (e) {
    return warn(e.message);
  }
  if (source) source.experienced=$('experienced').checked;
  revision.value=text.value;
  baseline=assess(text.value,rules,source);
  render(baseline);
};
$('compare').onclick=()=>{
  if (!revision.value.trim()) return warn('Keep some résumé text in your copy to compare scores.');
  render(assess(revision.value,rules,source),true);
};
$('save-copy').onclick=()=>{
  if (!revision.value.trim()) return warn('Enter résumé text before downloading.');
  const url=URL.createObjectURL(new Blob([revision.value],{type:'text/plain;charset=utf-8'}));
  const link=document.createElement('a');
  link.download='Reviewed_Resume.txt';
  link.href=url;
  link.click();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
};
