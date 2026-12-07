"use client";

// Warp Starfield — WebGL2 instanced hyperspace hero.
// Press and hold (pointer, Space or Enter) to jump. All per-frame work lives in
// refs and a single rAF loop; React only renders the static DOM once.

import { useEffect, useRef, type ReactNode } from 'react';

export interface WarpStarfieldProps {
  /** Small uppercase mono label above the headline. */
  eyebrow?: ReactNode;
  /** Headline. Also rendered as the zoom-blur ghost. */
  title?: ReactNode;
  subtitle?: ReactNode;
  /** Call-to-action area (links/buttons). Clicks here never trigger a jump. */
  children?: ReactNode;
  /** Optional media behind the stars. */
  backgroundImageSrc?: string;
  backgroundVideoSrc?: string;
  /** Show velocity readout, meter and hint pill. */
  showHud?: boolean;
  /** Allow press-and-hold to jump. */
  interactive?: boolean;
  /** Idle auto-jump demo (always off with prefers-reduced-motion). */
  autoplay?: boolean;
  /** Dim the field, for use as a quiet background. */
  dim?: boolean;
  starCount?: number;
  /** World units per second at rest. */
  cruiseSpeed?: number;
  /** Added velocity at full warp (scaled by warp²). */
  warpSpeed?: number;
  rampUpSeconds?: number;
  rampDownSeconds?: number;
  /** Motion-blur exposure: streak length = velocity × this. */
  exposure?: number;
  /** Barrel distortion at rest; rises with warp. */
  barrel?: number;
  className?: string;
}

const DEPTH = 60;
const NEAR = 0.35;
const BASE_FOCAL = 1.15;

const VERT = `#version 300 es
layout(location=0) in vec2 aCorner;   // x: 0..1 along, y: -1..1 across
layout(location=1) in vec4 aStar;     // x, y, depth phase, random
uniform vec2 uRes;
uniform vec2 uVp;
uniform float uTravel, uStretch, uFocal, uBarrel, uDpr;
out vec2 vLocal;
out float vLen, vHalfW, vAlpha;

vec2 project(vec3 p) {
  vec2 n = p.xy / p.z * uFocal;
  n.x *= uRes.y / uRes.x;
  n *= 1.0 + uBarrel * dot(n, n);
  return n + uVp;
}

void main() {
  float z = mod(aStar.z * ${DEPTH.toFixed(1)} - uTravel, ${DEPTH.toFixed(1)}) + ${NEAR};
  vec2 head = (project(vec3(aStar.xy, z)) * 0.5 + 0.5) * uRes;
  vec2 tail = (project(vec3(aStar.xy, z + uStretch)) * 0.5 + 0.5) * uRes;

  vec2 d = head - tail;
  float len = length(d);
  vec2 dir = len > 1e-3 ? d / len : vec2(1.0, 0.0);
  vec2 nrm = vec2(-dir.y, dir.x);

  // Closer stars are wider; never thinner than ~0.75px — fade alpha instead.
  float w = min((0.9 + aStar.w * 0.8) * uDpr * (7.0 / z), 6.0 * uDpr);
  float minW = 0.75 * uDpr;
  float thin = clamp(w / minW, 0.0, 1.0);
  w = max(w, minW);
  float pad = w + uDpr;

  float along = mix(-pad, len + pad, aCorner.x);
  vec2 pos = tail + dir * along + nrm * aCorner.y * pad;

  vLocal = vec2(along, aCorner.y * pad);
  vLen = len;
  vHalfW = w * 0.5;
  float farFade = 1.0 - smoothstep(${(DEPTH * 0.6).toFixed(1)}, ${DEPTH.toFixed(1)}, z);
  vAlpha = farFade * thin * (0.55 + 0.45 * aStar.w);
  gl_Position = vec4(pos / uRes * 2.0 - 1.0, 0.0, 1.0);
}`;

const FRAG = `#version 300 es
precision highp float;
in vec2 vLocal;
in float vLen, vHalfW, vAlpha;
uniform float uWarp;
out vec4 outColor;

void main() {
  // Capsule distance to the tail→head segment: dots when slow, streaks when fast.
  vec2 q = vLocal - vec2(clamp(vLocal.x, 0.0, vLen), 0.0);
  float dist = length(q);
  float core = 1.0 - smoothstep(vHalfW * 0.35, vHalfW + 0.9, dist);

  float t = vLen > 0.0 ? clamp(vLocal.x / vLen, 0.0, 1.0) : 1.0; // 0 tail, 1 head
  vec3 white = vec3(1.0);
  vec3 blue = vec3(0.48, 0.64, 1.0);
  vec3 pink = vec3(1.0, 0.55, 0.78);
  vec3 col = t > 0.5
    ? mix(white, blue, (t - 0.5) * 2.0 * uWarp)
    : mix(mix(white, pink, uWarp), white, t * 2.0);

  float streakiness = clamp(vLen / (vHalfW * 6.0 + 1.0), 0.0, 1.0);
  float tailFade = mix(1.0, mix(0.08, 1.0, t), streakiness);

  float a = core * tailFade * vAlpha;
  outColor = vec4(col * a, a);
}`;

const easeInOutCubic = (x: number) => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);

function compile(gl: WebGL2RenderingContext, type: number, src: string) {
  const s = gl.createShader(type)!;
  gl.shaderSource(s, src);
  gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s) ?? 'shader');
  return s;
}

function initGL(canvas: HTMLCanvasElement, starCount: number) {
  const gl = canvas.getContext('webgl2', { alpha: true, antialias: false, premultipliedAlpha: true });
  if (!gl) return null;
  try {
    const prog = gl.createProgram()!;
    gl.attachShader(prog, compile(gl, gl.VERTEX_SHADER, VERT));
    gl.attachShader(prog, compile(gl, gl.FRAGMENT_SHADER, FRAG));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog) ?? 'link');

    const vao = gl.createVertexArray();
    gl.bindVertexArray(vao);

    const corners = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, corners);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, -1, 0, 1, 1, -1, 1, 1]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0);
    gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);

    // Stars on a wide ellipse, with a hole in the middle so nothing sits on the vanishing point.
    const data = new Float32Array(starCount * 4);
    for (let i = 0; i < starCount; i++) {
      const a = Math.random() * Math.PI * 2;
      const r = 1.2 + Math.sqrt(Math.random()) * 22;
      data[i * 4] = Math.cos(a) * r * 1.6;
      data[i * 4 + 1] = Math.sin(a) * r;
      data[i * 4 + 2] = Math.random();
      data[i * 4 + 3] = Math.random();
    }
    const stars = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, stars);
    gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
    gl.enableVertexAttribArray(1);
    gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 0, 0);
    gl.vertexAttribDivisor(1, 1);

    gl.useProgram(prog);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE);

    const u = (n: string) => gl.getUniformLocation(prog, n);
    const dispose = () => {
      gl.deleteBuffer(corners);
      gl.deleteBuffer(stars);
      gl.deleteVertexArray(vao);
      gl.deleteProgram(prog);
    };
    return {
      gl,
      starCount,
      dispose,
      uni: {
        res: u('uRes'), vp: u('uVp'), travel: u('uTravel'), stretch: u('uStretch'),
        focal: u('uFocal'), barrel: u('uBarrel'), dpr: u('uDpr'), warp: u('uWarp'),
      },
    };
  } catch (err) {
    console.warn('WarpStarfield: WebGL2 setup failed', err);
    return null;
  }
}

const CSS = `
.wsf-root{position:relative;width:100%;height:100%;container-type:size;overflow:hidden;background:#050506;color:#ededef;
  font-family:'Geist',system-ui,sans-serif;touch-action:pan-y;-webkit-touch-callout:none;user-select:none;-webkit-user-select:none;outline:none;isolation:isolate}
.wsf-root[data-interactive="true"]{cursor:grab}
.wsf-root[data-holding="true"]{cursor:grabbing}
.wsf-root:focus-visible{box-shadow:inset 0 0 0 2px rgba(122,162,255,.6)}
.wsf-media{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:.25;pointer-events:none}
.wsf-stage{position:absolute;inset:0;will-change:transform}
.wsf-canvas{position:absolute;inset:0;width:100%;height:100%;display:block}
.wsf-root[data-dim="true"] .wsf-canvas{opacity:.45}
.wsf-bloom{position:absolute;left:50%;top:50%;width:70cqmin;height:70cqmin;margin:-35cqmin 0 0 -35cqmin;border-radius:50%;pointer-events:none;
  background:radial-gradient(circle,rgba(190,210,255,.55) 0%,rgba(122,162,255,.18) 30%,transparent 65%);mix-blend-mode:screen;opacity:.12;will-change:transform,opacity}
.wsf-vignette{position:absolute;inset:0;pointer-events:none;background:radial-gradient(ellipse at center,transparent 45%,rgba(0,0,0,.65) 100%)}
.wsf-content{position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;
  padding:clamp(16px,6cqw,64px);pointer-events:none}
.wsf-eyebrow{font-family:'Geist Mono',ui-monospace,monospace;font-size:clamp(10px,1.1cqw,12px);letter-spacing:.14em;text-transform:uppercase;color:#a1a1a6;
  margin-bottom:clamp(12px,2.2cqh,24px)}
.wsf-title-wrap{position:relative;display:grid}
.wsf-title,.wsf-ghost{grid-area:1/1;margin:0;font-weight:600;font-size:clamp(34px,8.4cqw,120px);line-height:.95;letter-spacing:-.045em;will-change:transform,filter}
.wsf-ghost{color:#c9d6ff;opacity:0;pointer-events:none}
.wsf-sub{margin-top:clamp(12px,2.4cqh,28px);max-width:min(560px,86cqw);font-size:clamp(13px,1.5cqw,18px);line-height:1.5;color:#a1a1a6;will-change:opacity}
.wsf-cta{margin-top:clamp(18px,4cqh,40px);display:flex;gap:12px;flex-wrap:wrap;justify-content:center;pointer-events:auto;cursor:auto}
.wsf-hud{position:absolute;left:0;right:0;bottom:clamp(14px,4cqh,36px);display:flex;flex-direction:column;align-items:center;gap:10px;pointer-events:none}
.wsf-pill{font-family:'Geist Mono',ui-monospace,monospace;font-size:clamp(10px,1cqw,11px);letter-spacing:.12em;text-transform:uppercase;color:#a1a1a6;
  padding:6px 12px;border:1px solid rgba(255,255,255,.1);border-radius:999px;background:rgba(10,10,11,.6);backdrop-filter:blur(6px);transition:color .2s,border-color .2s}
.wsf-root[data-holding="true"] .wsf-pill{color:#ededef;border-color:rgba(122,162,255,.5)}
.wsf-readout{display:flex;align-items:center;gap:10px;font-family:'Geist Mono',ui-monospace,monospace;font-size:clamp(10px,1cqw,11px);letter-spacing:.1em;text-transform:uppercase;color:#7c7c83}
.wsf-readout b{text-transform:none;font-weight:500;color:#ededef;font-variant-numeric:tabular-nums;min-width:4.5ch;text-align:right}
.wsf-meter{width:clamp(80px,14cqw,160px);height:2px;background:rgba(255,255,255,.08);border-radius:2px;overflow:hidden}
.wsf-meter i{display:block;height:100%;width:100%;transform-origin:left;transform:scaleX(0);background:linear-gradient(90deg,#7aa2ff,#fff 70%,#ff8cc6)}
@container (max-height:420px){.wsf-hud{display:none}}
`;

export default function WarpStarfield({
  eyebrow = 'Placement season · 2026',
  title = 'Every offer, tracked.',
  subtitle = 'Real interview experiences from your campus, organised by company and round, so you walk in knowing what comes next.',
  children,
  backgroundImageSrc,
  backgroundVideoSrc,
  showHud = true,
  interactive = true,
  autoplay = true,
  dim = false,
  starCount = 4000,
  cruiseSpeed = 1.6,
  warpSpeed = 40,
  rampUpSeconds = 1.5,
  rampDownSeconds = 2.1,
  exposure = 0.085,
  barrel = 0.06,
  className = '',
}: WarpStarfieldProps) {
  const rootRef = useRef<HTMLDivElement>(null);
  const stageRef = useRef<HTMLDivElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const bloomRef = useRef<HTMLDivElement>(null);
  const titleRef = useRef<HTMLHeadingElement>(null);
  const ghostRef = useRef<HTMLDivElement>(null);
  const subRef = useRef<HTMLParagraphElement>(null);
  const velRef = useRef<HTMLElement>(null);
  const meterRef = useRef<HTMLElement>(null);
  const pillRef = useRef<HTMLSpanElement>(null);

  useEffect(() => {
    const root = rootRef.current!;
    const canvas = canvasRef.current!;
    const glState = initGL(canvas, starCount);
    const motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
    let reduced = motionQuery.matches;
    const onMotion = () => { reduced = motionQuery.matches; };
    motionQuery.addEventListener('change', onMotion);

    // --- sizing ---
    let width = 1, height = 1, dpr = 1;
    const resize = () => {
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = Math.max(1, Math.round(root.clientWidth * dpr));
      height = Math.max(1, Math.round(root.clientHeight * dpr));
      canvas.width = width;
      canvas.height = height;
    };
    resize();
    const ro = new ResizeObserver(resize);
    ro.observe(root);

    // --- input ---
    let userHold = false;
    let lastInput = -Infinity;
    const pointer = { x: 0, y: 0 };
    const setHint = (held: boolean) => {
      root.dataset.holding = String(held);
      if (pillRef.current) pillRef.current.textContent = held ? 'Engaged · release to drop' : 'Hold to jump';
    };
    const isFromCta = (t: EventTarget | null) => t instanceof Element && !!t.closest('.wsf-cta');

    const onDown = (e: PointerEvent) => {
      lastInput = performance.now();
      if (!interactive || isFromCta(e.target) || e.button > 0) return;
      try { root.setPointerCapture(e.pointerId); } catch { /* pointer already gone */ }
      userHold = true;
      setHint(true);
    };
    const onUp = () => {
      lastInput = performance.now();
      if (!userHold) return;
      userHold = false;
      setHint(false);
    };
    const onMove = (e: PointerEvent) => {
      lastInput = performance.now();
      const r = root.getBoundingClientRect();
      pointer.x = ((e.clientX - r.left) / r.width) * 2 - 1;
      pointer.y = -(((e.clientY - r.top) / r.height) * 2 - 1);
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (!interactive || e.target !== root || (e.key !== ' ' && e.key !== 'Enter')) return;
      e.preventDefault();
      lastInput = performance.now();
      if (!e.repeat) { userHold = true; setHint(true); }
    };
    const onKeyUp = (e: KeyboardEvent) => {
      if (e.key === ' ' || e.key === 'Enter') onUp();
    };
    const onContext = (e: Event) => { if (interactive) e.preventDefault(); };

    root.addEventListener('pointerdown', onDown);
    root.addEventListener('pointerup', onUp);
    root.addEventListener('pointercancel', onUp);
    root.addEventListener('lostpointercapture', onUp);
    root.addEventListener('pointermove', onMove);
    root.addEventListener('keydown', onKeyDown);
    root.addEventListener('keyup', onKeyUp);
    root.addEventListener('contextmenu', onContext);

    // --- loop ---
    const start = performance.now();
    let nextAuto = start + 1200;
    let autoUntil = 0;
    let progress = 0, warp = 0, travel = 0;
    const vp = { x: 0, y: 0 };
    let last = start;
    let raf = 0;

    const frame = (now: number) => {
      raf = requestAnimationFrame(frame);
      const dt = Math.min((now - last) / 1000, 0.05);
      last = now;

      // Idle demo: after 4s without input, jump for 2.6s every 7s.
      const canAuto = autoplay && interactive && !reduced;
      if (userHold) autoUntil = 0;
      else if (canAuto && now - lastInput > 4000 && now >= nextAuto) {
        autoUntil = now + 2600;
        nextAuto = now + 7000;
      } else if (now - lastInput <= 4000) {
        autoUntil = 0;
        nextAuto = Math.max(nextAuto, now + 4000);
      }
      const engaged = userHold || now < autoUntil;

      progress = engaged ? Math.min(1, progress + dt / rampUpSeconds) : Math.max(0, progress - dt / rampDownSeconds);
      warp += (easeInOutCubic(progress) - warp) * (1 - Math.exp(-dt * 10));

      const cruise = reduced ? cruiseSpeed * 0.35 : cruiseSpeed;
      const velocity = cruise + warp * warp * warpSpeed;
      travel += velocity * dt;

      const ease = 1 - Math.exp(-dt * 3);
      vp.x += (pointer.x * 0.2 - vp.x) * ease; // ±10% of the width
      vp.y += (pointer.y * 0.2 - vp.y) * ease;

      if (glState) {
        const { gl, uni } = glState;
        gl.viewport(0, 0, width, height);
        gl.clearColor(0, 0, 0, 0);
        gl.clear(gl.COLOR_BUFFER_BIT);
        gl.uniform2f(uni.res, width, height);
        gl.uniform2f(uni.vp, vp.x, vp.y);
        gl.uniform1f(uni.travel, travel);
        gl.uniform1f(uni.stretch, velocity * exposure);
        gl.uniform1f(uni.focal, BASE_FOCAL * (1 - 0.3 * warp));
        gl.uniform1f(uni.barrel, barrel + warp * 0.22);
        gl.uniform1f(uni.dpr, dpr);
        gl.uniform1f(uni.warp, warp);
        gl.drawArraysInstanced(gl.TRIANGLE_STRIP, 0, 4, glState.starCount);
      }

      // DOM effects
      const shake = warp > 0.75 ? ((warp - 0.75) / 0.25) * 2.2 : 0;
      if (stageRef.current) {
        stageRef.current.style.transform = shake
          ? `translate3d(${(Math.random() - 0.5) * shake}px,${(Math.random() - 0.5) * shake}px,0)`
          : '';
      }
      if (bloomRef.current) {
        const bx = (vp.x * 0.5) * root.clientWidth;
        const by = (-vp.y * 0.5) * root.clientHeight;
        bloomRef.current.style.transform = `translate3d(${bx}px,${by}px,0) scale(${0.6 + warp * 1.6})`;
        bloomRef.current.style.opacity = String(0.1 + warp * 0.8);
      }
      if (titleRef.current) {
        titleRef.current.style.transform = `scale(${1 + warp * 0.06})`;
        titleRef.current.style.filter = warp > 0.01 ? `blur(${warp * 1.6}px)` : '';
      }
      if (ghostRef.current) {
        ghostRef.current.style.transform = `scale(${1 + warp * 0.4})`;
        ghostRef.current.style.filter = `blur(${2 + warp * 10}px)`;
        ghostRef.current.style.opacity = String(warp * 0.45);
      }
      if (subRef.current) subRef.current.style.opacity = String(1 - warp * 0.9);
      if (velRef.current) velRef.current.textContent = `${(0.08 + warp * 0.91).toFixed(2)}c`;
      if (meterRef.current) meterRef.current.style.transform = `scaleX(${warp})`;
    };
    raf = requestAnimationFrame(frame);

    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
      motionQuery.removeEventListener('change', onMotion);
      root.removeEventListener('pointerdown', onDown);
      root.removeEventListener('pointerup', onUp);
      root.removeEventListener('pointercancel', onUp);
      root.removeEventListener('lostpointercapture', onUp);
      root.removeEventListener('pointermove', onMove);
      root.removeEventListener('keydown', onKeyDown);
      root.removeEventListener('keyup', onKeyUp);
      root.removeEventListener('contextmenu', onContext);
      // Free GPU objects but keep the context: StrictMode remounts reuse this canvas.
      glState?.dispose();
    };
  }, [starCount, cruiseSpeed, warpSpeed, rampUpSeconds, rampDownSeconds, exposure, barrel, autoplay, interactive]);

  return (
    <div
      ref={rootRef}
      className={`wsf-root ${className}`}
      data-interactive={interactive}
      data-dim={dim}
      data-holding="false"
      tabIndex={interactive ? 0 : -1}
      role={interactive ? 'button' : undefined}
      aria-label={interactive ? 'Starfield. Press and hold Space or Enter to jump to warp.' : undefined}
      aria-hidden={interactive ? undefined : true}
    >
      <style>{CSS}</style>
      {backgroundVideoSrc ? (
        <video className="wsf-media" src={backgroundVideoSrc} autoPlay muted loop playsInline />
      ) : backgroundImageSrc ? (
        <img className="wsf-media" src={backgroundImageSrc} alt="" />
      ) : null}
      <div ref={stageRef} className="wsf-stage">
        <canvas ref={canvasRef} className="wsf-canvas" />
        <div ref={bloomRef} className="wsf-bloom" />
        <div className="wsf-vignette" />
        {(eyebrow || title || subtitle || children) && (
          <div className="wsf-content">
            {eyebrow && <div className="wsf-eyebrow">{eyebrow}</div>}
            {title && (
              <div className="wsf-title-wrap">
                <div ref={ghostRef} className="wsf-ghost" aria-hidden="true">{title}</div>
                <h1 ref={titleRef} className="wsf-title">{title}</h1>
              </div>
            )}
            {subtitle && <p ref={subRef} className="wsf-sub">{subtitle}</p>}
            {children && <div className="wsf-cta">{children}</div>}
          </div>
        )}
      </div>
      {showHud && interactive && (
        <div className="wsf-hud" aria-hidden="true">
          <span ref={pillRef} className="wsf-pill">Hold to jump</span>
          <div className="wsf-readout">
            <span>Velocity</span>
            <b ref={velRef}>0.08c</b>
            <span className="wsf-meter"><i ref={meterRef} /></span>
          </div>
        </div>
      )}
    </div>
  );
}
