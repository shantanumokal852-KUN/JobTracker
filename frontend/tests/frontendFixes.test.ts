import assert from 'node:assert/strict';
import test from 'node:test';
import {
  buildApplicationQueryParams,
  mergeUniqueApplicationOptions,
  parseApplicationQueryParams,
} from '../src/utils/applicationQueryParams.ts';
import {
  STATUS_LABELS,
  formatApplicationStatusUpdatedMessage,
} from '../src/utils/applicationLabels.ts';

test('parseApplicationQueryParams parses valid parameters and sanitizes invalid values', () => {
  const valid = parseApplicationQueryParams(
    new URLSearchParams('search=%20Stripe%20&status=INTERVIEW&sortDir=asc&page=3')
  );
  assert.deepEqual(valid, {
    search: 'Stripe',
    status: 'INTERVIEW',
    sortDir: 'asc',
    page: 3,
  });

  const invalid = parseApplicationQueryParams(
    new URLSearchParams('status=INVALID&sortDir=weird&page=-4')
  );
  assert.deepEqual(invalid, {
    search: '',
    status: '',
    sortDir: 'desc',
    page: 0,
  });
});

test('buildApplicationQueryParams omits defaults and round-trips active filters', () => {
  const defaults = buildApplicationQueryParams({
    search: '   ',
    status: '',
    sortDir: 'desc',
    page: 0,
  });
  assert.equal(defaults.toString(), '');

  const custom = buildApplicationQueryParams({
    search: ' Acme ',
    status: 'ASSESSMENT',
    sortDir: 'asc',
    page: 2,
  });
  assert.equal(custom.toString(), 'search=Acme&status=ASSESSMENT&sortDir=asc&page=2');
  assert.deepEqual(parseApplicationQueryParams(custom), {
    search: 'Acme',
    status: 'ASSESSMENT',
    sortDir: 'asc',
    page: 2,
  });
});

test('status toast formatter uses readable capitalized labels instead of raw lowercase enums', () => {
  assert.equal(STATUS_LABELS.ASSESSMENT, 'Assessment');
  assert.equal(
    formatApplicationStatusUpdatedMessage('Acme Corp', 'ASSESSMENT'),
    'Updated Acme Corp status to Assessment.'
  );
  assert.equal(
    formatApplicationStatusUpdatedMessage('Stripe', 'OFFER'),
    'Updated Stripe status to Offer.'
  );
});

test('mergeUniqueApplicationOptions appends paginated options beyond 100 without duplicates', () => {
  const page1 = Array.from({ length: 100 }, (_, i) => ({
    id: i + 1,
    companyName: `Company ${i + 1}`,
    jobTitle: `Role ${i + 1}`,
  }));
  const page2 = [
    { id: 100, companyName: 'Company 100', jobTitle: 'Role 100' },
    { id: 101, companyName: 'Company 101', jobTitle: 'Role 101' },
    { id: 102, companyName: 'Company 102', jobTitle: 'Role 102' },
  ];

  const merged = mergeUniqueApplicationOptions(page1, page2);
  assert.equal(merged.length, 102);
  assert.equal(merged[100].id, 101);
  assert.equal(merged[101].id, 102);
});
