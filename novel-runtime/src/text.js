export const utf8ToBytes = text => {
  const binary = unescape(encodeURIComponent(text));
  return Uint8Array.from(binary, char => char.charCodeAt(0));
};

export const bytesToUtf8 = bytes => {
  let binary = '';
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return decodeURIComponent(escape(binary));
};

export const bytesToBase64 = bytes => {
  let binary = '';
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
};
