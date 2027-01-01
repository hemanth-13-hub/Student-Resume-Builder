// Three lines on the desktop. The first two phrases share a line on a phone.
const headlines = {
  CLASSIC: ['Your first', 'résumé,', 'made simple.'],
  ENGINEERING: ['Show what', 'you built', 'and how.'],
  EDITORIAL: ['Your story,', 'in your', 'own words.'],
  MODERN: ['Your skills,', 'clear at', 'a glance.'],
  CLINICAL: ['Show how', 'you care', 'for patients.'],
  BUSINESS: ['Make your', 'results', 'stand out.'],
  RESEARCH: ['From a', 'question', 'to a finding.'],
  PORTFOLIO: ['Put your', 'best work', 'up front.']
};

// Use the same rippling edge to clip the live text and release its particles.
const ripple = y => .12*(.5-y) + .035*Math.sin(14*y);

export function createHeadline(heading, duration) {
  const words = document.createElement('span');
  words.className = 'headline-words';
  const parts = ['span','span','em'].map(tag => document.createElement(tag));
  words.append(parts[0], ' ', parts[1], ' ', document.createElement('br'), parts[2]);
  const canvas = document.createElement('canvas');
  canvas.className = 'headline-dust';
  canvas.setAttribute('aria-hidden','true');
  canvas.hidden = true;
  const ctx = canvas.getContext('2d', {willReadFrequently:true});
  heading.replaceChildren(words, canvas);

  let shown, target, frame;
  function write(key) {
    if (shown === key) return;
    shown = key;
    parts.forEach((part,i) => { part.textContent = headlines[key][i]; });
  }
  function finish() {
    cancelAnimationFrame(frame);
    write(target);
    words.style.clipPath = '';
    canvas.hidden = true;
  }

  // Sample only the ink, using the actual font and line breaks. Real HTML stays
  // selectable, and screen readers never encounter a second copy of the text.
  function sample(box, pad) {
    ctx.clearRect(0,0,canvas.width,canvas.height);
    for (const part of parts) {
      const style = getComputedStyle(part);
      const rect = part.getBoundingClientRect();
      ctx.font = style.fontStyle+' '+style.fontWeight+' '+style.fontSize+' '+style.fontFamily;
      ctx.letterSpacing = style.letterSpacing;
      ctx.wordSpacing = style.wordSpacing;
      const m = ctx.measureText(part.textContent);
      const baseline = (rect.height+m.fontBoundingBoxAscent-m.fontBoundingBoxDescent)/2;
      ctx.fillText(part.textContent, pad+rect.left-box.left, pad+rect.top-box.top+baseline);
    }
    const {data,width,height} = ctx.getImageData(0,0,canvas.width,canvas.height);
    const ink = [];
    const spacing = Math.max(1, Math.round(box.width/235));
    for (let y=0; y<height; y+=spacing) {
      for (let x=0; x<width; x+=spacing) {
        if (data[(y*width+x)*4+3] < 110) continue;
        const u = (x-pad)/box.width + ripple((y-pad)/box.height);
        ink.push({x,y,release:.45*Math.max(0,Math.min(1,(1.14-u)/1.28))});
      }
    }
    return ink;
  }

  function change(key, tone, direction, animate, start) {
    cancelAnimationFrame(frame);
    target = key;
    const box = heading.getBoundingClientRect();
    if (!animate || !ctx || !box.width || box.bottom < 0 || box.top > innerHeight) return finish();

    const pad = Math.ceil(box.width*.23);
    canvas.width = Math.ceil(box.width)+2*pad;
    canvas.height = Math.ceil(box.height)+2*pad;
    canvas.style.left = canvas.style.top = -pad+'px';
    const old = shown;
    const from = sample(box, pad);
    write(key);
    const to = sample(box, pad);
    if (!from.length || !to.length) return finish();
    write(old);
    canvas.hidden = false;

    // Every speck leaves an old letter and settles into a new one.
    const count = Math.min(3900, Math.round(box.height*14));
    const pick = points => points[Math.floor(Math.random()*points.length)];
    const particles = Array.from({length:count}, () => ({
      a:pick(from), b:pick(to), offset:Math.random()-.5, size:.8+Math.random()*2.1
    }));
    function draw(now) {
      const t = Math.max(0,(now-start)/duration);
      if (t >= 1) return finish();
      if (t >= .5) write(key);
      const edge = 1.14 - 1.28*Math.min(t,1-t)/.45;
      const path = ['-25% -25%'];
      for (let i=-4; i<=20; i++) {
        const y = i/16;
        path.push((edge-ripple(y))*100+'% '+y*100+'%');
      }
      words.style.clipPath = 'polygon('+path.join(',')+',-25% 125%)';
      ctx.clearRect(0,0,canvas.width,canvas.height);
      for (const {a,b,offset,size} of particles) {
        const age = (t-a.release)/(1-a.release-b.release);
        if (age <= 0 || age >= 1) continue;
        const flight = Math.sin(Math.PI*age);
        const mix = age*age*(3-2*age);
        const wave = a.y/box.height*8+age*6.28;
        const x = a.x+(b.x-a.x)*mix + flight*box.width*(.13*direction*Math.cos(age*Math.PI)+.19*offset);
        const y = a.y+(b.y-a.y)*mix + flight*box.height*(.15*Math.sin(wave)+.33*offset-.05);
        ctx.globalAlpha = 1-flight*(.4-.4*offset);
        ctx.fillStyle = offset > 0 ? tone : '#fff';
        ctx.fillRect(x,y,size,size);
      }
      frame = requestAnimationFrame(draw);
    }
    frame = requestAnimationFrame(draw);
  }
  return {change,finish};
}
