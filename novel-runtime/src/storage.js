import { toNativeJson } from './native';

export class Storage {
  set(key, value, expires) {
    const expiry = expires instanceof Date ? expires.getTime() : expires;
    KuroNative.storageSet(key, toNativeJson({ created: new Date(), value, expires: expiry }));
  }
  get(key, raw) {
    const stored = KuroNative.storageGet(key);
    if (!stored) return undefined;
    const item = JSON.parse(stored);
    if (item.expires && Date.now() > item.expires) {
      this.delete(key);
      return undefined;
    }
    return raw ? item : item.value;
  }
  delete(key) {
    KuroNative.storageSet(key, null);
  }
  getAllKeys() {
    return JSON.parse(KuroNative.storageKeys());
  }
  clearAll() {
    this.getAllKeys().forEach(key => this.delete(key));
  }
}

// What the site itself stored in a WebView, which Kuro doesn't record.
export class LocalStorage {
  get() {
    return undefined;
  }
}

export class SessionStorage extends LocalStorage {}
