import { toNativeJson } from './native';
import { base64ToBytes } from './text';

export class Headers {
  constructor(init = {}) {
    this.map = {};
    const entries = init instanceof Headers ? init.entries() : Array.isArray(init) ? init : Object.entries(init);
    entries.forEach(([name, value]) => this.set(name, value));
  }
  set(name, value) {
    this.map[String(name).toLowerCase()] = String(value);
  }
  append(name, value) {
    this.set(name, this.has(name) ? `${this.get(name)}, ${value}` : value);
  }
  get(name) {
    return this.map[String(name).toLowerCase()] ?? null;
  }
  has(name) {
    return this.get(name) !== null;
  }
  delete(name) {
    delete this.map[String(name).toLowerCase()];
  }
  entries() {
    return Object.entries(this.map);
  }
  forEach(callback) {
    this.entries().forEach(([name, value]) => callback(value, name, this));
  }
}

class Response {
  constructor(native) {
    this.bodyId = native.bodyId;
    this.status = native.status;
    this.ok = native.status >= 200 && native.status < 300;
    this.url = native.url;
    this.statusText = native.statusText;
    this.headers = new Headers(native.headers);
  }
  async text(encoding = '') {
    return KuroNative.bodyText(this.bodyId, encoding);
  }
  async json() {
    return JSON.parse(await this.text());
  }
  async arrayBuffer() {
    return base64ToBytes(KuroNative.bodyBase64(this.bodyId)).buffer;
  }
}

const describeBody = (body, headers) => {
  if (body === undefined || body === null) return null;
  if (body instanceof FormData) return { form: body.entriesList };
  if (body instanceof URLSearchParams && !headers.has('content-type')) {
    headers.set('content-type', 'application/x-www-form-urlencoded;charset=UTF-8');
  }
  return { text: String(body) };
};

const request = (url, init = {}) => {
  const headers = new Headers(init.headers);
  const body = describeBody(init.body, headers);
  const native = JSON.parse(
    KuroNative.fetch(
      toNativeJson({
        url: String(url),
        method: (init.method ?? 'GET').toUpperCase(),
        headers: headers.map,
        followRedirects: init.redirect !== 'manual',
        body,
      }),
    ),
  );
  if (native.failure) throw new Error(native.failure);
  return new Response(native);
};

export const fetch = async (url, init) => request(url, init);

export const fetchText = async (url, init, encoding) => {
  try {
    const response = request(url, init);
    return response.ok ? await response.text(encoding) : '';
  } catch {
    return '';
  }
};
