import * as T from './three.module.min.js';
// The packaged GSAP builds use classic scripts. Load only after WebGL starts.
await Promise.all(['gsap.min.js','ScrollTrigger.min.js'].map(file => new Promise((resolve,reject) => {
  const script = document.createElement('script');
  script.async = false;
  script.src = new URL(file, import.meta.url).href;
  script.onload = resolve;
  script.onerror = () => reject(new Error('Could not load '+file));
  document.head.append(script);
})));

const {gsap, ScrollTrigger} = window;
gsap.registerPlugin(ScrollTrigger);

// World units are CSS pixels. Anchor the path to the real section heights, so a
// taller guide on phones, a wrapped nav or different account state still line up.
function route(width, height, narrow) {
  const points = [], widths = [];
  const size = Math.min(width, height*1.24, 1380);
  function at(selector) {
    const element = document.querySelector(selector);
    const y = element.getBoundingClientRect().top + scrollY;
    return (x, fraction, depth, spread) => {
      points.push(new T.Vector3(width*(x-.5), -y-element.offsetHeight*fraction, size*depth));
      widths.push(spread);
    };
  }
  const hero = at('#templates'), deck = at('#collection'), guide = at('#guide'), end = at('.finale');
  if (narrow) {
    const intro = at('.intro');
    intro(.38,-.65,-.07, .95);
    intro(.94,.01,-.02, .36);
    intro(1.01,.65, .02, .83);
    hero(.87,.09, .03, .97);
    hero(.16,.30,-.05, .61);
    hero(.075,.46, .02, .22);
    hero(.22,.60, .05, .72);
    hero(.84,.82,-.05, 1.04);
  } else {
    hero(1.18,-.24,-.14, 1.1);
    hero(.97,.13,-.04, 1.08);
    hero(.77,.29,.04, 1.25);
    hero(.545,.39,.01, .87);
    hero(.468,.512,-.018, .19);
    hero(.56,.642,.045, .54);
    hero(.818,.765,-.06, 1.18);
  }
  deck(.928,.01,-.024, 1.16);
  deck(.895,.214,.03, .37);
  deck(.598,.42,-.075, 1.2);
  deck(.175,.625,.04, 1.05);
  deck(.077,.77,.016, .24);
  deck(.248,.93,-.018, .79);
  guide(.685,-.008,-.1, 1.02);
  guide(.90,.285,.018, .34);
  if (narrow) {
    guide(.55,.431,-.07, 1.22);
    guide(.07,.53,.04, .5);
    guide(.55,.667,-.07, .98);
    guide(.95,.79,.04, .5);
  } else {
    guide(.74,.56,-.07, 1.28);
  }
  guide(.23,.885,-.035, .9);
  end(.089,.185,.025, .28);
  end(.20,.485,.035, .82);
  end(.79,.73,-.09, 1.29);
  end(1.01,1.04,.048, .52);
  end(.71,1.52,.02, .82);

  const curve = new T.CatmullRomCurve3(points);
  const count = (points.length-1)*(narrow?24:32);
  const centers = [], axes = [], params = [], index = [];
  const stars = [], particleParams = [];
  let previous, length = 0;
  for (let i=0; i<=count; i++) {
    const t = i/count, p = curve.getPoint(t), axis = curve.getTangent(t);
    const knot = t*(points.length-1), k = Math.min(widths.length-2,Math.floor(knot));
    const radius = T.MathUtils.lerp(widths[k],widths[k+1],T.MathUtils.smoothstep(knot-k,0,1));
    if (previous) length += p.distanceTo(previous)/size;
    previous = p;
    for (const side of [-1,1]) {
      centers.push(p.x,p.y,p.z);
      axes.push(axis.x,axis.y,axis.z);
      params.push(side,length,radius);
    }
    if (i>0) {
      const j = i*2;
      index.push(j-2,j-1,j,j,j-1,j+1);
    }
    if (!narrow || i%2===0) {
      const a = Math.sin(35.65*i+13), b = Math.cos(76.21*i);
      const band = i%3===0 ? .26 : .087*radius;
      stars.push(p.x+a*size*band,p.y+b*size*band,p.z+size*.065*b);
      particleParams.push(length,a,b);
    }
  }
  const strips = new T.InstancedBufferGeometry();
  const attribute = values => new T.Float32BufferAttribute(values,3);
  strips.setAttribute('position',attribute(centers));
  strips.setAttribute('axis',attribute(axes));
  strips.setAttribute('path',attribute(params));
  strips.setIndex(index);
  // One translucent veil, narrow filaments and trailing copies of the brightest
  // filaments. All lanes share a single draw call and the same curve.
  const lanes = [0,0,1,-1];
  const n = narrow?13:21;
  for (let i=0;i<n;i++) {
    const lane = 2*i/(n-1)-1;
    const seed = (i*1.618)%1;
    lanes.push(lane,seed,i===Math.floor(n/2)?2.35:.42+1.14*seed,0);
    if (i%4===1) lanes.push(lane,seed,2.15,.18);
  }
  strips.setAttribute('lane',new T.InstancedBufferAttribute(new Float32Array(lanes),4));
  strips.instanceCount = lanes.length/4;
  const motes = new T.BufferGeometry();
  motes.setAttribute('position',attribute(stars));
  motes.setAttribute('path',attribute(particleParams));
  return {strips,motes,size};
}

const ribbonVertex = `
  attribute vec3 axis, path;
  attribute vec4 lane;
  uniform float uTime, uScroll, uVelocity, uSize, uResolution;
  varying vec4 flux;
  varying float mist;
  void main() {
    mist = step(lane.w, -.5);
    float delay = max(0.,lane.w);
    float s = path.y;
    float progress = uScroll-delay*uVelocity*.045;
    float time = uTime-delay;
    float twist = s*3.85 - progress*6.28 + .34*sin(s*5.1+time*.77);
    float flow = s*9.3 - time*1.14 - progress*12.;
    vec3 across = normalize(vec3(-axis.y,axis.x,0.));
    vec3 deep = cross(axis,across);
    float wave = sin(s*4.45 - progress*8.4 + .42*sin(time*.59));
    float lift = .016*wave+.021*sin(7.*progress+2.3*s);
    vec3 center = position + uSize*(across*lift + deep*.036*cos(twist*.8));
    float strand = lane.x;
    float radius = path.z*uSize*(.086+.012*sin(flow*.62));
    float angle = twist + strand*.61 + .33*sin(flow*.58+lane.y*4.);
    float jitter = .105*sin(flow + strand*4.+lane.y*8.)+.046*cos(s*17.+lane.y*11.-time);
    center += radius*(1.-mist)*(across*(strand*(.67+.35*cos(angle))+jitter)
                               +deep*(strand*sin(angle)+.42*jitter));
    vec4 view = modelViewMatrix * vec4(center,1.);
    float px = -2.*view.z / (projectionMatrix[1][1]*uResolution);
    float thickness = max(px*.70, uSize*.00114*lane.z);
    float spread = mix(thickness*4.0, radius*1.47 + .018*uSize,mist);
    view.xy += across.xy*path.x*spread;
    gl_Position = projectionMatrix*view;
    float focus = 1.-smoothstep(.17,1.08,path.z);
    float pulse = pow(.5+.5*cos(flow*.8+lane.y*3.),5.);
    float highlight = pow(.5+.5*cos(4.3*s-progress*27.-time*1.57),7.);
    float energy = (.26 + .56*pulse + .62*highlight + .36*focus)*(1.+.22*abs(uVelocity));
    flux = vec4(path.x,energy*mix(1.,.23,step(.01,delay)),lane.y,focus);
  }`;

const ribbonFragment = `
  varying vec4 flux;
  varying float mist;
  void main() {
    float edge = abs(flux.x);
    float hot = exp(-edge*edge*43.);
    float veil = exp(-edge*edge*3.7)*(1.-smoothstep(.73,1.,edge));
    // Store separate light intensities for the primary, secondary and ambient
    // bands. Color them together after the bloom pass to avoid stale hues.
    vec3 filament = vec3(hot*(.35+.55*flux.z),veil*.31,hot*.61*smoothstep(.55,.95,flux.z));
    vec3 fog = vec3(.015,.115+.084*flux.w,.006)*veil;
    gl_FragColor = vec4(mix(filament,fog,mist)*flux.y,1.);
  }`;

const particleVertex = `
  attribute vec3 path;
  uniform float uTime, uScroll, uSize, uResolution;
  varying float spark;
  void main() {
    float phase = path.x*7.+uTime*.61+uScroll*9.;
    vec3 p = position + uSize*vec3(.028*sin(phase),.042*cos(phase*.65),.04*sin(phase*1.1));
    vec4 view = modelViewMatrix*vec4(p,1.);
    gl_Position = projectionMatrix*view;
    spark = pow(.5+.5*sin(path.z*18.+phase*1.55),3.);
    gl_PointSize = max(2., (.002+.005*spark)*uSize*uResolution*projectionMatrix[1][1]/(-2.*view.z));
  }`;
const particleFragment = `
  varying float spark;
  void main() {
    vec2 p = gl_PointCoord-.5;
    float r = dot(p,p);
    gl_FragColor = vec4(vec3(.58,.32,.52)*spark*(exp(-r*52.)+.21*exp(-r*15.)),1.);
  }`;

// Diffuse the wide bloom on a small surface. Blurring the reduced image keeps
// individual mip texels from appearing as squares around the tighter bends.
const quadVertex = 'varying vec2 screen; void main(){screen=uv; gl_Position=vec4(position.xy,0.,1.);}';
const bloomFragment = `
  uniform sampler2D uLight;
  uniform float uDensity;
  varying vec2 screen;
  void main() {
    vec2 stride = 32.0 * uDensity / vec2(textureSize(uLight,0));
    vec3 total = vec3(0.);
    float weights = 0.;
    for (int j=-2; j<=2; j++) {
      for (int i=-2; i<=2; i++) {
        vec2 delta = vec2(float(i),float(j));
        float weight = exp(-.40*dot(delta,delta));
        total += weight * textureLod(uLight,screen+delta*stride,4.).rgb;
        weights += weight;
      }
    }
    gl_FragColor = vec4(total/weights,1.);
  }`;

// Refract the faint outer light without blurring the cores.
const lightFragment = `
  uniform sampler2D uLight, uBloom;
  uniform vec3 uTone, uGlow, uNight;
  uniform float uTime, uScroll, uVelocity, uDensity;
  varying vec2 screen;
  void main() {
    vec2 p = screen;
    vec2 shift = vec2(sin(p.y*112.+uTime*.7),cos(p.x*20.+uTime*.55))*vec2(.003,.0008);
    vec3 core = textureLod(uLight,p,0.).rgb;
    float lod = log2(uDensity);
    vec3 nearLight = textureLod(uLight,p+shift*.23,2.+lod).rgb;
    vec3 midLight = textureLod(uLight,p+shift,3.4+lod).rgb;
    vec3 farLight = texture2D(uBloom,p+shift*2.).rgb;
    float bloom = dot(nearLight*.48+midLight*.44+farLight*.91,vec3(.64,1.,.35));
    vec3 primary = uTone / max(max(uTone.r,uTone.g),uTone.b);
    vec3 secondary = uGlow / max(max(uGlow.r,uGlow.g),uGlow.b);
    vec3 aura = secondary * sqrt(secondary);
    vec3 rim = sqrt(primary);
    vec3 lit = (primary*.80 + uTone*.43)*core.r + aura*.45*core.g + rim*.85*core.b;
    lit += (aura*.56+uGlow*.45)*bloom*(1.+.24*abs(uVelocity));
    lit += rim*(.84*core.r+.29*bloom)*smoothstep(.38,1.,nearLight.r+core.r);
    vec2 lamp = vec2(.52+.3*cos(uScroll*8.),.88-.76*uScroll);
    vec2 d = (p-lamp)*vec2(1.,3.);
    vec3 ambient = uNight*.32 + uGlow*.046*exp(-dot(d,d)*5.);
    // A soft shoulder retains the highlight color where several lanes cross.
    gl_FragColor = vec4(ambient+lit/(1.+.63*lit),1.);
    #include <colorspace_fragment>
  }`;

export function createEnergy(palette) {
  const canvas = document.createElement('canvas');
  canvas.id = 'energy-ribbon';
  canvas.setAttribute('aria-hidden','true');
  const context = canvas.getContext('webgl2',{alpha:false,antialias:false,powerPreference:'low-power'});
  if (!context) return;
  const renderer = new T.WebGLRenderer({canvas,context,alpha:false,antialias:false});
  const light = new T.WebGLRenderTarget(1,1,{
    depthBuffer:false, stencilBuffer:false, generateMipmaps:true,
    minFilter:T.LinearMipmapLinearFilter, magFilter:T.LinearFilter
  });
  const world = new T.Scene(), camera = new T.PerspectiveCamera(45,1,1,9000);
  const bloom = new T.WebGLRenderTarget(1,1,{depthBuffer:false});
  const uniforms = {
    uBloom:{value:bloom.texture},
    uLight:{value:light.texture}, uTime:{value:0}, uScroll:{value:0}, uVelocity:{value:0},
    uSize:{value:0}, uResolution:{value:1}, uDensity:{value:1},
    uTone:{value:palette.tone}, uNight:{value:palette.night}, uGlow:{value:palette.glow}
  };
  function additive(vertexShader,fragmentShader) {
    return new T.ShaderMaterial({uniforms,vertexShader,fragmentShader,
      blending:T.AdditiveBlending,depthTest:false,depthWrite:false,transparent:true,
      side:T.DoubleSide,forceSinglePass:true});
  }
  const ribbon = new T.Mesh(new T.BufferGeometry(),additive(ribbonVertex,ribbonFragment));
  const sparks = new T.Points(new T.BufferGeometry(),additive(particleVertex,particleFragment));
  ribbon.frustumCulled = sparks.frustumCulled = false;
  world.add(ribbon,sparks);
  function pass(fragmentShader) {
    const plane = new T.Mesh(new T.PlaneGeometry(2,2),new T.ShaderMaterial({
      uniforms,depthTest:false,depthWrite:false,vertexShader:quadVertex,fragmentShader
    }));
    plane.frustumCulled = false;
    return plane;
  }
  const diffuse = pass(bloomFragment), output = pass(lightFragment);
  const flat = new T.OrthographicCamera(-1,1,1,-1,0,1);
  // The browser scrolls the whole ribbon with the document. Only the twist,
  // highlights and secondary trails depend on ScrollTrigger, without a tween.
  const trigger = ScrollTrigger.create({start:0, end:'max'});
  let frame, last=0, elapsed=0, narrow, height, width, stopped=false;
  let scale=1, slow=0;
  function resolution() {
    // Bound GPU work by pixels rather than the number of page sections.
    const cap = narrow ? 1000000 : 1600000;
    const ratio = Math.min(devicePixelRatio,renderer.capabilities.maxTextureSize/Math.max(width,height),
      Math.sqrt(cap/(width*height))) * scale;
    const w = Math.max(1,Math.round(width*ratio)), h = Math.max(1,Math.round(height*ratio));
    renderer.setSize(w,h,false);
    light.setSize(w,h);
    bloom.setSize(Math.ceil(w/12),Math.ceil(h/12));
    uniforms.uResolution.value = h;
    uniforms.uDensity.value = ratio;
  }
  function layout() {
    width = canvas.clientWidth;
    height = canvas.clientHeight;
    if (!width || !height) return;
    narrow = width<=760;
    const next = route(width,innerHeight,narrow);
    ribbon.geometry.dispose();
    sparks.geometry.dispose();
    ribbon.geometry = next.strips;
    sparks.geometry = next.motes;
    uniforms.uSize.value = next.size;
    camera.aspect = width/height;
    camera.position.y = -height/2;
    camera.position.z = height/(2*Math.tan(T.MathUtils.degToRad(camera.fov/2)));
    camera.far = camera.position.z + next.size;
    camera.updateProjectionMatrix();
    resolution();
    document.body.style.setProperty('--nav-height',document.querySelector('header').offsetHeight+'px');
    trigger.refresh();
  }

  function draw(now) {
    if (stopped || document.hidden) return;
    frame = requestAnimationFrame(draw);
    const dt = now-last;
    const progress = trigger.progress;
    const delta = progress-uniforms.uScroll.value;
    if (!delta && dt < (narrow?30:14)) return;
    if (last && dt>39 && dt<600) slow++;
    else slow = Math.max(0,slow-1);
    if (slow>12 && scale>.72) {
      scale *= .83;
      slow=0;
      resolution();
    }
    elapsed += Math.min(dt,70)*.001;
    last=now;
    palette.update(now);
    uniforms.uTime.value = elapsed;
    uniforms.uScroll.value = progress;
    uniforms.uVelocity.value = T.MathUtils.clamp(delta*1000/Math.max(dt,1),-1,1);
    renderer.setRenderTarget(light);
    renderer.render(world,camera);
    renderer.setRenderTarget(bloom);
    renderer.render(diffuse,flat);
    renderer.setRenderTarget(null);
    renderer.render(output,flat);
  }
  function visibility() {
    cancelAnimationFrame(frame);
    if (!document.hidden) { last=0; frame=requestAnimationFrame(draw); }
  }
  const resize = new ResizeObserver(layout);
  function stop() {
    if (stopped) return;
    stopped=true;
    cancelAnimationFrame(frame);
    resize.disconnect();
    document.removeEventListener('visibilitychange',visibility);
    canvas.removeEventListener('webglcontextlost',stop);
    trigger.kill();
    for (const obj of [ribbon,sparks,diffuse,output]) {
      obj.geometry.dispose();
      obj.material.dispose();
    }
    light.dispose();
    bloom.dispose();
    renderer.dispose();
    canvas.remove();
    document.body.classList.remove('energy-on');
  }
  try {
    document.body.prepend(canvas);
    layout();
    draw(performance.now());
    document.body.classList.add('energy-on');
    for (const el of document.querySelectorAll('body,header,.hero,#collection,#guide,.finale')) resize.observe(el);
    canvas.addEventListener('webglcontextlost',stop);
    document.addEventListener('visibilitychange',visibility);
  } catch (error) {
    stop();
    throw error;
  }
  return {stop};
}
