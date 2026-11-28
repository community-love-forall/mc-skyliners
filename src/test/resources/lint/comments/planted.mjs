#!/usr/bin/env node
const url = "https://example.com/a//b";
const pattern = /https?:\/\/[^/]+\/\/*/g;
const halves = 10 / 2 / 5;
// plantedLine
const shown = `a ${"/* not */"} b ${`nested ${1 / 2} //`} c`;
const kept = { open: "{", close: "}" };
/* plantedBlock */
function f(x) {
  return /\/\//.test(x) ? x : x / 2; // plantedTrailing
}
const after = `${kept.open}` /* plantedAfterTemplate */;
let i = 4;
const half = i++ / 2; // plantedAfterIncrement
const back = --i / 2 / 1;
