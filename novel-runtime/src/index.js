// Lets novel plugins written for LNReader (https://github.com/LNReader/lnreader-plugins) run in QuickJS.
//
// QuickJS only runs code while the app evaluates something, so promises, timers and answers to requests run from the
// queues in ./loop, which `call` drains until the plugin is done.
import './globals';
import { toIsoDate } from './date';
import { runUntilSettled } from './loop';
import { requireModule } from './modules';
import { toNativeJson } from './native';

let plugin;

const describeError = error => {
  if (error && typeof error === 'object' && 'message' in error) {
    return { message: String(error.message), status: error.status ?? null, code: error.code ?? null };
  }
  return { message: String(error), status: null, code: null };
};

// The app needs a page's address without waiting for the plugin, so it's told once what the plugin does to a path.
const urlTemplate = isNovel => {
  try {
    return typeof plugin.resolveUrl === 'function' ? String(plugin.resolveUrl('KURO_PATH', isNovel)) : null;
  } catch {
    return null;
  }
};

const describePlugin = () => ({
  id: plugin.id,
  filters: plugin.filters
    ? Object.keys(plugin.filters).map(key => ({ key, ...plugin.filters[key] }))
    : [],
  imageHeaders: plugin.imageRequestInit?.headers ?? {},
  hasPages: typeof plugin.parsePage === 'function',
  novelUrl: urlTemplate(true),
  chapterUrl: urlTemplate(false),
});

globalThis.KuroRuntime = {
  load(code) {
    const module = { exports: {} };
    const evaluate = new Function('require', 'module', 'exports', `${code};\nreturn module.exports.default;`);
    plugin = evaluate(requireModule, module, module.exports);
    if (!plugin) throw new Error('Not a novel plugin');
    return toNativeJson(describePlugin());
  },

  call(method, args) {
    try {
      const value = runUntilSettled(() => plugin[method](...JSON.parse(args)));
      return toNativeJson({ value: value ?? null }, (key, item) => (key === 'releaseTime' ? toIsoDate(item) : item));
    } catch (error) {
      return toNativeJson({ error: describeError(error) });
    }
  },
};
