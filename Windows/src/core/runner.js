'use strict';
// «Убеги от РКН»: логика бегалки в три полосы. Без браузерных API, поэтому тестируется в Node.
// В окне подключается обычным <script>, тогда объект доступен как window.Runner.

const LANES = 3;
const GRAVITY = 0.9;
const JUMP_V = 8;
const MAX_SPEED = 16;

/** Генератор с фиксированным зерном: одинаковый seed — одинаковая игра (нужно для тестов). */
function rnd(state) {
  state.rng = (state.rng * 1103515245 + 12345) & 0x7fffffff;
  return state.rng / 0x7fffffff;
}

function createGame(seed = 1) {
  return {
    seed, rng: seed,
    lane: 1, y: 0, vy: 0,
    t: 0, speed: 6, coins: 0, over: false,
    obstacles: [], // { lane, z, type: 'train' | 'barrier' }
    pickups: [],   // { lane, z }
    nextSpawn: 30,
  };
}

/** Добавляем препятствия «ряд» за раз, всегда оставляя хотя бы одну свободную полосу. */
function spawnRow(state) {
  const free = Math.floor(rnd(state) * LANES);
  for (let lane = 0; lane < LANES; lane++) {
    if (lane === free) {
      if (rnd(state) < 0.6) state.pickups.push({ lane, z: 30 });
      continue;
    }
    if (rnd(state) < 0.55) {
      state.obstacles.push({ lane, z: 30, type: rnd(state) < 0.5 ? 'train' : 'barrier' });
    }
  }
}

function distanceScore(state) {
  return Math.floor(state.t / 10) + state.coins * 5;
}

/** Один шаг симуляции. dt — в кадрах (обычно 1). Возвращает то же состояние. */
function step(state, dt = 1) {
  if (state.over) return state;
  state.t += dt;
  state.speed = Math.min(MAX_SPEED, 6 + state.t / 600);

  if (state.y > 0 || state.vy !== 0) {
    state.vy -= GRAVITY * dt;
    state.y += state.vy * dt;
    if (state.y <= 0) { state.y = 0; state.vy = 0; }
  }

  state.nextSpawn -= dt;
  if (state.nextSpawn <= 0) {
    spawnRow(state);
    state.nextSpawn = Math.max(14, 30 + rnd(state) * 20 - state.speed * 1.5);
  }

  const move = state.speed * dt;
  for (const o of state.obstacles) o.z -= move;
  for (const p of state.pickups) p.z -= move;
  state.obstacles = state.obstacles.filter((o) => o.z > -2);
  state.pickups = state.pickups.filter((p) => p.z > -2);

  // Проверка столкновений в зоне «у игрока»
  for (const o of state.obstacles) {
    if (o.lane !== state.lane || o.z > 1.5 || o.z < -0.5) continue;
    const hit = o.type === 'train' || (o.type === 'barrier' && state.y < 1);
    if (hit) { state.over = true; return state; }
  }
  for (const p of state.pickups) {
    if (p.lane === state.lane && p.z <= 1.5 && p.z >= -0.5) {
      state.coins += 1;
      p.z = -10; // забрали
    }
  }
  state.pickups = state.pickups.filter((p) => p.z > -2);
  return state;
}

function moveLane(state, dir) {
  if (state.over) return state;
  state.lane = Math.max(0, Math.min(LANES - 1, state.lane + dir));
  return state;
}

/** Прыжок только с земли. Высота прыжка около 36 единиц. */
function jump(state) {
  if (!state.over && state.y === 0 && state.vy === 0) state.vy = JUMP_V;
  return state;
}

function score(state) {
  return distanceScore(state);
}

const api = { LANES, createGame, step, moveLane, jump, score, rnd };
if (typeof module !== 'undefined' && module.exports) module.exports = api;
if (typeof window !== 'undefined') window.Runner = api;
