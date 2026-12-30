// Knowlixa ecosystem scene (WebGL, Three.js). Original artwork: a glowing core, five product planets on tilted orbits,
// link beams with travelling pulses, and a depth particle field. Loaded only on capable desktop browsers.
import {
  WebGLRenderer, Scene, PerspectiveCamera, Group, Mesh, IcosahedronGeometry, SphereGeometry, TorusGeometry, ShaderMaterial,
  AdditiveBlending, BufferGeometry, Float32BufferAttribute, BufferAttribute, Points, LineSegments, LineBasicMaterial, EdgesGeometry,
  Color, Vector2, Vector3, Raycaster, Sprite, SpriteMaterial, CanvasTexture, MathUtils
} from 'three';

const FRESNEL_V = 'varying vec3 vN; varying vec3 vV; void main(){ vec4 mv = modelViewMatrix*vec4(position,1.); vN = normalize(normalMatrix*normal); vV = normalize(-mv.xyz); gl_Position = projectionMatrix*mv; }';
const CORE_F = 'uniform float t; uniform vec3 a; uniform vec3 b; varying vec3 vN; varying vec3 vV; void main(){ float f = pow(1.-abs(dot(vN,vV)),2.0); float w = .5+.5*sin(t*.8+vN.y*3.+vN.x*2.); vec3 c = mix(a,b,w*.7+f*.5); c += f*.6; gl_FragColor = vec4(c*(.35+f*1.1), .55+f*.45); }';
const NODE_F = 'uniform vec3 c; uniform float h; varying vec3 vN; varying vec3 vV; void main(){ float f = pow(1.-abs(dot(vN,vV)),2.4); float l = .35+.65*max(dot(vN,normalize(vec3(.4,.7,.6))),0.); vec3 col = c*(.25+.55*l)+c*f*(1.1+h); gl_FragColor = vec4(col,1.); }';

function glowTex(){
  const s = 128, cv = document.createElement('canvas'); cv.width = cv.height = s; const g = cv.getContext('2d');
  const r = g.createRadialGradient(s/2,s/2,0,s/2,s/2,s/2); r.addColorStop(0,'rgba(255,255,255,1)'); r.addColorStop(.25,'rgba(255,255,255,.35)'); r.addColorStop(1,'rgba(255,255,255,0)');
  g.fillStyle = r; g.fillRect(0,0,s,s); return new CanvasTexture(cv);
}

export function init(box, nodes, onFail){
  let renderer;
  try { renderer = new WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'high-performance' }); } catch (e) { onFail(); return null; }
  if (!renderer.getContext()) { onFail(); return null; }
  let dpr = Math.min(1.5, window.devicePixelRatio || 1);
  renderer.setPixelRatio(dpr); renderer.setClearColor(0x000000, 0);
  const cv = renderer.domElement; cv.className = 'xm-3d-cv'; cv.setAttribute('aria-hidden', 'true'); box.insertBefore(cv, box.firstChild);

  const scene = new Scene(), cam = new PerspectiveCamera(38, 1, .1, 60); cam.position.set(0, 0, 14.5);
  const world = new Group(); scene.add(world);
  const tex = glowTex();

  // core
  const coreMat = new ShaderMaterial({ uniforms: { t: { value: 0 }, a: { value: new Color('#35D6FF') }, b: { value: new Color('#A78BFA') } }, vertexShader: FRESNEL_V, fragmentShader: CORE_F, transparent: true });
  const core = new Mesh(new IcosahedronGeometry(1.15, 4), coreMat); world.add(core);
  const shell = new LineSegments(new EdgesGeometry(new IcosahedronGeometry(1.62, 1)), new LineBasicMaterial({ color: 0x35D6FF, transparent: true, opacity: .32 })); world.add(shell);
  const halo = new Sprite(new SpriteMaterial({ map: tex, color: 0x168BFF, transparent: true, opacity: .75, blending: AdditiveBlending, depthWrite: false })); halo.scale.set(8, 8, 1); world.add(halo);

  // orbit rings
  const ringMat = new LineBasicMaterial({ color: 0x78AAFF, transparent: true, opacity: .16 });
  const rings = [];
  [[3.1, .34, 0], [3.5, -.28, .2], [3.9, .12, -.3]].forEach(r => { const m = new Mesh(new TorusGeometry(r[0], .006, 6, 160), ringMat); m.rotation.x = Math.PI / 2 + r[1]; m.rotation.z = r[2]; world.add(m); rings.push(m); });

  // planets
  const N = nodes.length, planets = [], lbls = [];
  const lblBox = document.createElement('div'); lblBox.className = 'xm-3d-l'; box.appendChild(lblBox);
  nodes.forEach((n, i) => {
    const col = new Color(n.color);
    const mat = new ShaderMaterial({ uniforms: { c: { value: col }, h: { value: 0 } }, vertexShader: FRESNEL_V, fragmentShader: NODE_F });
    const mesh = new Mesh(new SphereGeometry(.34, 40, 28), mat); mesh.userData.i = i;
    const gl = new Sprite(new SpriteMaterial({ map: tex, color: col, transparent: true, opacity: .8, blending: AdditiveBlending, depthWrite: false })); gl.scale.set(1.9, 1.9, 1); mesh.add(gl);
    const ring = new Mesh(new TorusGeometry(.52, .012, 6, 64), new LineBasicMaterial({ color: col, transparent: true, opacity: .55 })); ring.rotation.x = 1.15; mesh.add(ring);
    const pivot = new Group(); pivot.rotation.x = (i % 2 ? -1 : 1) * (.18 + (i % 3) * .1); pivot.rotation.z = (i % 2 ? 1 : -1) * .12 * i; pivot.add(mesh); world.add(pivot);
    const R = 3.05 + (i % 3) * .42;
    planets.push({ mesh, mat, gl, ring, R, a: i * 6.2832 / N + .4, sp: .085 + i * .012, s: 1, pivot, col });
    const a = document.createElement('a'); a.className = 'xm-3d-a'; a.href = n.href; a.style.setProperty('--c', n.color);
    a.innerHTML = '<b>' + n.label + '</b><span>' + n.sub + '</span>'; lblBox.appendChild(a); lbls.push(a);
    a.addEventListener('pointerenter', () => hov = i); a.addEventListener('pointerleave', () => { if (hov === i) hov = -1; });
    a.addEventListener('focus', () => hov = i); a.addEventListener('blur', () => { if (hov === i) hov = -1; });
  });

  // beams + pulses
  const beamPos = new Float32Array(N * 6), beam = new LineSegments(new BufferGeometry(), new LineBasicMaterial({ color: 0x35D6FF, transparent: true, opacity: .4, blending: AdditiveBlending }));
  beam.geometry.setAttribute('position', new BufferAttribute(beamPos, 3)); beam.frustumCulled = false; world.add(beam);
  const PUL = N * 3, pulPos = new Float32Array(PUL * 3), pulCol = new Float32Array(PUL * 3);
  const pul = new Points(new BufferGeometry(), new ShaderMaterial({
    vertexShader: 'attribute vec3 col; varying vec3 vC; void main(){ vC = col; vec4 mv = modelViewMatrix*vec4(position,1.); gl_PointSize = 150./-mv.z; gl_Position = projectionMatrix*mv; }',
    fragmentShader: 'varying vec3 vC; void main(){ float d = length(gl_PointCoord-.5); if(d>.5) discard; gl_FragColor = vec4(vC, smoothstep(.5,0.,d)); }', transparent: true, depthWrite: false, blending: AdditiveBlending }));
  pul.geometry.setAttribute('position', new BufferAttribute(pulPos, 3)); pul.geometry.setAttribute('col', new BufferAttribute(pulCol, 3)); pul.frustumCulled = false; world.add(pul);
  planets.forEach((p, i) => { for (let k = 0; k < 3; k++) { const j = (i * 3 + k) * 3; pulCol[j] = p.col.r; pulCol[j + 1] = p.col.g; pulCol[j + 2] = p.col.b; } });

  // particle field
  const M = 1500, pp = new Float32Array(M * 3), pc = new Float32Array(M * 3), ps = new Float32Array(M);
  for (let i = 0; i < M; i++) {
    const r = 4.6 + Math.random() * 6.5, th = Math.random() * 6.2832, ph = Math.acos(2 * Math.random() - 1);
    pp[i * 3] = r * Math.sin(ph) * Math.cos(th); pp[i * 3 + 1] = r * Math.sin(ph) * Math.sin(th) * .75; pp[i * 3 + 2] = r * Math.cos(ph);
    const c = Math.random() < .18 ? new Color('#A78BFA') : new Color('#7FD8FF'); pc[i * 3] = c.r; pc[i * 3 + 1] = c.g; pc[i * 3 + 2] = c.b; ps[i] = .4 + Math.random() * 1.2;
  }
  const pg = new BufferGeometry(); pg.setAttribute('position', new BufferAttribute(pp, 3)); pg.setAttribute('col', new BufferAttribute(pc, 3)); pg.setAttribute('sz', new BufferAttribute(ps, 1));
  const field = new Points(pg, new ShaderMaterial({
    uniforms: { k: { value: dpr } },
    vertexShader: 'attribute vec3 col; attribute float sz; uniform float k; varying vec3 vC; varying float vA; void main(){ vC = col; vec4 mv = modelViewMatrix*vec4(position,1.); vA = clamp(1.-(-mv.z-6.)/16.,.1,1.); gl_PointSize = sz*k*38./-mv.z; gl_Position = projectionMatrix*mv; }',
    fragmentShader: 'varying vec3 vC; varying float vA; void main(){ float d = length(gl_PointCoord-.5); if(d>.5) discard; gl_FragColor = vec4(vC, vA*smoothstep(.5,.1,d)); }',
    transparent: true, depthWrite: false, blending: AdditiveBlending }));
  scene.add(field);

  // interaction
  const ray = new Raycaster(), mouse = new Vector2(9, 9); let hov = -1, mx = 0, my = 0, tx = 0, ty = 0, inside = false;
  function pm(e){ const r = box.getBoundingClientRect(); mouse.set(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1); tx = mouse.x; ty = mouse.y; inside = true; }
  function pl(){ inside = false; tx = ty = 0; mouse.set(9, 9); }
  box.addEventListener('pointermove', pm); box.addEventListener('pointerleave', pl);
  box.addEventListener('click', () => { if (hov > -1) location.href = nodes[hov].href; });

  function size(){ const r = box.getBoundingClientRect(); const w = Math.max(200, r.width), h = Math.max(200, r.height); renderer.setSize(w, h, false); cam.aspect = w / h; cam.updateProjectionMatrix(); }
  size(); const ro = new ResizeObserver(size); ro.observe(box);

  const v = new Vector3(), v2 = new Vector3();
  let run = false, vis = true, last = performance.now(), t = 0, frames = 0, acc = 0, stage = 0, dead = false;

  function frame(now){
    if (!run) return; requestAnimationFrame(frame);
    const dt = Math.min(.05, (now - last) / 1000); last = now; t += dt;
    // adaptive quality: step down once, then give up and let the page use the flat SVG version
    frames++; acc += dt; if (frames === 100) { const avg = acc / frames; if (avg > .026) { if (stage === 0) { stage = 1; dpr = 1; renderer.setPixelRatio(1); field.material.uniforms.k.value = 1; size(); } else { dispose(); onFail(); return; } } frames = 0; acc = 0; if (stage === 1 && avg > .03) { dispose(); onFail(); return; } }
    mx += (tx - mx) * .05; my += (ty - my) * .05;
    cam.position.x = mx * 1.1; cam.position.y = -my * .7 + .2; cam.lookAt(0, 0, 0);
    world.rotation.y = mx * .22; world.rotation.x = my * .1;
    field.rotation.y = t * .012 + mx * .08; field.rotation.x = my * .04;
    core.rotation.y = t * .18; core.rotation.x = t * .07; shell.rotation.y = -t * .1; shell.rotation.z = t * .05;
    coreMat.uniforms.t.value = t; const pulse = 1 + Math.sin(t * 1.6) * .03; core.scale.setScalar(pulse);
    // hover via raycast (skip while the pointer is outside)
    let hit = -1;
    if (inside) { ray.setFromCamera(mouse, cam); const h = ray.intersectObjects(planets.map(p => p.mesh), false); if (h.length) hit = h[0].object.userData.i; }
    if (hit !== -1 || (!lbls.some(l => l.matches(':hover')) && !lbls.some(l => l === document.activeElement))) hov = hit;
    box.style.cursor = hov > -1 ? 'pointer' : '';
    const rect = box.getBoundingClientRect();
    planets.forEach((p, i) => {
      p.a += dt * p.sp * (hov === i ? .15 : 1); const x = Math.cos(p.a) * p.R, z = Math.sin(p.a) * p.R;
      p.mesh.position.set(x, Math.sin(p.a * 2 + i) * .22, z);
      const tgt = hov === i ? 1.35 : 1; p.s += (tgt - p.s) * .12; p.mesh.scale.setScalar(p.s); p.mat.uniforms.h.value += ((hov === i ? .8 : 0) - p.mat.uniforms.h.value) * .12; p.ring.rotation.z += dt * .8;
      p.mesh.getWorldPosition(v); beamPos[i * 6] = 0; beamPos[i * 6 + 1] = 0; beamPos[i * 6 + 2] = 0; world.worldToLocal(v2.copy(v)); beamPos[i * 6 + 3] = v2.x; beamPos[i * 6 + 4] = v2.y; beamPos[i * 6 + 5] = v2.z;
      for (let k = 0; k < 3; k++) { const f = ((t * .22 + k / 3 + i * .17) % 1), j = (i * 3 + k) * 3; pulPos[j] = v2.x * f; pulPos[j + 1] = v2.y * f; pulPos[j + 2] = v2.z * f; }
      // label follows the planet in screen space
      const pr = v.clone().project(cam); const sx = (pr.x * .5 + .5) * rect.width, sy = (-pr.y * .5 + .5) * rect.height;
      const l = lbls[i]; l.style.transform = 'translate3d(' + sx.toFixed(1) + 'px,' + (sy + 34 * p.s).toFixed(1) + 'px,0) translateX(-50%)'; l.style.opacity = (.55 + .45 * (1 - (pr.z * .5 + .5))).toFixed(2); l.classList.toggle('on', hov === i);
    });
    beam.geometry.attributes.position.needsUpdate = true; pul.geometry.attributes.position.needsUpdate = true;
    beam.material.opacity = .32 + (hov > -1 ? .25 : 0);
    renderer.render(scene, cam);
  }
  function sync(){ const go = vis && !document.hidden && !dead; if (go && !run) { run = true; last = performance.now(); requestAnimationFrame(frame); } else if (!go) run = false; }
  const io = new IntersectionObserver(es => { vis = es[0].isIntersecting; sync(); }); io.observe(box);
  document.addEventListener('visibilitychange', sync);
  function dispose(){
    dead = true; run = false; io.disconnect(); ro.disconnect(); document.removeEventListener('visibilitychange', sync);
    scene.traverse(o => { if (o.geometry) o.geometry.dispose(); if (o.material) { (Array.isArray(o.material) ? o.material : [o.material]).forEach(m => { if (m.map) m.map.dispose(); m.dispose(); }); } });
    renderer.dispose(); cv.remove(); lblBox.remove();
  }
  sync(); requestAnimationFrame(() => box.classList.add('on'));
  return { dispose };
}
