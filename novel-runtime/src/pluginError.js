// Adapted from https://github.com/LNReader/lnreader
// Copyright (c) 2021 Rajarshee Chatterjee, MIT License
const PluginError = {
  Captcha: 'Captcha error, please open in webview',
  Cloudflare: 'Cloudflare is blocking requests. Try again later.',
  RateLimited: 'Too many requests (429). Please try again later.',
  NotFound: 'Content not found (404), it may have been removed from this source.',
  NovelNotFound: 'Novel not found (404), it may have been removed from this source.',
  ChapterNotFound: 'Chapter not found (404), it may have been removed from this source.',
  AuthRequired: 'Authentication required. Please log in via WebView.',
  EmptyContent: 'No readable content was found.',
  InvalidResponse: 'Invalid response from source.',
  NetworkError: 'Could not reach site, please try to open in webview.',
};
const PLUGIN_ERROR_CODES = Object.keys(PluginError).map(
  (key) => PluginError[key]
);
const STATUS_TO_CODE = {
  401: 'Authentication required. Please log in via WebView.' /* AuthRequired */,
  403: 'Cloudflare is blocking requests. Try again later.' /* Cloudflare */,
  404: 'Content not found (404), it may have been removed from this source.' /* NotFound */,
  429: 'Too many requests (429). Please try again later.' /* RateLimited */,
  503: 'Cloudflare is blocking requests. Try again later.' /* Cloudflare */
};
const CHALLENGE_TITLES = [
  'bot verification',
  'you are being redirected...',
  'un instant...',
  'one moment...',
  'just a moment...',
  'redirecting...',
  'attention required! | cloudflare'
];
function getHostnameBase(url) {
  const match = url.match(/^https?:\/\/([^/?#]+)/i);
  const host = (match ? match[1] : '').toLowerCase().replace(/^www\./, '');
  if (!host) {
    return '';
  }
  const parts = host.split('.');
  if (parts.length > 1) {
    parts.pop();
  }
  return parts.join('.');
}
function createPluginError(code, options) {
  const message = options?.message || code;
  const error = new Error(message);
  error.name = 'PluginError';
  error.code = code;
  if (options?.status !== void 0) {
    error.status = options.status;
  }
  if (options?.url) {
    error.url = options.url;
  }
  return error;
}
function httpError(status, message, url) {
  const code = STATUS_TO_CODE[status] ?? 'Could not reach site, please try to open in webview.' /* NetworkError */;
  const fallbackMessage = code === 'Could not reach site, please try to open in webview.' /* NetworkError */ && status ? `Could not reach site (${status}), please try to open in webview.` : code;
  return createPluginError(code, {
    status,
    message: message || fallbackMessage,
    url
  });
}
function checkResponse(response, options) {
  if (response.ok || options?.search && response.status === 404) {
    return response;
  }
  if (response.status === 404 && options?.notFoundCode) {
    throw createPluginError(options.notFoundCode, {
      status: response.status,
      message: options.message,
      url: response.url || void 0
    });
  }
  throw httpError(response.status, options?.message, response.url || void 0);
}
function isChallengeHtml(html, requestUrl, responseUrl) {
  if (requestUrl && responseUrl) {
    const reqHost = getHostnameBase(requestUrl);
    const resHost = getHostnameBase(responseUrl);
    if (reqHost && resHost && reqHost !== resHost) {
      return true;
    }
  }
  const titleMatch = html.match(/<title[^>]*>([^<]*)<\/title>/i);
  const title = titleMatch ? titleMatch[1].trim().toLowerCase() : '';
  if (!title) {
    return false;
  }
  return CHALLENGE_TITLES.indexOf(title) !== -1 || /\bcloudflare\b/i.test(title);
}
function assertNoChallenge(html, requestUrl, responseUrl, message) {
  if (isChallengeHtml(html, requestUrl, responseUrl)) {
    throw createPluginError('Captcha error, please open in webview' /* Captcha */, {
      status: 403,
      message,
      url: responseUrl || requestUrl
    });
  }
}
function isPluginError(error) {
  if (!(error instanceof Error)) {
    return false;
  }
  const code = error.code;
  return typeof code === 'string' && PLUGIN_ERROR_CODES.indexOf(code) !== -1;
}
export {
  PluginError,
  assertNoChallenge,
  checkResponse,
  createPluginError,
  httpError,
  isChallengeHtml,
  isPluginError
};
