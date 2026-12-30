import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { monthName, SeasonApi, seasonMonths, seasonProblem } from './season-api';

const failure = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

describe('SeasonApi', () => {
  it('uses the Gateway paths of MS4 and tells a new save (201) from a duplicate (200)', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const api = TestBed.inject(SeasonApi);
    const base = '/api/ms4/api/v1/water-estimates/season';
    const request = { plantingId: 'p', fromMonth: '2027-01', months: 2, label: null };

    const created = api.save(request);
    const post = http.expectOne({ method: 'POST', url: base });
    expect(post.request.body).toEqual(request);
    post.flush({ id: 'e' }, { status: 201, statusText: 'Created' });
    expect((await created).alreadySaved).toBe(false);

    const again = api.save(request);
    http.expectOne(base).flush({ id: 'e' }, { status: 200, statusText: 'OK' });
    expect(await again).toEqual({ estimate: { id: 'e' }, alreadySaved: true });

    void api.list('plot');
    http.expectOne(`${base}?plotId=plot`);
    void api.compare('a', 'b');
    http.expectOne(`${base}/compare?first=a&second=b`);
    void api.remove('e');
    http.expectOne({ method: 'DELETE', url: `${base}/e` });
    http.verify();
  });
});

describe('seasonProblem', () => {
  it('explains 401, 403, 404, 422 and 503 without technical codes', () => {
    expect(seasonProblem(failure(401))).toContain('Sign in again');
    expect(seasonProblem(failure(403))).toBe('A farmer account is required.');
    expect(seasonProblem(failure(403, { code: 'ESTIMATE_NOT_OWNED' }))).toContain('another farmer');
    expect(seasonProblem(failure(404, { code: 'ESTIMATE_NOT_FOUND' }))).toContain('no longer');
    expect(seasonProblem(failure(422, { code: 'CROP_DATA_REFUSED' }))).toContain('planting is closed');
    expect(
      seasonProblem(
        failure(422, { code: 'KC_MISSING', missing: ['kc 1', 'kc 2', 'kc 3', 'kc 4', 'kc 5'] }),
      ),
    ).toContain('kc 1, kc 2, kc 3 and 2 more');
    const down = seasonProblem(failure(503, { code: 'CLIMATE_SERVICE_UNAVAILABLE' }));
    expect(down).toContain('climate service');
    expect(down).toContain('Nothing was saved');
    expect(seasonProblem(failure(0))).toContain('cannot be reached');
  });

  it('shows the message of MS4 for a code that this page does not know', () => {
    const text = 'These estimates cannot be compared: different plots.';
    expect(
      seasonProblem(failure(422, { code: 'ESTIMATES_NOT_COMPARABLE', message: text, missing: [] })),
    ).toBe(text);
  });
});

describe('months', () => {
  it('names a month and lists the months of a season, across the new year', () => {
    expect(monthName('2027-01')).toBe('Jan 2027');
    // Tomato: 145 days from 27 September 2026, so until 18 February 2027.
    expect(seasonMonths('2026-09-27', 145)).toEqual([
      '2026-09',
      '2026-10',
      '2026-11',
      '2026-12',
      '2027-01',
      '2027-02',
    ]);
    expect(seasonMonths('2027-01-31', 1)).toEqual(['2027-01']);
  });
});
