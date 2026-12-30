/**
 * Draws public/assets/v2/contours.svg, the topographic lines behind the application.
 * Run it only to change the drawing:  node scripts/contours.mjs
 *
 * The land is one height function. Each line joins the points of one height ("marching squares"), so two lines never
 * cross, as on a real map. The function repeats every tile, so the tile has no visible border when it is repeated.
 */
import { writeFileSync } from 'node:fs';

const WIDTH = 1500;
const HEIGHT = 1100;
const STEP = 10; // distance between two measured points
const LINES = 15;
const TURN = 2 * Math.PI;

/** Slow waves of whole periods: [periods in x, periods in y, height, phase] */
const WAVES = [
  [1, 1, 1, 0.4],
  [2, -1, 0.8, 2.1],
  [1, 2, 0.7, 4.0],
  [3, 1, 0.32, 1.2],
  [-2, 3, 0.3, 5.3],
  [4, -2, 0.13, 0.7],
  [1, -4, 0.14, 3.3],
];
/** The position is bent a little first: the lines then flow like water instead of looking regular. */
function height(x, y) {
  const u = x / WIDTH + 0.045 * Math.sin(TURN * (2 * (y / HEIGHT)) + 1);
  const v = y / HEIGHT + 0.05 * Math.sin(TURN * (x / WIDTH) + 2);
  return WAVES.reduce(
    (sum, [i, j, size, phase]) => sum + size * Math.sin(TURN * (i * u + j * v) + phase),
    0,
  );
}

/** The pieces of one line, one per cell, then joined end to end. */
function trace(level) {
  const pieces = [];
  for (let y = 0; y < HEIGHT; y += STEP) {
    for (let x = 0; x < WIDTH; x += STEP) {
      const corners = [
        [x, y],
        [x + STEP, y],
        [x + STEP, y + STEP],
        [x, y + STEP],
      ].map(([a, b]) => [a, b, height(a, b) - level]);
      const cuts = [];
      corners.forEach((from, side) => {
        const to = corners[(side + 1) % 4];
        if (from[2] > 0 === to[2] > 0) return;
        const t = from[2] / (from[2] - to[2]);
        cuts.push([from[0] + t * (to[0] - from[0]), from[1] + t * (to[1] - from[1])]);
      });
      for (let i = 0; i + 1 < cuts.length; i += 2) pieces.push([cuts[i], cuts[i + 1]]);
    }
  }
  const key = (point) => point.map((value) => value.toFixed(2)).join();
  const ends = new Map();
  for (const piece of pieces)
    for (const point of piece) ends.set(key(point), [...(ends.get(key(point)) ?? []), piece]);
  const used = new Set();
  const grow = (line) => {
    for (;;) {
      const last = line[line.length - 1];
      const next = ends.get(key(last)).find((piece) => !used.has(piece));
      if (!next) return line;
      used.add(next);
      line.push(key(next[0]) === key(last) ? next[1] : next[0]);
    }
  };
  return pieces.flatMap((piece) => {
    if (used.has(piece)) return [];
    used.add(piece);
    return [grow(grow([...piece]).reverse())];
  });
}

/** Keeps one point in four and draws smooth curves through the middle of each side: a small file and no corner. */
function curve(line) {
  const points = line.filter((_, i) => i % 4 === 0 || i === line.length - 1);
  if (points.length < 4) return '';
  const round = (value) => Math.round(value * 10) / 10;
  let path = `M${round(points[0][0])} ${round(points[0][1])}`;
  for (let i = 1; i < points.length - 1; i++) {
    const end =
      i === points.length - 2
        ? points[i + 1]
        : [(points[i][0] + points[i + 1][0]) / 2, (points[i][1] + points[i + 1][1]) / 2];
    path += `Q${round(points[i][0])} ${round(points[i][1])} ${round(end[0])} ${round(end[1])}`;
  }
  return path;
}

const top = 2.5;
const thin = [];
const strong = [];
for (let i = 0; i < LINES; i++) {
  const path = trace(-top + (2 * top * (i + 0.5)) / LINES)
    .map(curve)
    .join('');
  (i % 4 === 1 ? strong : thin).push(path); // As on a map, one line in four is stronger.
}
const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${WIDTH}" height="${HEIGHT}" viewBox="0 0 ${WIDTH} ${HEIGHT}" fill="none" stroke="#000"><path stroke-opacity=".62" d="${thin.join('')}"/><path stroke-width="1.6" d="${strong.join('')}"/></svg>\n`;
writeFileSync(new URL('../public/assets/v2/contours.svg', import.meta.url), svg);
console.log(`contours.svg: ${(svg.length / 1024).toFixed(1)} kB`);
