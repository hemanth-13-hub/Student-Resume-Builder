import test from 'node:test';
import assert from 'node:assert/strict';
import {assess, criteria, propose} from '../resources/pages/rubric.js';
import {guides} from '../../../target/public-site/guides.js';

const resume = [
  'Uma Das', 'Java Developer', 'student@example.org | +91 9123456789',
  'Summary', 'Java Developer experienced with Spring Boot.',
  'Skills', 'Java, Spring Boot, teamwork',
  'Projects', '• Built 3 services for 50 users.',
  'Education', 'Bachelor of Technology, Aditya University, May 2027'
].join('\n');
const target = criteria('Java Developer','','',guides);

test('the exported Java catalog covers different disciplines and custom roles',()=>{
  assert(target.roleTerms.includes('junit'));
  assert(criteria('Nursing Intern','','',guides).roleTerms.includes('patient care'));
  assert(criteria('Research Assistant','','',guides).roleTerms.includes('literature review'));
  assert(criteria('New Conservation Trainee','','',guides).roleTerms.includes('conservation'));
  assert.equal(assess(resume,target).score,100);
});

test('a title or URL alone does not prove a role skill',()=>{
  const check=assess('Java Developer\nhttps://github.com/Java/junit\nSkills\nJavaScript',target);
  assert.equal(check.checks.find(c=>c.label==='Relevant work or skills').passed,false);
});

test('job match uses complete terms and protects programming language punctuation',()=>{
  const role=criteria('Java Developer','Spring Boot, Java, C++, C#, teamwork','c++, API, react',guides);
  const check=assess('Skills\nJavaScript, Spring Boot, C#, APIs, React, Teamwork',role);
  assert.deepEqual(check.missing.sort(),['API','Java','c++']);
  assert.deepEqual(check.matched.sort(),['C#','Spring Boot','react','teamwork']);
  assert.throws(()=>criteria('Test','',Array.from({length:21},(_,i)=>'item'+i).join(','),guides));
});

test('only observable file checks count and the page limit changes with experience',()=>{
  const pageCheck=experienced=>assess(resume,target,{name:'Uma_Das.pdf',pages:2,experienced});
  assert.equal(assess(resume,target).checks.some(c=>c.group==='Document'),false);
  assert(pageCheck(false).score<pageCheck(true).score);
  assert.equal(pageCheck(true).score,100);
  assert(assess(resume,target,{word:true,name:'Uma.docx',tables:true}).score<100);
});

test('a nonstandard heading gets a suggestion without hiding the skills underneath it',()=>{
  const goal=criteria('Java Developer','Spring Boot','',guides);
  const report=assess('Tech Stack\nSpring Boot',goal);
  assert.deepEqual(report.matched,['Spring Boot']);
  assert.equal(report.checks.find(c=>c.label==='Skills').passed,false);
});

test('suggestions are line specific and do not invent results or silently edit the original',()=>{
  const text='About me\nPlain words\n- I built a library.\n- I built a library.';
  const edits=propose(text);
  assert.deepEqual(edits.map(e=>[e.index,e.after]),[[0,'Summary'],[2,'• Built a library.'],[3,'• Built a library.']]);
  assert.equal(text.split('\n')[3],edits[2].original);
});
