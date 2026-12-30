import { timers } from './timers';
import PromisePolyfill from 'promise-polyfill';
import { toNativeJson } from './native';

const jobs = [];

PromisePolyfill._immediateFn = job => jobs.push(job);
PromisePolyfill._unhandledRejectionFn = () => {};
globalThis.Promise = PromisePolyfill;

globalThis.queueMicrotask = job => jobs.push(job);

const requests = new Map();

/** Resolves to the site's answer. Requests made together run side by side. */
export const startRequest = request =>
  new Promise(resolve => {
    requests.set(KuroNative.startRequest(toNativeJson(request)), resolve);
  });

const nextTimer = () => timers.reduce((earliest, timer) => (timer.dueAt < earliest.dueAt ? timer : earliest));

const runTimer = timer => {
  clearTimeout(timer.id);
  timer.run();
};

/** Waits for whichever comes first, an answer or a timer. */
const waitForNext = () => {
  const timer = timers.length > 0 ? nextTimer() : null;
  const wait = timer ? Math.max(0, Math.ceil(timer.dueAt - Date.now())) : -1;
  if (requests.size === 0) {
    if (wait > 0) KuroNative.sleep(wait);
    runTimer(timer);
    return;
  }
  const answer = KuroNative.nextResponse(wait);
  if (answer === null) {
    runTimer(timer);
    return;
  }
  const response = JSON.parse(answer);
  const resolve = requests.get(response.requestId);
  requests.delete(response.requestId);
  resolve(response);
};

export const runUntilSettled = start => {
  jobs.length = 0;
  timers.length = 0;
  requests.clear();

  let outcome;
  new Promise(resolve => resolve(start())).then(
    value => (outcome = { value }),
    error => (outcome = { error, failed: true }),
  );
  while (!outcome) {
    if (jobs.length > 0) jobs.shift()();
    else if (requests.size > 0 || timers.length > 0) waitForNext();
    else throw new Error('The plugin never finished');
  }
  if (outcome.failed) throw outcome.error;
  return outcome.value;
};
