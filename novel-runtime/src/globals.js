import './date';
import './loop';
import 'core-js/actual/array/at';
import 'core-js/actual/array/find-last';
import 'core-js/actual/array/find-last-index';
import 'core-js/actual/array/to-reversed';
import 'core-js/actual/array/to-sorted';
import 'core-js/actual/array/to-spliced';
import 'core-js/actual/array/with';
import 'core-js/actual/atob';
import 'core-js/actual/btoa';
import 'core-js/actual/object/group-by';
import 'core-js/actual/object/has-own';
import 'core-js/actual/string/at';
import 'core-js/actual/url';
import 'core-js/actual/url-search-params';
import { Headers, fetch } from './fetch';
import { bytesToUtf8, utf8ToBytes } from './text';

const log = (...args) => KuroNative.log(args.map(String).join(' '));
globalThis.console = { log, info: log, warn: log, error: log, debug: log };

globalThis.FormData = class FormData {
  constructor() {
    this.entriesList = [];
  }
  append(name, value) {
    this.entriesList.push([String(name), String(value)]);
  }
  set(name, value) {
    this.entriesList = this.entriesList.filter(([key]) => key !== name);
    this.append(name, value);
  }
  get(name) {
    return this.entriesList.find(([key]) => key === name)?.[1] ?? null;
  }
};

globalThis.TextEncoder = class TextEncoder {
  encode(text = '') {
    return utf8ToBytes(text);
  }
};
globalThis.TextDecoder = class TextDecoder {
  decode(bytes) {
    return bytesToUtf8(bytes instanceof ArrayBuffer ? new Uint8Array(bytes) : bytes);
  }
};

// Only asked for the time zone, and a site's own is used when it isn't known
globalThis.Intl = { DateTimeFormat: () => ({ resolvedOptions: () => ({}) }) };

globalThis.Headers = Headers;
globalThis.fetch = fetch;
