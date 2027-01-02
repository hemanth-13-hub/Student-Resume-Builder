import * as T from './three.module.min.js';

// Read the actual interpolated CSS colors. Both renderers share these Color
// objects, including when a second selection interrupts a CSS transition.
function stagePalette() {
  const css = getComputedStyle(document.body);
  const palette = {tone:new T.Color(), glow:new T.Color(), night:new T.Color()};
  const keys = Object.keys(palette);
  const last = {};
  let frame, probe;
  palette.update = now => {
    if (now === frame) return;
    frame = now;
    for (const key of keys) {
      const value = css.getPropertyValue('--'+key).trim();
      if (value === last[key]) continue;
      last[key] = value;
      if (value.startsWith('#') || value.startsWith('rgb(')) {
        palette[key].setStyle(value);
      } else {
        // Browsers may serialize the in-between colors as OKLab.
        if (!probe) {
          const pixel = document.createElement('canvas');
          pixel.width = pixel.height = 1;
          probe = pixel.getContext('2d',{willReadFrequently:true});
        }
        probe.fillStyle = value;
        probe.fillRect(0,0,1,1);
        const [r,g,b] = probe.getImageData(0,0,1,1).data;
        palette[key].setRGB(r/255,g/255,b/255,T.SRGBColorSpace);
      }
    }
  };
  palette.update(performance.now());
  return palette;
}

// Paint the actual Thymeleaf samples using their computed typography and colours.
// The texture is local and independent of the camera's distance from the sheet.
function textureFor(article, compact) {
  const page = document.createElement('canvas');
  const ratio = compact ? 1.5 : 1.25*T.MathUtils.clamp(devicePixelRatio,1,2);
  page.width = 420*ratio;
  page.height = 560*ratio;
  const ctx = page.getContext('2d');
  ctx.scale(ratio,ratio);
  ctx.fillStyle = '#fff';
  ctx.fillRect(0,0,420,560);
  const paper = getComputedStyle(article);
  for (const side of ['Top','Left']) {
    ctx.fillStyle = paper['border'+side+'Color'];
    const size = parseFloat(paper['border'+side+'Width']);
    ctx.fillRect(0,0,side==='Top'?420:size,side==='Left'?560:size);
  }
  let y = 49;
  for (const node of article.children) {
    const s = getComputedStyle(node);
    const heading = node.tagName === 'H3';
    const name = node.tagName === 'H2';
    const size = name ? 37 : heading ? 14 : node.classList.contains('role') ? 17 : 15;
    const centered = s.textAlign === 'center';
    if (heading) y += 21;
    ctx.font = s.fontStyle+' '+s.fontWeight+' '+size+'px '+s.fontFamily;
    ctx.textBaseline = 'top';
    ctx.textAlign = centered ? 'center' : 'start';
    ctx.letterSpacing = heading ? '1px' : name ? '-1px' : '0px';
    if (heading) {
      ctx.fillStyle = s.backgroundColor;
      ctx.fillRect(33,y-5,354,27);
    }
    ctx.fillStyle = s.color;
    const text = node.textContent.trim();
    const words = (s.textTransform === 'uppercase' ? text.toUpperCase() : text).split(/\s+/);
    let line = '';
    for (const word of [...words, null]) {
      if (line && (!word || ctx.measureText(line+' '+word).width > 345)) {
        ctx.fillText(line,centered?210:39,y);
        y += size*1.36;
        line = '';
      }
      if (word) line += (line?' ':'')+word;
    }
    if (heading && parseFloat(s.borderBottomWidth)) {
      ctx.fillStyle = s.borderBottomColor;
      ctx.fillRect(39,y+2,342,1);
    }
    y += heading ? 13 : node.tagName==='P' ? 9 : 3;
  }
  const map = new T.CanvasTexture(page);
  map.colorSpace = T.SRGBColorSpace;
  // Sample the full-resolution type as the paper approaches the camera.
  map.minFilter = T.LinearFilter;
  map.generateMipmaps = false;
  return map;
}

function glowMap() {
  const image = document.createElement('canvas');
  image.width = image.height = 128;
  const ctx = image.getContext('2d');
  const glow = ctx.createRadialGradient(64,64,0,64,64,64);
  for (const [at,a] of [[0,1],[.28,.53],[.66,.13],[1,0]]) glow.addColorStop(at,'rgba(255,255,255,'+a+')');
  ctx.fillStyle = glow;
  ctx.fillRect(0,0,128,128);
  return new T.CanvasTexture(image);
}

const paperDepth = (x,y) => .072*x*x + .03*y*x + .052*Math.cos(y*1.45+x);

// Each cell of the cutout mask releases one fleck from that exact spot on the
// curved page. The same mask in reverse seals the new page as the flecks return.
function paperParticles(front, canvas, tint, compact) {
  const releaseWindow = .45; // Both sheets are fully dispersed for the middle 10%.
  const cols = compact ? 63 : 105, rows = cols*4/3, count = cols*rows;
  const pixels = new Uint8Array(count*4);
  const positions = new Float32Array(count*3);
  const coords = new Float32Array(count*2);
  const seeds = new Float32Array(count*4);
  for (let i=0; i<count; i++) {
    const u = (i%cols+.5)/cols, v = (Math.floor(i/cols)+.5)/rows;
    const x = (u-.5)*3.12, y = (v-.5)*4.16;
    const ripple = .05*Math.sin(y*4+x) + .035*Math.cos(8*x-6*y) + .18*(Math.random()-.5);
    const threshold = T.MathUtils.clamp(.5-.22*x-.058*y+ripple,.025,.975);
    pixels[i*4+1] = Math.round(255*threshold); // Three reads alphaMap's green channel.
    positions.set([x,y,paperDepth(x,y)], i*3);
    coords.set([u,v], i*2);
    seeds.set([Math.random(), Math.random(), Math.random(), releaseWindow*pixels[i*4+1]/255], i*4);
  }
  const mask = new T.DataTexture(pixels,cols,rows);
  mask.needsUpdate = true;
  front.material.alphaMap = mask;
  front.material.alphaTest = .001;
  const geometry = new T.BufferGeometry();
  geometry.setAttribute('position', new T.BufferAttribute(positions,3));
  geometry.setAttribute('uv', new T.BufferAttribute(coords,2));
  geometry.setAttribute('seed', new T.BufferAttribute(seeds,4));
  const uniforms = {
    phase:{value:0}, wind:{value:1}, heightPx:{value:0},
    paper:{value:front.material.map}, accent:{value:tint}
  };
  const material = new T.ShaderMaterial({
    uniforms, transparent:true, depthWrite:false,
    vertexShader:`
      uniform float phase, wind, heightPx;
      uniform sampler2D paper;
      uniform vec3 accent;
      attribute vec4 seed;
      varying vec4 ink;
      varying float angle;
      void main() {
        float releaseAt = seed.w;
        if (phase <= releaseAt || phase >= 1.0-releaseAt) {
          gl_Position = vec4(2.0,2.0,2.0,1.0);
          gl_PointSize = 1.0;
          return;
        }
        float age = (phase-releaseAt)/(1.0-2.0*releaseAt);
        float flight = sin(3.141593*age);
        vec3 p = position;
        // Curl the paper into streams of different depths as it lifts off.
        float wave = p.y*2.9 + p.x*.8 + phase*6.28 + seed.y*.9;
        float scatter = seed.x*2.0-1.0;
        p.x += wind*flight*(1.75*cos(age*3.141593) + .83*sin(wave) + scatter);
        p.y += flight*(.48 + .38*cos(wave) + (seed.y-.5)*1.45 - .29*max(p.y,0.0));
        p.z += flight*(.48 + 1.3*cos(wave) + scatter*1.25);
        vec4 view = modelViewMatrix * vec4(p,1.0);
        gl_Position = projectionMatrix * view;
        float scale = heightPx * projectionMatrix[1][1] / (-2.0*view.z);
        float glint = pow(max(0.0, sin(23.0*phase + seed.x*73.0)),8.0);
        float size = mix(.037,.009+.035*seed.z*seed.z,flight);
        gl_PointSize = max(1.0, scale*size*(1.0+.65*glint*flight));
        vec3 page = texture2D(paper,uv).rgb;
        vec3 color = mix(accent*accent,vec3(1.0),seed.z*seed.z+.25*glint);
        ink = vec4(mix(page,color,smoothstep(0.0,.36,flight)),1.0-flight*(.56-.46*seed.z));
        angle = 6.28*(seed.x+age*seed.y);
      }`,
    fragmentShader:`
      varying vec4 ink;
      varying float angle;
      void main() {
        vec2 p = gl_PointCoord - .5;
        vec2 flake = abs(mat2(cos(angle),sin(angle),-sin(angle),cos(angle))*p);
        float edge = max(flake.x,flake.y*1.32);
        gl_FragColor = vec4(ink.rgb, ink.a*(1.0-smoothstep(.29,.45,edge)));
        #include <colorspace_fragment>
      }`
  });
  const flecks = new T.Points(geometry,material);
  flecks.renderOrder = 3;
  front.add(flecks);
  return {
    update(phase,direction) {
      flecks.visible = phase > 0 && phase < 1;
      front.material.alphaTest = Math.max(.001, Math.min(phase,1-phase)/releaseWindow);
      uniforms.phase.value = phase;
      uniforms.wind.value = direction;
      uniforms.heightPx.value = canvas.height;
      uniforms.paper.value = front.material.map;
    },
    dispose() { mask.dispose(); }
  };
}

export async function createScene(canvas, cards, themes, active, progress, turnMs) {
  const compact = matchMedia('(max-width: 760px), (pointer: coarse)').matches;
  const context = canvas.getContext('webgl2',{alpha:true, antialias:!compact, powerPreference:'low-power'});
  if (!context) throw new Error('WebGL is unavailable');
  const renderer = new T.WebGLRenderer({canvas,context,alpha:true,antialias:!compact});
  const world = new T.Scene();
  const camera = new T.PerspectiveCamera(38,1,.1,45);
  const resize = new ResizeObserver(() => {
    const {clientWidth:w,clientHeight:h} = canvas;
    if (!w || !h) return;
    renderer.setPixelRatio(Math.min(devicePixelRatio,compact?1.25:1.8));
    renderer.setSize(w,h,false);
    camera.aspect = w/h;
    camera.updateProjectionMatrix();
  });
  resize.observe(canvas);
  const maps = [];
  for (const card of cards) {
    const map = textureFor(card.querySelector('article'),compact);
    renderer.initTexture(map);
    maps.push(map);
    progress(35 + 7*maps.length);
    if (maps.length%2===0) await new Promise(requestAnimationFrame);
  }
  const palette = stagePalette();
  const {tone:tint, glow:light} = palette;
  const halo = glowMap();
  const material = (color,props={})=>new T.MeshStandardMaterial({color,...props});
  function mesh(parent,shape,surface,x=0,y=0,z=0) {
    const object = new T.Mesh(shape,surface);
    object.position.set(x,y,z);
    parent.add(object);
    return object;
  }
  const cylinder = (r,h,mat,y) => mesh(world,new T.CylinderGeometry(r,r,h,80),mat,0,y,0);
  const key = new T.DirectionalLight(0xfffaf5,1.53);
  key.position.set(-3,5,6);
  const rim = new T.SpotLight(tint,68,16,.63,.78);
  rim.position.set(1,4.4,1.5);
  rim.target.position.y = -2.7;
  world.add(key,rim,rim.target,new T.HemisphereLight(0xf2f6ff,0xb6cdd8,1.68));
  const glow = new T.PointLight(tint,9,5);
  glow.position.set(0,-2.42,1.4);
  world.add(glow);

  // Brushed circular plinth, luminous inlay and a soft contact shadow.
  const surface = material(0x17202a,{metalness:.42,roughness:.28});
  const line = new T.MeshBasicMaterial();
  const edge = new T.MeshBasicMaterial();
  cylinder(2.45,.09,material(0x090d13),-2.97);
  cylinder(2.54,.24,surface,-2.82);
  cylinder(2.55,.032,line,-2.715);
  cylinder(2.49,.032,edge,-2.683);
  cylinder(2.4,.022,surface,-2.663);
  function horizontalPlane(w,h,y,opacity,additive) {
    const mat = new T.MeshBasicMaterial({map:halo,transparent:true,depthWrite:false,opacity,
      blending:additive?T.AdditiveBlending:T.NormalBlending,color:additive?0xffffff:0x000000});
    const plane = mesh(world,new T.PlaneGeometry(w,h),mat,0,y);
    plane.rotation.x = -Math.PI/2;
    return plane;
  }
  const floor = horizontalPlane(12,8,-3.035,.95,true);
  const shadow = horizontalPlane(4.1,1.5,-2.64,.9,false);
  const bloom = new T.Sprite(new T.SpriteMaterial({map:halo,transparent:true,opacity:.43,
    blending:T.AdditiveBlending,depthWrite:false}));
  bloom.position.set(0,-2.71,2.63);
  bloom.scale.set(6.2,.53,1);
  world.add(bloom);

  const geometry = new T.PlaneGeometry(3.12,4.16,32,14);
  const vertices = geometry.attributes.position;
  for (let i=0;i<vertices.count;i++) {
    const x = vertices.getX(i), y = vertices.getY(i);
    vertices.setZ(i,paperDepth(x,y));
  }
  geometry.computeVertexNormals();
  function page(side) {
    const mat = material(0xffffff,{map:maps[0],roughness:.83,side:T.DoubleSide,
      transparent:side,opacity:side?.54:1,depthWrite:!side});
    const sheet = mesh(world,geometry,mat);
    sheet.userData.zoom = 0;
    return sheet;
  }
  const front = page(false), left = page(true), right = page(true);
  const particles = paperParticles(front,canvas,tint,compact);
  function setPages(index) {
    front.material.map = maps[index];
    left.material.map = maps[(index+maps.length-1)%maps.length];
    right.material.map = maps[(index+1)%maps.length];
  }
  let current = active();
  setPages(current);

  // Stationery has actual depth. The pencil is a hexagonal barrel with a ferrule and graphite tip.
  const pencil = new T.Group(), clip = new T.Group(), plane = new T.Group();
  world.add(pencil,clip,plane);
  const metal = material(0xffce78,{metalness:.5,roughness:.23});
  for (const [a,b,length,y,color,sides] of [
    [.077,.077,1.38,0,0xffae23,6],[.081,.081,.16,.74,0xc1c8c9,24],
    [.076,.076,.19,.905,0x48b9d8,18],[.077,.018,.24,-.81,0xf8d5a0,6],
    [.018,0,.09,-.975,0x222434,8]
  ]) mesh(pencil,new T.CylinderGeometry(a,b,length,sides),material(color),0,y);
  const path = new T.CatmullRomCurve3([
    [-.11,.13],[-.11,-.29],[0,-.39],[.11,-.29],[.11,.29],[.02,.375],[-.065,.29],
    [-.065,-.22],[0,-.28],[.061,-.22],[.061,.15]
  ].map(([x,y])=>new T.Vector3(x,y,0)));
  mesh(clip,new T.TubeGeometry(path,80,.019,8,false),metal);
  for (const side of [-1,1]) {
    const g = new T.BufferGeometry();
    g.setAttribute('position',new T.Float32BufferAttribute([
      .78,.32,0, -.63,.42*side,.15, -.36,-.09,.02,
      .78,.32,0, -.36,-.09,.02, -.28,-.29,-.18
    ],3));
    g.computeVertexNormals();
    mesh(plane,g,material(side>0?0xf8ffff:0xa4c9eb,{side:T.DoubleSide}));
  }
  const dust = new T.BufferGeometry();
  const positions = [];
  for (let i=0;i<(compact?36:96);i++) positions.push(Math.random()*12-6,Math.random()*8-4,Math.random()*3-3);
  dust.setAttribute('position',new T.Float32BufferAttribute(positions,3));
  const stars = new T.Points(dust,new T.PointsMaterial({map:halo,size:.062,transparent:true,
    depthWrite:false,blending:T.AdditiveBlending,opacity:.72}));
  world.add(stars);

  // Skill markers sit slightly in front of the side sheets and turn with the camera.
  const skills = {
    ENGINEERING:['</>', 'Java', 'SQL'], CLINICAL:['+', 'BLS', 'Care'],
    BUSINESS:['%', 'MBA', 'Sales'], RESEARCH:['Σ', 'Data', 'MSc'], PORTFOLIO:['UX', 'UI', 'Aa']
  };
  const badges = Array.from({length:3}, () => {
    const image = document.createElement('canvas');
    image.width=256; image.height=160;
    const map=new T.CanvasTexture(image);
    map.colorSpace=T.SRGBColorSpace;
    const badge=mesh(world,new T.PlaneGeometry(.9,.56),new T.MeshBasicMaterial({map,transparent:true}));
    badge.visible=false;
    return badge;
  });
  function labelBadges() {
    const labels=skills[cards[current].dataset.key];
    plane.visible=pencil.visible=!labels;
    for (const [i,badge] of badges.entries()) {
      badge.visible=!!labels;
      if (!labels) continue;
      const map=badge.material.map;
      const ctx=map.image.getContext('2d');
      ctx.clearRect(0,0,256,160);
      const gradient=ctx.createLinearGradient(0,0,256,180);
      gradient.addColorStop(0,themes[current].tone);
      gradient.addColorStop(.9,themes[current].glow);
      ctx.fillStyle=gradient;
      ctx.beginPath(); ctx.roundRect(6,8,244,140,24); ctx.fill();
      ctx.fillStyle=themes[current].night+'e6';
      ctx.beginPath(); ctx.roundRect(9,11,236,126,20); ctx.fill();
      ctx.fillStyle='white'; ctx.font='bold 64px Arial'; ctx.textAlign='center';
      ctx.fillText(labels[i],127,96,207);
      map.needsUpdate=true;
    }
  }
  labelBadges();

  let travel=0, mx=0, my=0, dx=0, dy=0, visible=true, last=0, direction=1;
  let start=performance.now(), turn=-turnMs, flipped=true, target=current, frame;
  // The three sheets overlap. Pick the nearest curved surface under the cursor.
  const pages = [front,left,right];
  const ray = new T.Raycaster();
  const cursor = new T.Vector2();
  const stage = canvas.parentElement;
  let hovered = null;
  function setHover(sheet) {
    if (hovered === sheet) return;
    hovered = sheet;
    stage.classList.toggle('zooming', !!sheet);
  }
  const clearHover = () => setHover(null);
  const pointer = event => {
    if (event.pointerType === 'touch') return clearHover();
    mx = event.clientX/innerWidth-.5;
    my = event.clientY/innerHeight-.5;
    if (!visible || !event.target.closest('#templates') || event.target.closest('.picker')) return clearHover();
    const rect = canvas.getBoundingClientRect();
    cursor.set(2*(event.clientX-rect.left)/rect.width-1,1-2*(event.clientY-rect.top)/rect.height);
    ray.setFromCamera(cursor,camera);
    setHover(ray.intersectObjects(pages,false)[0]?.object ?? null);
  };
  window.addEventListener('pointermove',pointer,{passive:true});
  document.documentElement.addEventListener('pointerleave',clearHover);
  window.addEventListener('blur',clearHover);
  const watch = new IntersectionObserver(([entry])=>{
    visible=entry.isIntersecting;
    if (visible && !frame) frame=requestAnimationFrame(draw);
  });
  watch.observe(canvas);
  const white = new T.Color(0xffffff);
  function draw(now) {
    frame=0;
    if (!visible) return;
    frame=requestAnimationFrame(draw);
    if (compact && now-last<30) return;
    const dt = Math.min(100,now-last);
    last=now;
    const t=(now-start)/1000;
    const f=Math.min(1,Math.max(0,(now-turn)/turnMs));
    const ease=f*f*(3-2*f), pulse=Math.sin(ease*Math.PI);
    if (!flipped && ease>=.5) {
      current=target;
      setPages(current);
      labelBadges();
      flipped=true;
    }
    const mix=1-Math.exp(-dt/118);
    palette.update(now);
    dx+=(mx-dx)*mix; dy+=(my-dy)*mix;
    const scale=Math.max(1,.96/camera.aspect);
    camera.position.set(dx*1.34+direction*.74*pulse+travel*3, -1.52+dy*.56+travel*2.3, (10.6+pulse*.64-2.2*travel)*scale);
    camera.lookAt(0,-.36*travel,0);
    // Ease the selected page towards the reader, keeping the podium and controls fixed.
    for (const sheet of pages) {
      sheet.userData.zoom += ((hovered===sheet ? 1 : 0)-sheet.userData.zoom)*mix;
    }
    const focus=front.userData.zoom;
    const drift=Math.sin(t*1.15)*.046;
    particles.update(f,direction);
    const angle=direction*.23*Math.sin(ease*2*Math.PI);
    front.scale.setScalar(1+.23*focus);
    front.rotation.set(T.MathUtils.lerp(-.045+dy*.1,.13,focus)+travel*.32,
      angle+(-.18+dx*.23)*(1-focus)+travel*.89,(.052+.015*Math.sin(t*.83))*(1-focus)-pulse*.09*direction);
    front.position.set(-Math.sin(ease*2*Math.PI)*.22*direction+travel*.46,
      -.32+drift*(1-focus)+.08*pulse+.29*focus, .16-.25*pulse+.7*travel);
    shadow.position.x=front.position.x;
    shadow.material.opacity=.84-drift-pulse*.42;
    for (const [i,sheet] of [left,right].entries()) {
      const side=i?1:-1;
      const lift=sheet.userData.zoom;
      sheet.position.set(side*(1.81+pulse*.4-.48*lift),-.38-drift*side*(1-lift)+.33*pulse+.33*lift,
        -1.35-pulse*.72+2.45*lift);
      sheet.rotation.set(.08+.05*lift,side*(-.46+pulse*.83+.33*lift),-side*(.19+drift)*(1-lift));
      sheet.scale.setScalar(.8+.29*lift);
      sheet.material.color.copy(tint).lerp(white,.38+.62*lift);
      sheet.material.opacity=(.54+.46*lift-.18*focus)*(1-.86*pulse);
    }
    const span=Math.min(3.22,camera.aspect*(compact?2.39:2.56));
    for (const [i,badge] of badges.entries()) {
      const side=i===0?-1:1;
      badge.position.set(span*side*.85,[.63,1.21,-1.06][i]+.09*Math.sin(t+i),.57);
      badge.rotation.set(.12,-side*.38,-side*.18+.14*Math.sin(t+i)+pulse);
      badge.scale.setScalar(Math.min(.97,camera.aspect*.74)*(1-.55*pulse));
    }
    pencil.position.set(span,-.55+drift*2+.54*pulse,.78);
    pencil.rotation.set(.12,.24*Math.sin(t*.63),-.44+drift-pulse*.69);
    clip.position.set(-span*.96,-1.22-drift*2+.34*pulse,.4);
    clip.rotation.set(.23,.25*Math.sin(t),-.6+pulse*1.7);
    plane.position.set(-span*.9,1.18+drift*2+.5*pulse,.1);
    plane.rotation.set(.43+.15*Math.sin(t),.23,.06+drift+.42*pulse);
    plane.scale.setScalar(Math.min(1,camera.aspect*(compact?.67:.77)));
    pencil.scale.setScalar(target%2===0?.93:.68);
    clip.scale.setScalar(target%2===0?.97:1.41);
    stars.rotation.z=.021*t+direction*.18*pulse;
    stars.material.color.copy(tint);
    line.color.copy(tint);
    edge.color.copy(tint).lerp(white,.73);
    floor.material.color.copy(light);
    bloom.material.color.copy(tint);
    surface.color.copy(light).multiplyScalar(.24);
    rim.color.copy(tint);
    glow.color.copy(light);
    glow.intensity=5+pulse*7;
    rim.intensity=42+pulse*27;
    renderer.render(world,camera);
  }
  draw(performance.now());
  return {
    palette,
    choose(index,sign) {
      if (target===index) return;
      clearHover();
      target=index;
      // A second click mid-flight can retarget the loose particles without
      // flashing a solid page for a frame between selections.
      const now=performance.now();
      if (now-turn>=turnMs) {
        direction=sign;
        turn=now;
      } else if (flipped) {
        turn=now-(turnMs-(now-turn));
      }
      flipped=false;
      if (!visible) { setPages(index); current=index; labelBadges(); flipped=true; turn=-turnMs; }
    },
    scroll(value) { travel=value; clearHover(); },
    stop() {
      clearHover();
      visible=false;
      cancelAnimationFrame(frame);
      watch.disconnect();
      resize.disconnect();
      window.removeEventListener('pointermove',pointer);
      document.documentElement.removeEventListener('pointerleave',clearHover);
      window.removeEventListener('blur',clearHover);
      world.traverse(obj=>{ obj.material?.dispose(); obj.geometry?.dispose(); });
      particles.dispose();
      for (const map of [...maps,halo]) map.dispose();
      for (const badge of badges) badge.material.map.dispose();
      renderer.dispose();
    }
  };
}
