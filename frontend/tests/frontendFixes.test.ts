import { describe, expect, it } from 'vitest';
import {
  buildApplicationQueryParams,
  mergeUniqueApplicationOptions,
  parseApplicationQueryParams,
} from '../src/utils/applicationQueryParams';
import {
  STATUS_LABELS,
  formatApplicationStatusUpdatedMessage,
} from '../src/utils/applicationLabels';

describe('frontend query and formatting helpers', () => {
  it('parseApplicationQueryParams parses valid parameters and sanitizes invalid values', () => {
    const valid = parseApplicationQueryParams(
      new URLSearchParams('search=%20Stripe%20&status=INTERVIEW&sortDir=asc&page=3')
    );
    expect(valid).toEqual({
      search: 'Stripe',
      status: 'INTERVIEW',
      sortDir: 'asc',
      page: 3,
    });

    const invalid = parseApplicationQueryParams(
      new URLSearchParams('status=INVALID&sortDir=weird&page=-4')
    );
    expect(invalid).toEqual({
      search: '',
      status: '',
      sortDir: 'desc',
      page: 0,
    });
  });

  it('buildApplicationQueryParams omits defaults and round-trips active filters', () => {
    const defaults = buildApplicationQueryParams({
      search: '   ',
      status: '',
      sortDir: 'desc',
      page: 0,
    });
    expect(defaults.toString()).toBe('');

    const custom = buildApplicationQueryParams({
      search: ' Acme ',
      status: 'ASSESSMENT',
      sortDir: 'asc',
      page: 2,
    });
    expect(custom.toString()).toBe('search=Acme&status=ASSESSMENT&sortDir=asc&page=2');
    expect(parseApplicationQueryParams(custom)).toEqual({
      search: 'Acme',
      status: 'ASSESSMENT',
      sortDir: 'asc',
      page: 2,
    });
  });

  it('status toast formatter uses readable capitalized labels instead of raw lowercase enums', () => {
    expect(STATUS_LABELS.ASSESSMENT).toBe('Assessment');
    expect(
      formatApplicationStatusUpdatedMessage('Acme Corp', 'ASSESSMENT')
    ).toBe('Updated Acme Corp status to Assessment.');
    expect(
      formatApplicationStatusUpdatedMessage('Stripe', 'OFFER')
    ).toBe('Updated Stripe status to Offer.');
  });

  it('mergeUniqueApplicationOptions appends paginated options beyond 100 without duplicates', () => {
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
    expect(merged).toHaveLength(102);
    expect(merged[100].id).toBe(101);
    expect(merged[101].id).toBe(102);
  });
});
