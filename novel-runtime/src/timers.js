// Loaded before promise-polyfill, which reads `setTimeout` as it loads.
export const timers = [];
let nextTimerId = 1;

globalThis.setTimeout = (callback, delay = 0, ...args) => {
  const id = nextTimerId++;
  timers.push({ id, dueAt: Date.now() + Number(delay || 0), run: () => callback(...args) });
  return id;
};
globalThis.clearTimeout = id => {
  const index = timers.findIndex(timer => timer.id === id);
  if (index !== -1) timers.splice(index, 1);
};
