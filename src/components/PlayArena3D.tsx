import React, { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { ArrowLeft, Crosshair, RotateCw } from 'lucide-react';
import { GameModeDef, MapDef } from '../game/maps';
import { AppSettings } from '../game/store';
import { playGunshot, playHit, playReload } from '../game/sound';

interface PlayArena3DProps {
  map: MapDef;
  mode: GameModeDef;
  settings: AppSettings;
  onExit: (stats: { kills: number; headshots: number; goldEarned: number }) => void;
}

interface WeaponSpec {
  id: 'akr' | 'awm' | 'deagle' | 'karambit';
  name: string;
  magSize: number;
  damage: number;
  fireRateMs: number;
  reloadMs: number;
  sound: 'rifle' | 'sniper' | 'pistol' | 'knife';
  color: number;
  accent: number;
}

const WEAPONS: WeaponSpec[] = [
  { id: 'akr', name: 'AKR-12', magSize: 30, damage: 34, fireRateMs: 115, reloadMs: 1300, sound: 'rifle', color: 0x222933, accent: 0xf5a623 },
  { id: 'awm', name: 'AWM Sport', magSize: 5, damage: 110, fireRateMs: 950, reloadMs: 1700, sound: 'sniper', color: 0x991b1b, accent: 0xf8fafc },
  { id: 'deagle', name: 'Desert Eagle', magSize: 7, damage: 55, fireRateMs: 280, reloadMs: 1100, sound: 'pistol', color: 0x64748b, accent: 0xf5a623 },
  { id: 'karambit', name: 'Karambit Gold', magSize: 999, damage: 85, fireRateMs: 420, reloadMs: 0, sound: 'knife', color: 0xfbbf24, accent: 0x92400e },
];

function makeTileTexture(baseHex: string, gridColor: string, maxAniso: number): THREE.CanvasTexture {
  const c = document.createElement('canvas');
  c.width = 256;
  c.height = 256;
  const ctx = c.getContext('2d')!;
  ctx.fillStyle = baseHex;
  ctx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 1200; i++) {
    ctx.fillStyle = i % 2 === 0 ? 'rgba(255,255,255,0.045)' : 'rgba(0,0,0,0.05)';
    ctx.fillRect(Math.random() * 256, Math.random() * 256, 3, 3);
  }
  ctx.strokeStyle = gridColor;
  ctx.lineWidth = 2;
  for (let p = 0; p <= 256; p += 64) {
    ctx.beginPath();
    ctx.moveTo(p, 0);
    ctx.lineTo(p, 256);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(0, p);
    ctx.lineTo(256, p);
    ctx.stroke();
  }
  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.anisotropy = maxAniso;
  return tex;
}

function buildBotMesh(id: number): {
  group: THREE.Group;
  bodyMesh: THREE.Mesh;
  headMesh: THREE.Mesh;
} {
  const group = new THREE.Group();
  const suitMat = new THREE.MeshStandardMaterial({ color: id % 2 === 0 ? 0x3b4d3b : 0x26354a, roughness: 0.72 });
  const vestMat = new THREE.MeshStandardMaterial({ color: 0x1d232b, roughness: 0.55, metalness: 0.25 });
  const skinMat = new THREE.MeshStandardMaterial({ color: 0xc99c7b, roughness: 0.65 });
  const helmetMat = new THREE.MeshStandardMaterial({ color: 0x191f28, roughness: 0.4, metalness: 0.35 });
  const visorMat = new THREE.MeshStandardMaterial({ color: 0xf5a623, roughness: 0.2, metalness: 0.85 });

  // Legs
  for (const sx of [-0.14, 0.14]) {
    const leg = new THREE.Mesh(new THREE.BoxGeometry(0.18, 0.78, 0.18), suitMat);
    leg.position.set(sx, 0.39, 0);
    leg.castShadow = true;
    group.add(leg);
  }
  // Torso (hit target)
  const bodyMesh = new THREE.Mesh(new THREE.BoxGeometry(0.52, 0.72, 0.28), vestMat);
  bodyMesh.position.set(0, 1.12, 0);
  bodyMesh.castShadow = true;
  bodyMesh.userData = { botId: id, isHead: false };
  group.add(bodyMesh);

  // Arms
  for (const sx of [-0.34, 0.34]) {
    const arm = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.62, 0.16), suitMat);
    arm.position.set(sx, 1.1, 0);
    arm.castShadow = true;
    group.add(arm);
  }

  // Head + Helmet (headshot target)
  const headMesh = new THREE.Mesh(new THREE.SphereGeometry(0.18, 16, 14), skinMat);
  headMesh.position.set(0, 1.66, 0);
  headMesh.castShadow = true;
  headMesh.userData = { botId: id, isHead: true };
  group.add(headMesh);

  const helmet = new THREE.Mesh(new THREE.SphereGeometry(0.2, 16, 12, 0, Math.PI * 2, 0, Math.PI * 0.55), helmetMat);
  helmet.position.set(0, 1.69, 0);
  group.add(helmet);

  const visor = new THREE.Mesh(new THREE.BoxGeometry(0.26, 0.08, 0.08), visorMat);
  visor.position.set(0, 1.68, 0.16);
  group.add(visor);

  // Rifle held
  const gun = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.11, 0.68), helmetMat);
  gun.position.set(0.32, 1.14, 0.28);
  group.add(gun);

  return { group, bodyMesh, headMesh };
}

function buildViewWeapon(spec: WeaponSpec): THREE.Group {
  const g = new THREE.Group();
  const main = new THREE.MeshStandardMaterial({ color: spec.color, roughness: 0.38, metalness: 0.65 });
  const accent = new THREE.MeshStandardMaterial({ color: spec.accent, roughness: 0.22, metalness: 0.9 });

  if (spec.id === 'karambit') {
    const blade = new THREE.Mesh(new THREE.TorusGeometry(0.12, 0.025, 10, 20, Math.PI * 1.1), main);
    blade.position.set(0, 0.04, -0.2);
    g.add(blade);
    const grip = new THREE.Mesh(new THREE.BoxGeometry(0.05, 0.06, 0.2), accent);
    grip.position.set(0, -0.02, -0.05);
    g.add(grip);
  } else if (spec.id === 'deagle') {
    g.add(new THREE.Mesh(new THREE.BoxGeometry(0.07, 0.09, 0.32), main));
    const slide = new THREE.Mesh(new THREE.BoxGeometry(0.075, 0.04, 0.33), accent);
    slide.position.set(0, 0.035, 0);
    g.add(slide);
  } else {
    const body = new THREE.Mesh(new THREE.BoxGeometry(0.07, 0.1, 0.65), main);
    body.position.set(0, 0, -0.1);
    g.add(body);
    const barrel = new THREE.Mesh(
      new THREE.CylinderGeometry(0.015, 0.015, spec.id === 'awm' ? 0.62 : 0.42, 10),
      accent
    );
    barrel.rotation.x = Math.PI / 2;
    barrel.position.set(0, 0.02, spec.id === 'awm' ? -0.68 : -0.58);
    g.add(barrel);
    if (spec.id === 'awm') {
      const scope = new THREE.Mesh(new THREE.CylinderGeometry(0.032, 0.032, 0.28, 12), accent);
      scope.rotation.x = Math.PI / 2;
      scope.position.set(0, 0.09, -0.05);
      g.add(scope);
    }
  }
  return g;
}

const _raycaster = new THREE.Raycaster();
const _center = new THREE.Vector2(0, 0);
const _forward = new THREE.Vector3();
const _right = new THREE.Vector3();
const _move = new THREE.Vector3();
const _up = new THREE.Vector3(0, 1, 0);

export const PlayArena3D: React.FC<PlayArena3DProps> = ({ map, mode, settings, onExit }) => {
  const mountRef = useRef<HTMLDivElement>(null);
  const [locked, setLocked] = useState(false);
  const [weaponIdx, setWeaponIdx] = useState(0);
  const [ammo, setAmmo] = useState(WEAPONS[0].magSize);
  const [reloading, setReloading] = useState(false);
  const [hp, setHp] = useState(100);
  const [kills, setKills] = useState(0);
  const [headshots, setHeadshots] = useState(0);
  const [timeLeft, setTimeLeft] = useState(mode.durationSec);
  const [hitMarker, setHitMarker] = useState<'none' | 'hit' | 'head'>('none');
  const [feed, setFeed] = useState<string[]>([]);
  const [finished, setFinished] = useState(false);

  const stateRef = useRef({
    weaponIdx: 0,
    ammo: WEAPONS[0].magSize,
    reloading: false,
    lastFire: 0,
    kills: 0,
    headshots: 0,
    finished: false,
    settings,
  });

  useEffect(() => {
    stateRef.current.settings = settings;
  }, [settings]);

  const controlsRef = useRef<{
    selectWeapon: (idx: number) => void;
    shoot: () => void;
    reload: () => void;
  } | null>(null);

  useEffect(() => {
    if (finished) return;
    const id = window.setInterval(() => {
      setTimeLeft((t) => {
        if (t <= 1) {
          stateRef.current.finished = true;
          setFinished(true);
          return 0;
        }
        return t - 1;
      });
    }, 1000);
    return () => window.clearInterval(id);
  }, [finished]);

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
    scene.background = new THREE.Color(map.skyColor);
    scene.fog = new THREE.Fog(map.fogColor, 18, 62);

    const camera = new THREE.PerspectiveCamera(
      settings.fov,
      container.clientWidth / container.clientHeight,
      0.1,
      100
    );
    camera.rotation.order = 'YXZ';
    camera.position.set(0, 1.65, 14);

    const renderer = new THREE.WebGLRenderer({ antialias: !isSoftwareGl, powerPreference: 'high-performance' });
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.05;
    renderer.setPixelRatio(isSoftwareGl ? 1 : Math.min(window.devicePixelRatio, 2));
    renderer.shadowMap.enabled = !isSoftwareGl && settings.shadows;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.setSize(container.clientWidth, container.clientHeight);
    container.appendChild(renderer.domElement);

    const pmrem = new THREE.PMREMGenerator(renderer);
    scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
    pmrem.dispose();

    const hemi = new THREE.HemisphereLight(0xf6f9ff, 0x6b533b, 0.8);
    scene.add(hemi);

    const sun = new THREE.DirectionalLight(0xfff1d6, 2.0);
    sun.position.set(22, 32, 16);
    sun.castShadow = !isSoftwareGl && settings.shadows;
    sun.shadow.mapSize.set(1024, 1024);
    sun.shadow.camera.left = -28;
    sun.shadow.camera.right = 28;
    sun.shadow.camera.top = 28;
    sun.shadow.camera.bottom = -28;
    sun.shadow.bias = -0.0005;
    scene.add(sun);

    const maxAniso = renderer.capabilities.getMaxAnisotropy();
    const floorTex = makeTileTexture(map.groundColor, 'rgba(0,0,0,0.12)', maxAniso);
    floorTex.repeat.set(12, 12);
    const floor = new THREE.Mesh(
      new THREE.PlaneGeometry(80, 80),
      new THREE.MeshStandardMaterial({ map: floorTex, roughness: 0.9 })
    );
    floor.rotation.x = -Math.PI / 2;
    floor.receiveShadow = true;
    scene.add(floor);

    const wallTex = makeTileTexture(map.wallColor, 'rgba(0,0,0,0.14)', maxAniso);
    wallTex.repeat.set(4, 1);
    const wallMat = new THREE.MeshStandardMaterial({ map: wallTex, roughness: 0.86 });
    const crateTex = makeTileTexture(map.accentColor, 'rgba(0,0,0,0.28)', maxAniso);
    const crateMat = new THREE.MeshStandardMaterial({ map: crateTex, roughness: 0.78 });

    const obstacles: THREE.Box3[] = [];
    const addBox = (x: number, y: number, z: number, w: number, h: number, d: number, isCrate = false) => {
      const m = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), isCrate ? crateMat : wallMat);
      m.position.set(x, y, z);
      m.castShadow = true;
      m.receiveShadow = true;
      scene.add(m);
      obstacles.push(new THREE.Box3().setFromObject(m));
    };

    // Perimeter courtyard walls
    addBox(0, 3, -24, 52, 6, 1.5);
    addBox(0, 3, 24, 52, 6, 1.5);
    addBox(-25, 3, 0, 1.5, 6, 48);
    addBox(25, 3, 0, 1.5, 6, 48);

    // Tactical Sandstone-inspired arch & cover crates
    addBox(-7, 2.5, -2, 6, 5, 1.6);
    addBox(7, 2.5, -2, 6, 5, 1.6);
    addBox(0, 5.2, -2, 8.2, 1.6, 1.6); // Arch lintel
    addBox(-11, 0.9, 9, 2.4, 1.8, 2.4, true);
    addBox(-11, 2.5, 9, 1.8, 1.4, 1.8, true);
    addBox(10, 0.9, 7, 2.4, 1.8, 2.4, true);
    addBox(0, 0.9, -12, 3.2, 1.8, 2.2, true);
    addBox(-12, 0.9, -11, 2.8, 1.8, 2.8, true);
    addBox(12, 0.9, -11, 2.8, 1.8, 2.8, true);

    // Bots
    const spawnPoints = [
      new THREE.Vector3(-12, 0, -17),
      new THREE.Vector3(0, 0, -17),
      new THREE.Vector3(12, 0, -17),
      new THREE.Vector3(-16, 0, 2),
      new THREE.Vector3(16, 0, 2),
    ];
    const botCount = mode.id === 'duel' ? 1 : 5;
    const bots = Array.from({ length: botCount }).map((_, i) => {
      const built = buildBotMesh(i);
      const sp = spawnPoints[i % spawnPoints.length];
      built.group.position.copy(sp);
      scene.add(built.group);
      return {
        id: i,
        ...built,
        hp: 100,
        dir: i % 2 === 0 ? 1 : -1,
        baseX: sp.x,
        speed: 1.8 + (i % 3) * 0.55,
      };
    });
    const hitTargets: THREE.Object3D[] = bots.flatMap((b) => [b.bodyMesh, b.headMesh]);

    // First-person weapon viewmodel attached to camera
    scene.add(camera);
    const weaponPivot = new THREE.Group();
    weaponPivot.position.set(0.32, -0.26, -0.45);
    camera.add(weaponPivot);
    let viewModel = buildViewWeapon(WEAPONS[0]);
    weaponPivot.add(viewModel);

    const flashLight = new THREE.PointLight(0xffb347, 0, 6);
    flashLight.position.set(0.28, -0.18, -1.0);
    camera.add(flashLight);

    let recoilOffset = 0;

    function selectWeapon(idx: number) {
      if (idx < 0 || idx >= WEAPONS.length) return;
      stateRef.current.weaponIdx = idx;
      stateRef.current.ammo = WEAPONS[idx].magSize;
      stateRef.current.reloading = false;
      setWeaponIdx(idx);
      setAmmo(WEAPONS[idx].magSize);
      setReloading(false);

      weaponPivot.remove(viewModel);
      viewModel = buildViewWeapon(WEAPONS[idx]);
      weaponPivot.add(viewModel);
    }

    function reload() {
      const w = WEAPONS[stateRef.current.weaponIdx];
      if (w.reloadMs === 0 || stateRef.current.reloading || stateRef.current.ammo === w.magSize) return;
      stateRef.current.reloading = true;
      setReloading(true);
      playReload();
      window.setTimeout(() => {
        if (stateRef.current.weaponIdx === WEAPONS.indexOf(w)) {
          stateRef.current.ammo = w.magSize;
          setAmmo(w.magSize);
        }
        stateRef.current.reloading = false;
        setReloading(false);
      }, w.reloadMs);
    }

    function shoot() {
      if (stateRef.current.finished) return;
      const w = WEAPONS[stateRef.current.weaponIdx];
      const now = performance.now();
      if (stateRef.current.reloading || now - stateRef.current.lastFire < w.fireRateMs) return;
      if (stateRef.current.ammo <= 0) {
        reload();
        return;
      }

      stateRef.current.lastFire = now;
      if (w.id !== 'karambit') {
        stateRef.current.ammo -= 1;
        setAmmo(stateRef.current.ammo);
      }
      playGunshot(w.sound);
      recoilOffset = w.id === 'awm' ? 0.16 : w.id === 'deagle' ? 0.11 : 0.065;
      flashLight.intensity = w.id === 'karambit' ? 0 : 3.5;

      _raycaster.setFromCamera(_center, camera);
      const maxDist = w.id === 'karambit' ? 3.8 : 65;
      const hits = _raycaster.intersectObjects(hitTargets, false);
      if (hits.length > 0 && hits[0].distance <= maxDist) {
        const { botId, isHead } = hits[0].object.userData as { botId: number; isHead: boolean };
        const bot = bots.find((b) => b.id === botId);
        if (bot) {
          const dmg = isHead ? Math.round(w.damage * 2.5) : w.damage;
          bot.hp -= dmg;
          playHit(isHead);
          setHitMarker(isHead ? 'head' : 'hit');
          window.setTimeout(() => setHitMarker('none'), 140);

          if (bot.hp <= 0) {
            stateRef.current.kills += 1;
            if (isHead) stateRef.current.headshots += 1;
            setKills(stateRef.current.kills);
            setHeadshots(stateRef.current.headshots);
            setFeed((prev) => [
              `${isHead ? 'HS · ' : ''}${w.name} → Bot_${botId + 1}`,
              ...prev.slice(0, 3),
            ]);

            // Respawn bot
            bot.hp = 100;
            const nextSp = spawnPoints[(botId + stateRef.current.kills) % spawnPoints.length];
            bot.baseX = nextSp.x;
            bot.group.position.copy(nextSp);

            if (mode.id === 'arms_race' && stateRef.current.kills % 2 === 0) {
              selectWeapon(Math.min(WEAPONS.length - 1, stateRef.current.weaponIdx + 1));
            }
            if (stateRef.current.kills >= mode.targetKills && mode.id !== 'training') {
              stateRef.current.finished = true;
              setFinished(true);
            }
          }
        }
      }
      if (stateRef.current.ammo === 0) reload();
    }

    controlsRef.current = { selectWeapon, shoot, reload };

    // Input handling
    const keys = new Set<string>();
    let yaw = 0;
    let pitch = 0;
    let velY = 0;
    let grounded = true;
    let dragging = false;
    let lastX = 0;
    let lastY = 0;

    const onKeyDown = (e: KeyboardEvent) => {
      keys.add(e.code);
      if (e.code === 'Digit1') selectWeapon(0);
      if (e.code === 'Digit2') selectWeapon(1);
      if (e.code === 'Digit3') selectWeapon(2);
      if (e.code === 'Digit4') selectWeapon(3);
      if (e.code === 'KeyR') reload();
      if (e.code === 'Space' && grounded) {
        velY = 6.2;
        grounded = false;
      }
    };
    const onKeyUp = (e: KeyboardEvent) => keys.delete(e.code);

    const onMouseMove = (e: MouseEvent) => {
      const sens = stateRef.current.settings.sensitivity * 0.0022;
      const inv = stateRef.current.settings.invertY ? -1 : 1;
      if (document.pointerLockElement === renderer.domElement) {
        yaw -= e.movementX * sens;
        pitch = Math.max(-1.25, Math.min(1.25, pitch - e.movementY * sens * inv));
      } else if (dragging) {
        const dx = e.clientX - lastX;
        const dy = e.clientY - lastY;
        lastX = e.clientX;
        lastY = e.clientY;
        yaw -= dx * sens * 1.4;
        pitch = Math.max(-1.25, Math.min(1.25, pitch - dy * sens * 1.4 * inv));
      }
    };
    const onMouseDown = (e: MouseEvent) => {
      if (e.button !== 0) return;
      if (document.pointerLockElement === renderer.domElement) {
        shoot();
      } else {
        dragging = true;
        lastX = e.clientX;
        lastY = e.clientY;
        renderer.domElement.requestPointerLock?.();
      }
    };
    const onMouseUp = () => {
      dragging = false;
    };
    const onLockChange = () => setLocked(document.pointerLockElement === renderer.domElement);

    window.addEventListener('keydown', onKeyDown);
    window.addEventListener('keyup', onKeyUp);
    window.addEventListener('mousemove', onMouseMove);
    renderer.domElement.addEventListener('mousedown', onMouseDown);
    window.addEventListener('mouseup', onMouseUp);
    document.addEventListener('pointerlockchange', onLockChange);

    const onResize = () => {
      if (!container) return;
      camera.aspect = container.clientWidth / container.clientHeight;
      camera.updateProjectionMatrix();
      renderer.setSize(container.clientWidth, container.clientHeight);
    };
    window.addEventListener('resize', onResize);

    const clock = new THREE.Clock();
    let frameId = 0;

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

    const tick = () => {
      const dt = Math.min(0.05, clock.getDelta());

      // Camera rotation
      camera.rotation.y = yaw;
      camera.rotation.x = pitch;

      // Player movement
      camera.getWorldDirection(_forward);
      _forward.y = 0;
      _forward.normalize();
      _right.crossVectors(_forward, _up).normalize();
      _move.set(0, 0, 0);
      if (keys.has('KeyW')) _move.add(_forward);
      if (keys.has('KeyS')) _move.sub(_forward);
      if (keys.has('KeyD')) _move.add(_right);
      if (keys.has('KeyA')) _move.sub(_right);
      if (_move.lengthSq() > 0) {
        _move.normalize().multiplyScalar(7.5 * dt);
        const nx = THREE.MathUtils.clamp(camera.position.x + _move.x, -23, 23);
        const nz = THREE.MathUtils.clamp(camera.position.z + _move.z, -22, 22);
        const hitX = obstacles.some((b) => nx > b.min.x - 0.5 && nx < b.max.x + 0.5 && camera.position.z > b.min.z - 0.5 && camera.position.z < b.max.z + 0.5 && b.min.y < 1.5);
        const hitZ = obstacles.some((b) => camera.position.x > b.min.x - 0.5 && camera.position.x < b.max.x + 0.5 && nz > b.min.z - 0.5 && nz < b.max.z + 0.5 && b.min.y < 1.5);
        if (!hitX) camera.position.x = nx;
        if (!hitZ) camera.position.z = nz;
      }

      // Gravity / Jump
      velY -= 16.5 * dt;
      camera.position.y += velY * dt;
      if (camera.position.y <= 1.65) {
        camera.position.y = 1.65;
        velY = 0;
        grounded = true;
      }

      // Recoil & muzzle decay
      recoilOffset = THREE.MathUtils.damp(recoilOffset, 0, 14, dt);
      weaponPivot.position.z = -0.45 + recoilOffset;
      weaponPivot.rotation.x = recoilOffset * 1.4;
      flashLight.intensity = THREE.MathUtils.damp(flashLight.intensity, 0, 26, dt);

      // Animate bots patrolling
      for (const b of bots) {
        b.group.position.x += b.dir * b.speed * dt;
        if (Math.abs(b.group.position.x - b.baseX) > 4.5) b.dir *= -1;
        b.group.lookAt(camera.position.x, 0, camera.position.z);
      }

      renderer.render(scene, camera);
      if (isSoftwareGl) afterDraw(tick);
      else frameId = requestAnimationFrame(tick);
    };

    tick();

    return () => {
      cancelAnimationFrame(frameId);
      window.clearTimeout(frameId);
      document.exitPointerLock?.();
      window.removeEventListener('keydown', onKeyDown);
      window.removeEventListener('keyup', onKeyUp);
      window.removeEventListener('mousemove', onMouseMove);
      window.removeEventListener('mouseup', onMouseUp);
      window.removeEventListener('resize', onResize);
      document.removeEventListener('pointerlockchange', onLockChange);
      renderer.domElement.removeEventListener('mousedown', onMouseDown);
      renderer.dispose();
      if (container.contains(renderer.domElement)) container.removeChild(renderer.domElement);
      setHp(100);
    };
  }, [map, mode]);

  const goldEarned = Math.round(mode.rewardGold + kills * 4 + headshots * 5);
  const ch = settings.crosshair;

  return (
    <div className="fixed inset-0 z-50 bg-[#0A0E14] select-none overflow-hidden">
      <div ref={mountRef} className="w-full h-full cursor-crosshair" />

      {/* Top HUD */}
      <div className="pointer-events-none fixed top-0 inset-x-0 px-5 py-4 flex items-start justify-between">
        <button
          onClick={() => onExit({ kills, headshots, goldEarned })}
          className="pointer-events-auto px-4 py-2 rounded-lg bg-[#0C1016]/85 border border-[#253042] text-sm font-semibold text-[#F1F5F9] inline-flex items-center gap-2 cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4" />
          В меню
        </button>

        <div className="px-5 py-2 rounded-lg bg-[#0C1016]/85 border border-[#253042] text-center font-mono tabular-nums">
          <p className="text-xs text-[#94A3B8]">
            {map.name} · {mode.title}
          </p>
          <p className="text-lg font-bold text-[#F5A623]">
            {kills} / {mode.targetKills} · {Math.floor(timeLeft / 60)}:{String(timeLeft % 60).padStart(2, '0')}
          </p>
        </div>

        <div className="space-y-1 text-right">
          {feed.map((line, i) => (
            <div key={i} className="px-3 py-1 rounded bg-[#0C1016]/80 border border-[#253042] text-xs font-mono text-[#F1F5F9]">
              {line}
            </div>
          ))}
        </div>
      </div>

      {/* Dynamic Crosshair from Settings */}
      {!finished && (
        <div className="pointer-events-none fixed inset-0 flex items-center justify-center">
          {ch.style === 'dot' ? (
            <div
              className="rounded-full"
              style={{
                width: ch.thickness + 4,
                height: ch.thickness + 4,
                backgroundColor: hitMarker === 'head' ? '#EF4444' : hitMarker === 'hit' ? '#F5A623' : ch.color,
              }}
            />
          ) : (
            <div className="relative">
              {[
                { left: -ch.thickness / 2, bottom: ch.gap, width: ch.thickness, height: ch.size },
                { left: -ch.thickness / 2, top: ch.gap, width: ch.thickness, height: ch.size },
                { top: -ch.thickness / 2, right: ch.gap, height: ch.thickness, width: ch.size },
                { top: -ch.thickness / 2, left: ch.gap, height: ch.thickness, width: ch.size },
              ].map((s, idx) => (
                <div
                  key={idx}
                  style={{
                    position: 'absolute',
                    ...s,
                    backgroundColor: hitMarker === 'head' ? '#EF4444' : hitMarker === 'hit' ? '#F5A623' : ch.color,
                  }}
                />
              ))}
            </div>
          )}
        </div>
      )}

      {/* Subtle click-to-lock hint */}
      {!locked && !finished && (
        <div className="pointer-events-none fixed bottom-24 left-1/2 -translate-x-1/2 px-4 py-2 rounded-lg bg-[#0C1016]/85 border border-[#253042] text-xs text-[#E2E8F0]">
          Кликни по арене для захвата мыши · WASD — движение · ЛКМ — выстрел · R — перезарядка · 1–4 — оружие
        </div>
      )}

      {/* Bottom HUD */}
      <div className="fixed bottom-4 inset-x-5 flex items-end justify-between pointer-events-none">
        <div className="px-4 py-2.5 rounded-lg bg-[#0C1016]/85 border border-[#253042] font-mono tabular-nums">
          <span className="text-xs text-[#94A3B8] mr-2">HP</span>
          <span className="text-2xl font-bold text-[#4ADE80]">{hp}</span>
        </div>

        <div className="pointer-events-auto flex items-center gap-1.5">
          {WEAPONS.map((w, i) => (
            <button
              key={w.id}
              onClick={() => controlsRef.current?.selectWeapon(i)}
              className={`px-3 py-2 rounded-lg text-xs font-semibold border cursor-pointer ${
                weaponIdx === i
                  ? 'bg-[#F5A623] border-[#F5A623] text-[#0C1016]'
                  : 'bg-[#0C1016]/85 border-[#253042] text-[#CBD5E1]'
              }`}
            >
              {i + 1}. {w.name}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2 pointer-events-auto">
          <button
            onClick={() => controlsRef.current?.reload()}
            aria-label="Перезарядка"
            className="p-2.5 rounded-lg bg-[#0C1016]/85 border border-[#253042] text-[#F1F5F9] cursor-pointer"
          >
            <RotateCw className="w-5 h-5" />
          </button>
          <button
            onClick={() => controlsRef.current?.shoot()}
            aria-label="Выстрел"
            className="px-4 py-2.5 rounded-lg bg-[#F5A623] text-[#0C1016] font-semibold text-sm inline-flex items-center gap-1.5 cursor-pointer"
          >
            <Crosshair className="w-4 h-4" />
            Огонь
          </button>
          <div className="px-4 py-2.5 rounded-lg bg-[#0C1016]/85 border border-[#253042] font-mono tabular-nums text-right">
            <p className="text-xs text-[#94A3B8]">
              {reloading ? 'Перезарядка...' : WEAPONS[weaponIdx].name}
            </p>
            <p className="text-xl font-bold text-[#F5A623]">
              {WEAPONS[weaponIdx].id === 'karambit' ? '∞' : `${ammo} / ${WEAPONS[weaponIdx].magSize}`}
            </p>
          </div>
        </div>
      </div>

      {/* Match summary modal */}
      {finished && (
        <div className="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-2xl border border-[#F5A623]/60 bg-[#111722] p-6 text-center space-y-5">
            <h2 className="text-3xl font-bold text-[#F1F5F9]" style={{ fontFamily: 'var(--font-display)' }}>
              Матч завершён
            </h2>
            <div className="grid grid-cols-3 gap-3 font-mono tabular-nums">
              <div className="rounded-lg bg-[#0C1016] border border-[#253042] p-3">
                <p className="text-xs text-[#94A3B8]">Фраги</p>
                <p className="text-xl font-bold text-[#F1F5F9]">{kills}</p>
              </div>
              <div className="rounded-lg bg-[#0C1016] border border-[#253042] p-3">
                <p className="text-xs text-[#94A3B8]">Хедшоты</p>
                <p className="text-xl font-bold text-[#EF4444]">{headshots}</p>
              </div>
              <div className="rounded-lg bg-[#0C1016] border border-[#253042] p-3">
                <p className="text-xs text-[#94A3B8]">Награда</p>
                <p className="text-xl font-bold text-[#F5A623]">+{goldEarned} G</p>
              </div>
            </div>
            <button
              onClick={() => onExit({ kills, headshots, goldEarned })}
              className="w-full py-3 rounded-lg bg-[#F5A623] text-[#0C1016] font-semibold text-sm cursor-pointer"
            >
              Забрать {goldEarned} G и вернуться в меню
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
