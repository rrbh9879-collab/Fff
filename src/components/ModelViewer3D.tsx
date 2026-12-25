import React, { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { MEDIA } from '../game/assets';

type ModelId = 'akr' | 'awm' | 'karambit' | 'case';

interface SkinPreset {
  id: string;
  label: string;
  primary: number;
  secondary: number;
  accent: number;
  metalness: number;
}

const SKIN_PRESETS: SkinPreset[] = [
  { id: 'gold', label: 'Gold / Carbon', primary: 0x1e242e, secondary: 0x384152, accent: 0xf5a623, metalness: 0.85 },
  { id: 'dragon', label: 'Crimson / Fury', primary: 0x1b1518, secondary: 0x7f1d1d, accent: 0xef4444, metalness: 0.7 },
  { id: 'rival', label: 'Cobalt / Steel', primary: 0x18212f, secondary: 0x1d4ed8, accent: 0x60a5fa, metalness: 0.82 },
  { id: 'fable', label: 'Emerald / Brass', primary: 0x16241f, secondary: 0x065f46, accent: 0xfbbf24, metalness: 0.88 },
];

const MODEL_TABS: { id: ModelId; label: string }[] = [
  { id: 'akr', label: 'AKR-12' },
  { id: 'awm', label: 'AWM' },
  { id: 'karambit', label: 'Karambit' },
  { id: 'case', label: 'Origin Case' },
];

function makeBrushedTexture(hex: number, maxAniso: number): THREE.CanvasTexture {
  const c = document.createElement('canvas');
  c.width = 256;
  c.height = 256;
  const ctx = c.getContext('2d')!;
  const col = new THREE.Color(hex);
  ctx.fillStyle = `#${col.getHexString()}`;
  ctx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 600; i++) {
    ctx.fillStyle = i % 2 === 0 ? 'rgba(255,255,255,0.035)' : 'rgba(0,0,0,0.04)';
    ctx.fillRect(0, Math.random() * 256, 256, 1);
  }
  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.anisotropy = maxAniso;
  return tex;
}

function buildCompositeModel(id: ModelId, preset: SkinPreset, maxAniso: number): THREE.Group {
  const group = new THREE.Group();
  const primaryTex = makeBrushedTexture(preset.primary, maxAniso);
  const matPrimary = new THREE.MeshPhysicalMaterial({
    map: primaryTex,
    roughness: 0.42,
    metalness: preset.metalness * 0.65,
  });
  const matSecondary = new THREE.MeshPhysicalMaterial({
    color: preset.secondary,
    roughness: 0.28,
    metalness: preset.metalness,
    clearcoat: 0.35,
  });
  const matAccent = new THREE.MeshPhysicalMaterial({
    color: preset.accent,
    roughness: 0.18,
    metalness: 0.94,
  });
  const matDark = new THREE.MeshStandardMaterial({
    color: 0x11151c,
    roughness: 0.72,
    metalness: 0.2,
  });

  if (id === 'akr') {
    const receiver = new THREE.Mesh(new THREE.BoxGeometry(1.5, 0.26, 0.18), matPrimary);
    receiver.position.set(0, 0.48, 0);
    group.add(receiver);

    const cover = new THREE.Mesh(new THREE.BoxGeometry(1.1, 0.09, 0.19), matSecondary);
    cover.position.set(-0.08, 0.63, 0);
    group.add(cover);

    const barrel = new THREE.Mesh(new THREE.CylinderGeometry(0.032, 0.036, 1.45, 16), matDark);
    barrel.rotation.z = Math.PI / 2;
    barrel.position.set(1.38, 0.52, 0);
    group.add(barrel);

    const muzzle = new THREE.Mesh(new THREE.CylinderGeometry(0.048, 0.048, 0.18, 12), matAccent);
    muzzle.rotation.z = Math.PI / 2;
    muzzle.position.set(2.08, 0.52, 0);
    group.add(muzzle);

    const handguard = new THREE.Mesh(new THREE.BoxGeometry(0.85, 0.2, 0.19), matSecondary);
    handguard.position.set(1.02, 0.49, 0);
    group.add(handguard);

    const mag = new THREE.Mesh(new THREE.BoxGeometry(0.22, 0.68, 0.12), matAccent);
    mag.position.set(0.28, 0.12, 0);
    mag.rotation.z = 0.24;
    group.add(mag);

    const grip = new THREE.Mesh(new THREE.BoxGeometry(0.15, 0.42, 0.12), matDark);
    grip.position.set(-0.42, 0.2, 0);
    grip.rotation.z = -0.26;
    group.add(grip);

    const stock = new THREE.Mesh(new THREE.BoxGeometry(0.92, 0.24, 0.14), matPrimary);
    stock.position.set(-1.18, 0.42, 0);
    stock.rotation.z = -0.08;
    group.add(stock);

    const sight = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.14, 0.13), matAccent);
    sight.position.set(-0.1, 0.74, 0);
    group.add(sight);
  } else if (id === 'awm') {
    const body = new THREE.Mesh(new THREE.BoxGeometry(2.1, 0.22, 0.18), matSecondary);
    body.position.set(-0.1, 0.46, 0);
    group.add(body);

    const barrel = new THREE.Mesh(new THREE.CylinderGeometry(0.032, 0.044, 2.2, 16), matPrimary);
    barrel.rotation.z = Math.PI / 2;
    barrel.position.set(1.72, 0.52, 0);
    group.add(barrel);

    const suppressor = new THREE.Mesh(new THREE.CylinderGeometry(0.068, 0.068, 0.48, 16), matAccent);
    suppressor.rotation.z = Math.PI / 2;
    suppressor.position.set(2.68, 0.52, 0);
    group.add(suppressor);

    const scope = new THREE.Mesh(new THREE.CylinderGeometry(0.085, 0.075, 0.85, 18), matDark);
    scope.rotation.z = Math.PI / 2;
    scope.position.set(0.06, 0.78, 0);
    group.add(scope);

    const scopeRing1 = new THREE.Mesh(new THREE.CylinderGeometry(0.095, 0.095, 0.06, 16), matAccent);
    scopeRing1.rotation.z = Math.PI / 2;
    scopeRing1.position.set(-0.16, 0.78, 0);
    group.add(scopeRing1);

    const scopeRing2 = scopeRing1.clone();
    scopeRing2.position.set(0.28, 0.78, 0);
    group.add(scopeRing2);

    const stock = new THREE.Mesh(new THREE.BoxGeometry(0.95, 0.28, 0.15), matPrimary);
    stock.position.set(-1.35, 0.4, 0);
    group.add(stock);

    const bipodL = new THREE.Mesh(new THREE.CylinderGeometry(0.018, 0.018, 0.45, 8), matDark);
    bipodL.position.set(0.98, 0.2, 0.14);
    bipodL.rotation.x = 0.25;
    group.add(bipodL);
    const bipodR = bipodL.clone();
    bipodR.position.z = -0.14;
    bipodR.rotation.x = -0.25;
    group.add(bipodR);
  } else if (id === 'karambit') {
    const bladeShape = new THREE.Shape();
    bladeShape.moveTo(0, 0);
    bladeShape.quadraticCurveTo(0.55, 0.78, 1.35, 0.55);
    bladeShape.quadraticCurveTo(0.65, 0.28, 0.2, -0.22);
    bladeShape.closePath();

    const bladeGeo = new THREE.ExtrudeGeometry(bladeShape, {
      depth: 0.07,
      bevelEnabled: true,
      bevelSize: 0.025,
      bevelThickness: 0.025,
      bevelSegments: 3,
    });
    const blade = new THREE.Mesh(bladeGeo, matAccent);
    blade.position.set(0.1, 0.45, -0.035);
    group.add(blade);

    const handle = new THREE.Mesh(new THREE.BoxGeometry(0.92, 0.22, 0.14), matDark);
    handle.position.set(-0.34, 0.34, 0);
    handle.rotation.z = 0.26;
    group.add(handle);

    const trim = new THREE.Mesh(new THREE.BoxGeometry(0.55, 0.12, 0.15), matSecondary);
    trim.position.set(-0.32, 0.36, 0);
    trim.rotation.z = 0.26;
    group.add(trim);

    const ring = new THREE.Mesh(new THREE.TorusGeometry(0.22, 0.055, 16, 32), matAccent);
    ring.position.set(-0.92, 0.18, 0);
    group.add(ring);
  } else {
    const base = new THREE.Mesh(new THREE.BoxGeometry(2.0, 0.75, 1.3), matPrimary);
    base.position.y = 0.375;
    group.add(base);

    const lid = new THREE.Mesh(new THREE.BoxGeometry(2.02, 0.34, 1.32), matSecondary);
    lid.position.set(0, 0.96, -0.06);
    lid.rotation.x = -0.18;
    group.add(lid);

    const glow = new THREE.Mesh(
      new THREE.BoxGeometry(1.75, 0.08, 1.05),
      new THREE.MeshBasicMaterial({ color: preset.accent })
    );
    glow.position.y = 0.77;
    group.add(glow);

    for (const sx of [-0.65, 0.65]) {
      const latch = new THREE.Mesh(new THREE.BoxGeometry(0.18, 0.32, 0.12), matAccent);
      latch.position.set(sx, 0.74, 0.67);
      group.add(latch);
    }

    const handle = new THREE.Mesh(new THREE.BoxGeometry(0.6, 0.08, 0.14), matAccent);
    handle.position.set(0, 0.42, 0.72);
    group.add(handle);
  }

  group.traverse((obj) => {
    if (obj instanceof THREE.Mesh) {
      obj.castShadow = true;
      obj.receiveShadow = true;
    }
  });
  return group;
}

export const ModelViewer3D: React.FC = () => {
  const mountRef = useRef<HTMLDivElement>(null);
  const [modelId, setModelId] = useState<ModelId>('akr');
  const [skinId, setSkinId] = useState<string>(SKIN_PRESETS[0].id);
  const [operatorSide, setOperatorSide] = useState<'CT' | 'T'>('CT');

  const sceneRef = useRef<{
    scene: THREE.Scene;
    model: THREE.Group | null;
    maxAniso: number;
    requestRender: () => void;
  } | null>(null);

  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    const isSoftwareGl = (() => {
      const gl = document.createElement('canvas').getContext('webgl2');
      if (!gl) return true;
      const ext = gl.getExtension('WEBGL_debug_renderer_info');
      const param = ext ? ext.UNMASKED_RENDERER_WEBGL : gl.RENDERER;
      const gpu = String(gl.getParameter(param));
      gl.getExtension('WEBGL_lose_context')?.loseContext();
      return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
    })();

    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0x0c1118);
    scene.fog = new THREE.Fog(0x0c1118, 9, 20);

    const camera = new THREE.PerspectiveCamera(40, container.clientWidth / container.clientHeight, 0.1, 50);
    camera.position.set(2.8, 1.85, 3.8);

    const renderer = new THREE.WebGLRenderer({ antialias: !isSoftwareGl, powerPreference: 'high-performance' });
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.15;
    renderer.setPixelRatio(isSoftwareGl ? 1 : Math.min(window.devicePixelRatio, 2));
    renderer.shadowMap.enabled = !isSoftwareGl;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.setSize(container.clientWidth, container.clientHeight);
    container.appendChild(renderer.domElement);

    const pmrem = new THREE.PMREMGenerator(renderer);
    scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
    pmrem.dispose();

    const hemi = new THREE.HemisphereLight(0xdce8ff, 0x1f1914, 0.65);
    scene.add(hemi);

    const key = new THREE.DirectionalLight(0xffe6c2, 2.2);
    key.position.set(4, 6, 4);
    key.castShadow = !isSoftwareGl;
    key.shadow.mapSize.set(1024, 1024);
    key.shadow.bias = -0.0005;
    scene.add(key);

    const rim = new THREE.DirectionalLight(0x6fa8ff, 1.1);
    rim.position.set(-4, 3, -4);
    scene.add(rim);

    // Pedestal turntable
    const floor = new THREE.Mesh(
      new THREE.CylinderGeometry(2.8, 3.0, 0.16, 48),
      new THREE.MeshStandardMaterial({ color: 0x151c27, roughness: 0.48, metalness: 0.45 })
    );
    floor.position.y = -0.08;
    floor.receiveShadow = true;
    scene.add(floor);

    const ring = new THREE.Mesh(
      new THREE.TorusGeometry(2.35, 0.018, 12, 64),
      new THREE.MeshStandardMaterial({ color: 0xf5a623, roughness: 0.25, metalness: 0.9 })
    );
    ring.rotation.x = Math.PI / 2;
    ring.position.y = 0.01;
    scene.add(ring);

    const controls = new OrbitControls(camera, renderer.domElement);
    controls.target.set(0, 0.45, 0);
    controls.enableDamping = !isSoftwareGl;
    controls.minDistance = 1.8;
    controls.maxDistance = 8.5;
    controls.maxPolarAngle = Math.PI * 0.48;
    controls.update();

    let frameId = 0;
    let renderBusy = false;
    let renderDirty = false;
    function afterDraw(cb: () => void) {
      const gl = renderer.getContext() as WebGL2RenderingContext;
      const sync = gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE, 0);
      gl.flush();
      const poll = () => {
        const s = sync && gl.getSyncParameter(sync, gl.SYNC_STATUS);
        if (s === gl.UNSIGNALED) frameId = window.setTimeout(poll, 5);
        else {
          if (sync) gl.deleteSync(sync);
          frameId = window.setTimeout(cb, 80);
        }
      };
      frameId = window.setTimeout(poll, 5);
    }

    function requestRender() {
      if (renderBusy) {
        renderDirty = true;
        return;
      }
      renderBusy = true;
      frameId = requestAnimationFrame(() => {
        renderDirty = false;
        controls.update();
        renderer.render(scene, camera);
        const done = () => {
          renderBusy = false;
          if (renderDirty) requestRender();
        };
        if (isSoftwareGl) afterDraw(done);
        else done();
      });
    }

    controls.addEventListener('change', requestRender);

    const maxAniso = renderer.capabilities.getMaxAnisotropy();
    const initialModel = buildCompositeModel('akr', SKIN_PRESETS[0], maxAniso);
    scene.add(initialModel);
    sceneRef.current = { scene, model: initialModel, maxAniso, requestRender };
    requestRender();

    const onResize = () => {
      if (!container) return;
      camera.aspect = container.clientWidth / container.clientHeight;
      camera.updateProjectionMatrix();
      renderer.setSize(container.clientWidth, container.clientHeight);
      requestRender();
    };
    window.addEventListener('resize', onResize);

    return () => {
      window.removeEventListener('resize', onResize);
      cancelAnimationFrame(frameId);
      window.clearTimeout(frameId);
      controls.dispose();
      renderer.dispose();
      if (container.contains(renderer.domElement)) container.removeChild(renderer.domElement);
      sceneRef.current = null;
    };
  }, []);

  useEffect(() => {
    const ctx = sceneRef.current;
    if (!ctx) return;
    if (ctx.model) {
      ctx.scene.remove(ctx.model);
      ctx.model.traverse((obj) => {
        if (obj instanceof THREE.Mesh) {
          obj.geometry.dispose();
          if (Array.isArray(obj.material)) obj.material.forEach((m) => m.dispose());
          else obj.material.dispose();
        }
      });
    }
    const preset = SKIN_PRESETS.find((p) => p.id === skinId) ?? SKIN_PRESETS[0];
    const next = buildCompositeModel(modelId, preset, ctx.maxAniso);
    ctx.scene.add(next);
    ctx.model = next;
    ctx.requestRender();
  }, [modelId, skinId]);

  return (
    <div className="space-y-8">
      {/* Interactive 3D Weapon / Case Inspector */}
      <div className="rounded-2xl border border-[#253042] bg-[#0C1118] overflow-hidden">
        <div className="relative h-[400px] sm:h-[460px] w-full">
          <div ref={mountRef} className="w-full h-full" />
          <div className="pointer-events-none absolute top-4 left-4">
            <p className="text-xs text-[#94A3B8]">Интерактивный 3D-осмотр · вращай мышью</p>
            <p className="text-xl font-bold text-[#F1F5F9]" style={{ fontFamily: 'var(--font-display)' }}>
              {MODEL_TABS.find((t) => t.id === modelId)?.label}
            </p>
          </div>
        </div>

        {/* Bottom Dock */}
        <div className="border-t border-[#253042] bg-[#111722] px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-1 overflow-x-auto">
            {MODEL_TABS.map((t) => (
              <button
                key={t.id}
                onClick={() => setModelId(t.id)}
                className={`px-3.5 py-2 rounded-md text-xs font-semibold transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  modelId === t.id
                    ? 'bg-[#F5A623] text-[#0C1016]'
                    : 'bg-[#0C1016] text-[#94A3B8] hover:text-[#F1F5F9]'
                }`}
              >
                {t.label}
              </button>
            ))}
          </div>
          <div className="flex items-center gap-2">
            {SKIN_PRESETS.map((p) => (
              <button
                key={p.id}
                onClick={() => setSkinId(p.id)}
                title={p.label}
                className={`w-7 h-7 rounded-md border-2 cursor-pointer transition-transform ${
                  skinId === p.id ? 'border-white scale-110' : 'border-[#253042]'
                }`}
                style={{ backgroundColor: `#${p.accent.toString(16).padStart(6, '0')}` }}
              />
            ))}
          </div>
        </div>
      </div>

      {/* Photorealistic Character & Weapons Gallery */}
      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 rounded-2xl border border-[#253042] bg-[#111722] overflow-hidden flex flex-col">
          <div className="flex items-center justify-between p-4 border-b border-[#253042]">
            <h3 className="text-base font-semibold text-[#F1F5F9]">Модели персонажей</h3>
            <div className="flex items-center gap-1 p-0.5 rounded-lg bg-[#0C1016] border border-[#253042]">
              {(['CT', 'T'] as const).map((side) => (
                <button
                  key={side}
                  onClick={() => setOperatorSide(side)}
                  className={`px-3 py-1 rounded text-xs font-semibold cursor-pointer ${
                    operatorSide === side
                      ? side === 'CT'
                        ? 'bg-[#3B82F6] text-white'
                        : 'bg-[#F5A623] text-[#0C1016]'
                      : 'text-[#94A3B8]'
                  }`}
                >
                  {side === 'CT' ? 'Спецназ' : 'Террористы'}
                </button>
              ))}
            </div>
          </div>
          <div className="relative h-[420px] bg-[#0B0F16]">
            <img
              src={operatorSide === 'CT' ? MEDIA.operatorCT : MEDIA.operatorT}
              alt={operatorSide === 'CT' ? 'Модель спецназовца' : 'Модель террориста'}
              referrerPolicy="no-referrer"
              className="w-full h-full object-cover object-top"
            />
          </div>
        </div>

        <div className="lg:col-span-7 flex flex-col gap-6">
          <div className="rounded-2xl border border-[#253042] bg-[#111722] overflow-hidden">
            <img
              src={MEDIA.weaponsPack}
              alt="Фотореалистичные модели оружия"
              referrerPolicy="no-referrer"
              className="w-full h-64 object-cover"
            />
            <div className="p-4">
              <h3 className="text-base font-semibold text-[#F1F5F9]">Арсенал оружия (фото-рендеры)</h3>
              <p className="text-sm text-[#94A3B8] mt-1">
                AKR-12, M4, AWM, Desert Eagle и золотой Karambit — совмещены с интерактивной 3D-сценой выше.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {[
              { title: 'Origin Case', img: MEDIA.caseOrigin },
              { title: 'Furious Case', img: MEDIA.caseFurious },
              { title: 'Rival Case', img: MEDIA.caseRival },
              { title: 'Fable Case', img: MEDIA.caseFable },
            ].map((c) => (
              <div key={c.title} className="rounded-xl border border-[#253042] bg-[#111722] overflow-hidden">
                <img src={c.img} alt={c.title} className="w-full aspect-square object-cover" />
                <p className="text-xs font-semibold text-[#F1F5F9] p-2.5 truncate">{c.title}</p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
