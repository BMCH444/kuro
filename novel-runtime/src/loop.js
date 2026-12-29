import { timers } from './timers';
import PromisePolyfill from 'promise-polyfill';

const jobs = [];

PromisePolyfill._immediateFn = job => jobs.push(job);
PromisePolyfill._unhandledRejectionFn = () => {};
globalThis.Promise = PromisePolyfill;

globalThis.queueMicrotask = job => jobs.push(job);

const runNextTimer = () => {
  const next = timers.reduce((earliest, timer) => (timer.dueAt < earliest.dueAt ? timer : earliest));
  clearTimeout(next.id);
  const wait = next.dueAt - Date.now();
  if (wait > 0) KuroNative.sleep(Math.ceil(wait));
  next.run();
};

export const runUntilSettled = start => {
  jobs.length = 0;
  timers.length = 0;

  let outcome;
  new Promise(resolve => resolve(start())).then(
    value => (outcome = { value }),
    error => (outcome = { error, failed: true }),
  );
  while (!outcome) {
    if (jobs.length > 0) jobs.shift()();
    else if (timers.length > 0) runNextTimer();
    else throw new Error('The plugin never finished');
  }
  if (outcome.failed) throw outcome.error;
  return outcome.value;
};
