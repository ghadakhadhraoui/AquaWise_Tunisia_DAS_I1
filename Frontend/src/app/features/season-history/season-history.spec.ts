import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  Difference,
  SavedSeason,
  Scenario,
  SCENARIOS,
  SeasonApi,
  SeasonComparison,
  SeasonSummary,
  SeasonTotals,
} from '../../core/season-api';
import { ConfirmService } from '../../shared/confirm';
import { SeasonHistory } from './season-history';

// Test values only. They have the shape of the MS4 answers.
const CROP = { plantingId: 'planting-1', cropName: 'Tomato', firstDay: '2026-09-27', days: 145 };
const totals = (gross: number | null): SeasonTotals => ({
  etcMm: 100,
  cropUseM3: 500,
  grossM3: gross,
  grossKind: gross == null ? 'UNKNOWN' : 'SCENARIO',
});

function summary(id: string, change: Partial<SeasonSummary> = {}): SeasonSummary {
  return {
    id,
    label: 'Estimate ' + id,
    plantingId: 'planting-1',
    plotId: 'plot-1',
    cropCode: 'TOMATO',
    fromMonth: '2027-01',
    months: 2,
    climateFromYear: 2016,
    climateToYear: 2025,
    demoData: false,
    createdAt: '2026-12-30T10:00:00Z',
    totals: { LOW: totals(500), TYPICAL: totals(625.5), HIGH: totals(700) },
    ...change,
  };
}

function saved(id: string, efficiency: number | null = 0.8): SavedSeason {
  const gross = (value: number) => (efficiency == null ? null : value);
  const result = (scenario: Scenario, factor: number) => ({
    scenario,
    months: [
      {
        month: '2027-01',
        daysInMonth: 31,
        seasonDays: 31,
        pastMonthEt0Mm: 60,
        et0Mm: 60,
        meanKc: 1.1,
        etcMm: 66,
        cropUseM3: 300 * factor,
        grossM3: gross(375 * factor),
      },
      {
        month: '2027-02',
        daysInMonth: 28,
        seasonDays: 18,
        pastMonthEt0Mm: 80,
        et0Mm: 51.4,
        meanKc: 0.9,
        etcMm: 46,
        cropUseM3: 200 * factor,
        grossM3: gross(250 * factor),
      },
    ],
    totals: { ...totals(gross(625 * factor)), cropUseM3: 500 * factor },
  });
  return {
    id,
    label: 'Estimate ' + id,
    plantingId: 'planting-1',
    plotId: 'plot-1',
    farmId: 'farm-1',
    fromMonth: '2027-01',
    months: 2,
    methodVersion: 'fao56-single-kc-v1',
    resultKind: 'SCENARIO',
    demoData: false,
    createdAt: '2026-12-30T10:00:00Z',
    inputs: {
      cropCode: 'TOMATO',
      cropProfileVersion: 1,
      kcSource: 'FAO-56',
      seasonFirstDay: '2026-09-27',
      seasonLastDay: '2027-02-18',
      areaM2: 5000,
      efficiencyFraction: efficiency,
      efficiencyKind: efficiency == null ? 'UNKNOWN' : 'DECLARED',
      latitude: 35.68,
      longitude: 10.1,
      climateProvider: 'Open-Meteo archive',
      climateFromYear: 2016,
      climateToYear: 2025,
      climateComputedAt: '2026-12-30T01:00:00Z',
    },
    scenarios: [result('LOW', 0.9), result('TYPICAL', 1), result('HIGH', 1.2)],
    limits: ['Built from past years. Not a prediction.'],
  };
}

const difference = (
  first: number | null,
  second: number | null,
  change: number | null,
  changePercent: number | null,
): Difference => ({ first, second, change, changePercent });

function comparison(gross: Difference): SeasonComparison {
  const crop = difference(500, 500, 0, 0);
  return {
    firstId: 'old',
    secondId: 'new',
    changedInputs: [
      { field: 'efficiencyFraction', first: gross.first == null ? null : '0.8', second: '0.9' },
    ],
    scenarios: SCENARIOS.map((scenario) => ({
      scenario,
      etcMm: crop,
      cropUseM3: crop,
      grossM3: gross,
      months: [
        {
          firstMonth: '2027-01',
          secondMonth: '2028-01',
          changedInputs: [],
          etcMm: crop,
          cropUseM3: crop,
          grossM3: gross,
        },
      ],
    })),
    monthsOnlyInFirst: [],
    monthsOnlyInSecond: ['2028-02'],
    notes: ['This comparison does not measure a cause.'],
  };
}

describe('SeasonHistory', () => {
  const api = { list: vi.fn(), get: vi.fn(), save: vi.fn(), compare: vi.fn(), remove: vi.fn() };
  let view: ComponentFixture<SeasonHistory>;
  let page: HTMLElement;

  beforeEach(() => {
    Object.values(api).forEach((method) => method.mockReset());
    TestBed.configureTestingModule({ providers: [{ provide: SeasonApi, useValue: api }] });
  });
  afterEach(() => vi.restoreAllMocks());

  async function settle() {
    await view.whenStable();
    view.detectChanges();
  }
  async function start(
    rows: SeasonSummary[],
    crop: typeof CROP | null = CROP,
    closed: string[] = [],
  ) {
    api.list.mockResolvedValue(rows);
    view = TestBed.createComponent(SeasonHistory);
    view.componentRef.setInput('plotId', 'plot-1');
    view.componentRef.setInput('crop', crop);
    view.componentRef.setInput('closedPlantings', closed);
    page = view.nativeElement;
    view.detectChanges();
    await settle();
  }
  async function click(text: string, index = 0) {
    const buttons = [...page.querySelectorAll('button')].filter(
      (button) => button.textContent!.trim() === text,
    );
    expect(buttons[index], text).toBeDefined();
    buttons[index].click();
    await settle();
    await settle();
  }

  it('shows loading, then the empty state', async () => {
    let answer!: (rows: SeasonSummary[]) => void;
    api.list.mockReturnValue(new Promise((done) => (answer = done)));
    view = TestBed.createComponent(SeasonHistory);
    view.componentRef.setInput('plotId', 'plot-1');
    page = view.nativeElement;
    view.detectChanges();
    expect(page.textContent).toContain('Loading your saved estimates');
    answer([]);
    await settle();
    await settle();
    expect(page.textContent).toContain('No saved estimate for this plot yet');
  });

  it('shows an error with a retry, and asks to sign in after a 401', async () => {
    await start([]);
    api.list.mockRejectedValueOnce(new HttpErrorResponse({ status: 401 }));
    await view.componentInstance.load();
    await settle();
    expect(page.querySelector('[role=alert]')?.textContent).toContain('Sign in');
    api.list.mockResolvedValue([summary('a')]);
    await click('Try again');
    expect(page.querySelector('[role=alert]')).toBeNull();
    expect(page.querySelectorAll('tbody tr')).toHaveLength(1);
  });

  it('saves the chosen period and shows the values that MS4 returned', async () => {
    await start([]);
    view.componentInstance.chooseStart('2027-01');
    view.componentInstance.months.set(2);
    view.componentInstance.label = '  Before drip  ';
    api.save.mockResolvedValue({ estimate: saved('a'), alreadySaved: false });
    api.list.mockResolvedValue([summary('a')]);
    view.componentInstance.save();
    await settle();
    await settle();
    expect(api.save).toHaveBeenCalledWith({
      plantingId: 'planting-1',
      fromMonth: '2027-01',
      months: 2,
      label: 'Before drip',
    });
    expect(page.querySelector('.main dd')?.textContent).toContain('625.00');
    expect(page.textContent).toContain('18 of 28 days');
    expect(page.textContent).toContain('2016–2025');
    expect(page.textContent).toContain('not a forecast');
  });

  it('says clearly that a duplicate was not saved again', async () => {
    await start([summary('a')]);
    // Without a message there is no empty box.
    expect(page.querySelector('[role=status]')?.classList.contains('notice')).toBe(false);
    api.save.mockResolvedValue({ estimate: saved('a'), alreadySaved: true });
    view.componentInstance.save();
    await settle();
    await settle();
    expect(page.querySelector('[role=status]')?.textContent).toContain(
      'Already in your history as “Estimate a”',
    );
    expect(page.querySelector('[role=status]')?.classList.contains('warn')).toBe(true);
  });

  it('offers only the months of the season', async () => {
    await start([]);
    expect(view.componentInstance.startMonths()[0]).toBe('2026-09');
    view.componentInstance.chooseStart('2027-02');
    expect(view.componentInstance.lengths()).toEqual([1]);
    expect(view.componentInstance.months()).toBe(1);
  });

  it('keeps the history readable after the harvest, without a save button', async () => {
    await start([summary('a')], null, ['planting-1']);
    expect(page.textContent).toContain('planting closed');
    expect(page.textContent).not.toContain('Save seasonal estimate');
    expect(page.textContent).toContain('No active planting');
    view.componentRef.setInput('waiting', true);
    view.detectChanges();
    expect(page.textContent).not.toContain('No active planting');
    api.get.mockResolvedValue(saved('a', null));
    await click('View');
    expect(api.get).toHaveBeenCalledWith('a');
    expect(page.textContent).toContain('The irrigation efficiency was unknown');
    expect(page.querySelector('.main dd')?.textContent).toContain('500.00');
  });

  it('deletes only after a confirmation', async () => {
    await start([summary('a'), summary('b')]);
    const ask = vi.spyOn(TestBed.inject(ConfirmService), 'ask').mockResolvedValue(false);
    await click('Delete');
    expect(api.remove).not.toHaveBeenCalled();
    ask.mockResolvedValue(true);
    api.remove.mockResolvedValue(undefined);
    await click('Delete');
    expect(api.remove).toHaveBeenCalledWith('a');
    expect(page.querySelectorAll('tbody tr')).toHaveLength(1);
    expect(page.querySelector('[role=status]')?.textContent).toContain('was deleted');
  });

  it('compares the older estimate (A) with the newer one (B) and shows the numbers of MS4', async () => {
    await start([
      summary('new', { createdAt: '2027-01-05T10:00:00Z' }),
      summary('old'),
      summary('third'),
    ]);
    view.componentInstance.toggle('new');
    view.componentInstance.toggle('old');
    view.detectChanges();
    expect(page.querySelectorAll<HTMLInputElement>('input[type=checkbox]')[2].disabled).toBe(true);
    api.compare.mockResolvedValue(comparison(difference(625, 555.5555, -69.4444, -11.1111)));
    await click('Compare two estimates');
    expect(api.compare).toHaveBeenCalledWith('old', 'new');
    const tile = page.querySelector('.main')!.textContent!;
    expect(tile).toContain('-69.44');
    expect(tile).toContain('-11.11 %');
    expect(tile).toContain('B is lower');
    expect(page.textContent).toContain('Jan 2027 / 2028');
    expect(page.textContent).toContain('80 %');
    // The excluded month is explained beside the totals, and the list is a separate view.
    expect(page.querySelector('.counted')?.textContent).toContain(
      'Only in B, not counted: Feb 2028',
    );
    expect(page.querySelector('.saved-list')).toBeNull();
    await click('All saved estimates');
    expect(page.querySelector('.saved-list')).not.toBeNull();
  });

  it('keeps an unknown gross volume unknown in a comparison', async () => {
    await start([summary('new', { createdAt: '2027-01-05T10:00:00Z' }), summary('old')]);
    view.componentInstance.toggle('new');
    view.componentInstance.toggle('old');
    view.detectChanges();
    api.compare.mockResolvedValue(comparison(difference(null, 555, null, null)));
    await click('Compare two estimates');
    expect(view.componentInstance.compared()?.answer.scenarios[0].grossM3.change).toBeNull();
    expect(page.textContent).toContain('Crop water use, shared months');
    expect(page.textContent).toContain('Unknown'); // the efficiency of A
  });

  it('refreshes the list when an estimate was deleted in another window', async () => {
    await start([summary('a')]);
    api.get.mockResolvedValueOnce(saved('a'));
    await click('View');
    expect(page.querySelector('aw-season-details')).not.toBeNull();
    await click('All saved estimates');
    api.get.mockRejectedValue(
      new HttpErrorResponse({ status: 404, error: { code: 'ESTIMATE_NOT_FOUND' } }),
    );
    api.list.mockResolvedValue([]);
    await click('View');
    expect(page.querySelector('[role=alert]')?.textContent).toContain('no longer in your history');
    expect(page.querySelector('aw-season-details')).toBeNull();
    expect(page.textContent).toContain('No saved estimate for this plot yet');
  });
});
