// Each applicable rule is one point. Contact details and the role title
// alone are never evidence of experience with a skill.
const heading = /^(contact information|(?:professional )?summary|(?:technical )?skills|(?:work )?experience|projects|education|certifications|achievements):?$/i;
const marker = /^[•▪●◦✓✔→★*–—-]\s+/u;
const action = /^(?:built|led|ran|wrote|taught|sold|made|grew|conducted|developed|designed|implemented|deployed|maintained|tested|launched|supported|mentored|trained|researched|surveyed|assisted|presented|delivered|reported|audited|monitored|reviewed|performed|published|optimi[sz]ed|managed|coordinated|created|analy[sz]ed|increased|reduced|improved|organi[sz]ed|collaborated|evaluated|automated|resolved|prepared|provided|saved|achieved|build|lead|write|manage|develop|design|implement|teach|provide|support)\b/i;
const date = /\b(?:(?:0[1-9]|1[0-2])\/|(?:January|February|March|April|May|June|July|August|September|October|November|December) )(?:19|20)\d{2}\b/i;
const fullNames = new Map([['aws','Amazon Web Services'],['ai','Artificial Intelligence'],
  ['ml','Machine Learning'],['nlp','Natural Language Processing'],['sql','Structured Query Language']]);
const extraSkills = ('JavaScript|TypeScript|Java|Spring|Spring Boot|C|C#|C++|Python|Django|SQL|R|React|React.js|Node.js|Vue.js|Next.js|.NET|ASP.NET|HTML|CSS|Kubernetes|Docker|AWS|Google Cloud|Azure|Excel|Power BI|Tableau|Git|GitHub|Agile|Scrum|REST API|REST APIs|Linux|MATLAB|AutoCAD|SolidWorks|CAD|VLSI|SPSS|SEO|CRM|SAP|Tally|financial modeling|patient care|clinical research|first aid|BLS|CPR|patient safety|pharmacology|lesson planning|project management|communication|leadership|collaboration|teamwork|stakeholder management|cross-functional collaboration|problem solving|problem-solving|time management|critical thinking|attention to detail').split('|');
const canonical = text => text.trim().replace(/\s+/g,' ').toLowerCase();
const roleKey = title => canonical(title).replace(/[-/]/g,' ').replace(/^(junior|senior) /,'').replace(/ (intern|internship)$/,'');
const escape = s => s.replace(/[.*+?^$()|[\]\\]/g,'\\$&');
function count(text, term) {
  const pattern = new RegExp('(?<![\\p{L}\\p{N}+#])'+escape(term)+'(?![\\p{L}\\p{N}+#])','giu');
  return text.match(pattern)?.length || 0;
}
function unique(list) {
  const seen = new Set();
  return list.filter(item => {
    const key = canonical(item);
    if (!key || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

export function criteria(role, job, terms, guides) {
  const manual = unique(terms.split(/[,;\n]/).map(t=>t.trim().replace(/\s+/g,' ')));
  if (manual.length > 20 || manual.some(t=>t.length>80)) throw Error('Use up to 20 extra keywords of 80 characters each.');
  const title = roleKey(role);
  const guide = Object.entries(guides).find(([key])=>roleKey(key)===title)?.[1];
  const known = unique([...extraSkills,...fullNames.values(),...fullNames.keys(),
    ...Object.values(guides).flatMap(g=>g.terms)]);
  const posting = canonical(job);
  // A mention of Spring Boot alone shouldn't also require a second skill named Spring.
  let remaining=posting;
  const found=[];
  if (posting) {
    for (const term of known.sort((a,b)=>b.length-a.length)) {
      if (remaining.includes(canonical(term)) && count(remaining,term)) {
        found.push(term);
        remaining=remaining.replaceAll(canonical(term),' ');
      }
    }
  }
  const keywords = unique([...manual,...found]);
  const roleTerms = guide?.terms ?? title.split(' ').filter(t=>t.length>2 && !['the','for','and','intern','trainee'].includes(t));
  return {role, guide, roleTerms, keywords, hasJob:Boolean(posting), detected:found.length};
}

function sectionsOf(lines, recognizeAliases=false) {
  const parts = {top:[]};
  let section = 'top';
  for (const line of lines) {
    const alias = recognizeAliases && standard.get(line.toLowerCase().replace(/:$/,''));
    const match = (alias || line).match(heading);
    if (match) {
      section = match[1].toLowerCase().replace(/^(professional|technical|work) /,'');
      parts[section] ??= [];
    } else parts[section].push(line);
  }
  return Object.fromEntries(Object.entries(parts).map(([key,rows])=>[key,rows.join('\n')]));
}

export function assess(text, criteria, source) {
  const {role, guide, roleTerms, keywords} = criteria;
  const checks = [];
  const add = (group,label,pass,hint) => checks.push({group,label,passed:Boolean(pass),hint});
  const lines = text.split(/\r?\n/).map(s=>s.trim()).filter(Boolean);
  const sections = sectionsOf(lines);
  const intro = [sections.top,sections['contact information']].filter(Boolean).join('\n').split('\n').slice(0,6);
  const education = sections.education || '';
  // Recognize informal headings when looking for evidence, while still recommending standard labels.
  const evidenceSections = keywords.length ? sectionsOf(lines,true) : sections;
  const body = ['summary','skills','projects','experience'].map(key=>canonical(evidenceSections[key] || ''));
  const evidence = canonical(lines.filter(s=>!heading.test(s) && canonical(s)!==canonical(role))
    .join(' ').replace(/(?:https?:\/\/|www\.)\S+|\S+@\S+/gi,' '));
  const matched = [], missing = [], repeated = [];
  for (const term of keywords) {
    const hits = body.map(s=>count(s,term));
    const total = hits.reduce((a,b)=>a+b,0);
    (total ? matched : missing).push(term);
    if (total && (total<2 || total>3 || hits.filter(Boolean).length<2)) repeated.push(term);
  }

  add('Role & job match','Target title',count(canonical([...intro,sections.summary].join(' ')),canonical(role)),
    'Use the exact role in your headline or summary if it fits your goal.');
  if (roleTerms.length) {
    const withoutTitle = evidence.replaceAll(canonical(role),' ');
    add('Role & job match','Relevant work or skills',roleTerms.some(t=>count(withoutTitle,t)),
      guide?.suggestion || 'Describe relevant work using terms from the target role.');
  }
  if (keywords.length) {
    add('Role & job match','Keyword coverage',!missing.length,'Review the missing terms. Only add skills you can demonstrate.');
    add('Role & job match','Keywords in context',!repeated.length && !missing.length,
      'Aim for two or three natural uses across at least two relevant sections.'+
      (repeated.length?' Review '+repeated.join(', ')+'.':''));
    const pairs = [...fullNames].filter(([short,long])=>keywords.some(k=>canonical(k)===short || canonical(k)===canonical(long)));
    if (pairs.length) add('Role & job match','Full terms and acronyms',pairs.every(([s,l])=>count(evidence,s)&&count(evidence,l)),
      'Where relevant, write both forms of '+pairs.map(([s,l])=>l+' ('+s.toUpperCase()+')').join(', ')+'.');
  }
  add('Contact details','Full name',intro.slice(0,3).some(line=>canonical(line)!==canonical(role) &&
    /^[\p{L}\p{M}.'’\-]+(?: +[\p{L}\p{M}.'’\-]+){1,6}$/u.test(line)),'Place your full name on its own line at the top.');
  add('Contact details','Email address',intro.some(line=>/[^\s@]{1,64}@[^\s@]{1,255}\.[^\s@.]+/.test(line)),'Include a professional email near your name.');
  add('Contact details','Phone number',intro.some(line=>/(?<!\d)\+?\d(?:[ ().-]{0,3}\d){6,14}(?!\d)/.test(line)),'Add a phone number near your email.');
  for (const site of ['LinkedIn','GitHub']) {
    if (intro.some(line=>count(line,site))) add('Contact details',site+' URL',intro.some(line=>
      new RegExp('https?://(?:www\\.)?'+site+'\\.com/\\S+','i').test(line)),'Show the full https:// address for your '+site+' profile.');
  }
  for (const key of ['Summary','Skills','Education']) {
    add('Sections & education',key,sections[key.toLowerCase()],'Use a separate '+key+' heading and include relevant details.');
  }
  add('Sections & education','Experience or projects',sections.experience || sections.projects,
    'Include an Experience or Projects section describing work you completed.');
  add('Sections & education','Degree name',/\b(bachelor|master|doctor|doctorate|associate|diploma)\b/i.test(education),'Spell out your degree under Education.');
  add('Sections & education','Institution',/\b(university|college|school|institute|academy|polytechnic)\b/i.test(education),'List the official name of your institution.');
  add('Sections & education','Graduation date',date.test(education),'Include graduation month and year, such as May 2027 or 05/2027.');

  const bullets = lines.filter(line=>marker.test(line));
  const work = bullets.length ? bullets.map(s=>s.replace(marker,'')) :
    [sections.experience,sections.projects].filter(Boolean).join('\n').split('\n');
  add('Writing & impact','Professional voice',!/\b(i|my|me|we)\b/i.test(evidence),'Remove first-person pronouns. Start with the contribution.');
  if (bullets.length) add('Writing & impact','Simple bullets',bullets.every(s=>/^[•▪]/.test(s)),'Use a solid circle or square instead of decorative bullets.');
  add('Writing & impact','Action verbs',bullets.length ? work.every(s=>action.test(s)) : work.some(s=>action.test(s)),
    'Start contributions with verbs such as Built, Led or Analyzed.');
  const metrics = work.filter(s=>/\d/.test(s.replace(new RegExp(date.source+'|\\b(?:19|20)\\d{2}\\b','gi'),''))).length;
  add('Writing & impact','Measurable results',bullets.length ? metrics*2>=work.length : metrics>0,
    'Include real numbers such as time saved or people served in at least half your bullets.');

  if (source) {
    add('Document','File name',/^[a-z0-9][a-z0-9_]*\.(pdf|docx)$/i.test(source.name),
      'Use letters, numbers and underscores, for example FirstName_LastName_Resume.pdf.');
    if (source.pages) add('Document','Page count',source.pages <= (source.experienced?2:1),
      'Use one page for up to five years of experience, or two for more experience.');
    if (source.word) {
      add('Document','Single column',!source.columns,'Use one column for a clearer reading order.');
      add('Document','No tables',!source.tables,'Move details out of tables into normal paragraphs.');
      add('Document','No floating text',!source.boxes,'Move text out of floating boxes into the main document.');
    }
  }
  const passed = checks.filter(c=>c.passed).length;
  return {checks,passed,score:Math.round(passed*100/checks.length),matched,missing};
}

const standard = new Map([
  ['my journey','Experience'],['employment history','Experience'],['professional experience','Experience'],
  ['tech stack arsenal','Technical Skills'],['tech stack','Technical Skills'],['technical expertise','Technical Skills'],
  ['what i bring','Summary'],['career profile','Summary'],['about me','Summary'],['academic background','Education'],
  ['educational qualifications','Education'],['personal projects','Projects'],['academic projects','Projects']
]);

export function propose(text) {
  const edits=[];
  for (const [index,original] of text.split('\n').entries()) {
    const line = original.trim();
    const title = standard.get(line.toLowerCase().replace(/:$/,''));
    const body = line.replace(marker,'');
    const clause = body.replace(/^(?:I|We)\s+/i,'');
    let after = line;
    if (title) after = title;
    else if (clause!==body && action.test(clause)) after='• '+clause[0].toUpperCase()+clause.slice(1);
    else if (body!==line && !/^[•▪]/.test(line)) after='• '+body;
    if (after!==line) edits.push({index,original,after});
    if (edits.length===20) break;
  }
  return edits;
}
