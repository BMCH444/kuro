import { gcm } from '@noble/ciphers/aes.js';
import { load } from 'cheerio';
import dayjs from 'dayjs';
import localizedFormat from 'dayjs/plugin/localizedFormat';
import { Parser } from 'htmlparser2';
import { fetch, fetchText } from './fetch';
import { toNativeJson } from './native';
import * as pluginError from './pluginError';
import { LocalStorage, SessionStorage, Storage } from './storage';
import { bytesToUtf8, utf8ToBytes } from './text';

// Plugins ask for formats such as "LL" and expect LNReader to have set this up
dayjs.extend(localizedFormat);

const unsupported = name => async () => {
  throw new Error(`Kuro can't run ${name} yet`);
};

const fetchViaWebview = async (url, { waitForSelector, timeoutMs = 15000, settleMs = 300 } = {}) => {
  const request = { url: String(url), waitForSelector, timeoutMs, settleMs };
  const page = JSON.parse(KuroNative.loadPage(toNativeJson(request)));
  if (page.failure) throw new Error(page.failure);
  return { ok: true, url: page.url, title: page.title, html: page.html };
};

const NovelStatus = {
  Unknown: 'Unknown',
  Ongoing: 'Ongoing',
  Completed: 'Completed',
  Licensed: 'Licensed',
  PublishingFinished: 'Publishing Finished',
  Cancelled: 'Cancelled',
  OnHiatus: 'On Hiatus',
};

const FilterTypes = {
  TextInput: 'Text',
  Picker: 'Picker',
  CheckboxGroup: 'Checkbox',
  Switch: 'Switch',
  ExcludableCheckboxGroup: 'XCheckbox',
  MultiText: 'MultiText',
};

const modules = {
  'cheerio': { load },
  'dayjs': dayjs,
  'htmlparser2': { Parser },
  'urlencode': { encode: encodeURIComponent, decode: decodeURIComponent },
  '@libs/aes': { gcm },
  '@libs/defaultCover': { defaultCover: '' },
  '@libs/fetch': {
    fetchApi: fetch,
    fetchText,
    fetchProto: unsupported('fetchProto'),
    fetchViaWebview,
  },
  '@libs/filterInputs': { FilterTypes },
  '@libs/isAbsoluteUrl': { isUrlAbsolute: url => /^(?:[a-z][a-z\d+\-.]*:)?\/\//i.test(url ?? '') },
  '@libs/novelStatus': { NovelStatus },
  '@libs/pluginError': pluginError,
  '@libs/storage': {
    storage: new Storage(),
    localStorage: new LocalStorage(),
    sessionStorage: new SessionStorage(),
  },
  '@libs/utils': { bytesToUtf8, utf8ToBytes },
};

export const requireModule = name => {
  const found = modules[name];
  if (!found) throw new Error(`The plugin needs ${name}, which Kuro doesn't have`);
  return found;
};
