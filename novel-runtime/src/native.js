// QuickJS hands strings to Java as UTF-8, which JNI only takes without 4 byte characters such as emoji.
export const toNativeJson = (value, replacer) =>
  JSON.stringify(value, replacer).replace(/[\ud800-\udfff]/g, unit => `\\u${unit.charCodeAt(0).toString(16)}`);
