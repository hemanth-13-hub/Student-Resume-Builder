// A small, transparent text checklist for the static edition only.
document.getElementById('check').onclick = () => {
  const text = document.getElementById('resume-text').value.trim();
  const role = document.getElementById('target').value.trim();
  const result = document.getElementById('result');
  if (!role || !text) {
    result.textContent = 'Enter a target role and paste your résumé text.';
    return;
  }
  const checks = [
    [text.toLowerCase().includes(role.toLowerCase()), 'Use your target role in the headline or summary.'],
    [/\S+@\S+\.\w+/.test(text), 'Include a professional email address.'],
    [/(?:\d[ ().+-]*){9,15}/.test(text), 'Include a phone number.'],
    [/^\s*education\b/im.test(text), 'Add an Education section.'],
    [/^\s*(technical )?skills\b/im.test(text), 'List your relevant skills under Skills.'],
    [/^\s*((work )?experience|projects)\b/im.test(text), 'Describe projects or experience.'],
    [/\b(built|designed|managed|led|implemented|created|organized|improved|analyzed|assisted|conducted)\b/i.test(text),
      'Use an action verb such as Built, Led or Conducted.'],
    [/\d+(\.\d+)?\s*(%|users|students|hours|patients|customers|participants|teams|reports|days|projects)/i.test(text),
      'Quantify a result or the scale of your work where you can.']
  ];
  const missing = checks.filter(([passed]) => !passed);
  result.textContent = Math.round(100 * (1 - missing.length / checks.length)) + '/100 · ' +
    (checks.length - missing.length) + ' of ' + checks.length + ' checks passed';
  for (const [,tip] of missing) {
    const p = document.createElement('p');
    p.textContent = tip;
    result.append(p);
  }
  result.scrollIntoView({block:'nearest'});
};
