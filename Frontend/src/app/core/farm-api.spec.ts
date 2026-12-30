import { HttpClient, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { efficiencyPercent, IrrigationMethod, Plot, saveEfficiency } from './farm-api';

const URL = '/api/ms1/api/v1/plots/plot-1';
const plot = (change: Partial<Plot> = {}): Plot => ({
  id: 'plot-1',
  farmId: 'farm-1',
  name: 'North field',
  areaM2: 4000,
  efficiencyFraction: 0.7,
  archived: false,
  irrigationMethod: 'SPRINKLER',
  flowLps: 2.5,
  ...change,
});

/** Regression: "Save efficiency" used to send DRIP and no flow, so MS1 changed the method and erased the flow. */
describe('saveEfficiency', () => {
  let http: HttpTestingController;
  let client: HttpClient;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
  });
  afterEach(() => http.verify());

  /** Lets the function continue after a simulated answer. */
  const next = () => new Promise((done) => setTimeout(done));

  for (const method of ['DRIP', 'SPRINKLER', 'SURFACE', 'OTHER'] as IrrigationMethod[]) {
    it(`keeps the method ${method} and the flow`, async () => {
      const saving = saveEfficiency(client, 'plot-1', 85);
      http
        .expectOne({ method: 'GET', url: URL })
        .flush(plot({ irrigationMethod: method, flowLps: 1.25 }));
      await next();
      const put = http.expectOne({ method: 'PUT', url: URL + '/irrigation-setup' });
      expect(put.request.body).toEqual({
        irrigationMethod: method,
        efficiencyFraction: 0.85,
        flowLps: 1.25,
      });
      put.flush(plot({ irrigationMethod: method, flowLps: 1.25, efficiencyFraction: 0.85 }));
      expect((await saving).efficiencyFraction).toBe(0.85);
    });
  }

  it('does not invent a method or a flow that the farmer never declared', async () => {
    const saving = saveEfficiency(client, 'plot-1', 90);
    http.expectOne(URL).flush(plot({ irrigationMethod: null, flowLps: null }));
    await next();
    const put = http.expectOne(URL + '/irrigation-setup');
    expect(put.request.body).toEqual({
      irrigationMethod: null,
      efficiencyFraction: 0.9,
      flowLps: null,
    });
    put.flush(plot());
    await saving;
  });

  it('writes nothing when the latest setup cannot be read', async () => {
    const saving = saveEfficiency(client, 'plot-1', 90);
    http.expectOne(URL).flush(null, { status: 503, statusText: 'Unavailable' });
    await expect(saving).rejects.toMatchObject({ status: 503 });
    http.expectNone(URL + '/irrigation-setup');
  });

  it('sends at most 6 decimals and shows a clean percentage', async () => {
    const saving = saveEfficiency(client, 'plot-1', 57.3);
    http.expectOne(URL).flush(plot());
    await next();
    const put = http.expectOne(URL + '/irrigation-setup');
    expect(put.request.body.efficiencyFraction).toBe(0.573);
    put.flush(plot());
    await saving;
    expect(efficiencyPercent(plot({ efficiencyFraction: 0.573 }))).toBe(57.3);
    expect(efficiencyPercent(plot({ efficiencyFraction: null }))).toBeNull();
  });
});
