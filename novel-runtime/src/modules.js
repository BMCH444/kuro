import { gcm } from '@noble/ciphers/aes.js';
import { load } from 'cheerio';
import dayjs from 'dayjs';
import { Parser } from 'htmlparser2';
import { fetch, fetchText } from './fetch';
import * as pluginError from './pluginError';
import { LocalStorage, SessionStorage, Storage } from './storage';
import { bytesToUtf8, utf8ToBytes } from './text';

const unsupported = name => async () => {
  throw new Error(`Kuro can't run ${name} yet`);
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
    fetchViaWebview: unsupported('fetchViaWebview'),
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
