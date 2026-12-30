import assert from 'node:assert';
import { test } from 'node:test';

const parseLikeBrowsers = Date.parse;
const { toIsoDate } = await import('../src/date.js');

const written = [
  '2024-05-06',
  '2024-05-06T10:00:00.123456Z',
  '2024-05-06 10:00:00',
  '2024-05-06 10:00:00 +0300',
  '2024/05/06 10:00',
  '2024-5-6',
  '05/06/2024 10:00 PM',
  '5/6/24',
  'May 6, 2024',
  'May 06, 2024 12:15 am',
  'Tuesday, May 7, 2024',
  'Sept 6, 2024',
  '6-May-2024',
  'May 2024',
  'Mon, 06 May 2024 10:00:00 EST',
  'Mon May 06 2024 10:00:00 GMT+0200 (Central European Summer Time)',
  '25/12/2024',
  '2 days ago',
  'Updated 3 minutes ago',
  'Yesterday',
  '',
];

for (const text of written) {
  test(`reads "${text}" the way browsers do`, () => {
    assert.deepStrictEqual(new Date(text).getTime(), parseLikeBrowsers(text));
  });
}

test('other ways to make a date still work', () => {
  assert.strictEqual(new Date(2024, 4, 6).getMonth(), 4);
  assert.strictEqual(new Date(0).toISOString(), '1970-01-01T00:00:00.000Z');
  assert.ok(new Date() instanceof Date);
  assert.strictEqual(Date.UTC(2024, 0), 1704067200000);
});

test('a date that cannot be read is left as the site wrote it', () => {
  assert.strictEqual(toIsoDate('منذ 11 يوم'), 'منذ 11 يوم');
  assert.strictEqual(toIsoDate(null), null);
  assert.strictEqual(toIsoDate('May 6, 2024'), new Date(2024, 4, 6).toISOString());
});
