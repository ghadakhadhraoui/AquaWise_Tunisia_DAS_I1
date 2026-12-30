import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LeafCheck } from '../core/leaf-api';
import { account } from '../core/login';
import { LeafPage } from './leaf';

const URL_CHECKS = '/api/ms6/api/v1/leaf-checks';
const colours: LeafCheck = {
  id: '1',
  cropCode: 'TOMATO',
  createdAt: '2026-12-30T10:00:00Z',
  status: 'UNCERTAIN',
  message: 'Visible colours only.',
  greenPercent: 70,
  yellowPercent: 20,
  brownPercent: 10,
  experimental: null,
  reason: null,
  candidateLabel: null,
  modelScore: null,
  modelThreshold: null,
  alternatives: null,
  modelName: 'colour-measure',
  modelVersion: '2.0',
};
const candidate: LeafCheck = {
  ...colours,
  status: 'CLASSIFIED',
  experimental: true,
  candidateLabel: 'Early blight',
  modelScore: 0.9142,
  modelThreshold: 0.85,
  alternatives: [{ label: 'Late blight', modelScore: 0.042 }],
  modelName: 'ConvNeXt-Tiny field (int8)',
  modelVersion: 'ef5d1fa6',
};

describe('Leaf Check page', () => {
  let http: HttpTestingController;
  let view: ComponentFixture<LeafPage>;
  let page: HTMLElement;
  const settle = async () => {
    for (let n = 0; n < 6; n++) await Promise.resolve();
    await view.whenStable();
    view.detectChanges();
  };
  /** The visible words, with a space between two elements. */
  const words = (part: Element) =>
    part.innerHTML
      .replace(/<[^>]*>/g, ' ')
      .replaceAll('&nbsp;', ' ')
      .replace(/\s+/g, ' ');
  const text = () => words(page);

  beforeEach(async () => {
    sessionStorage.clear();
    account.set('farmer');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    view = TestBed.createComponent(LeafPage);
    page = view.nativeElement;
    http.expectOne('/api/ms1/api/v1/farms').flush([{ id: 'f' }]);
    http
      .expectOne('/api/ms3/api/v1/crops')
      .flush([{ code: 'TOMATO' }, { code: 'LETTUCE' }, { code: null }]);
    await settle();
    http
      .expectOne('/api/ms1/api/v1/farms/f/plots')
      .flush([{ id: 'p', name: 'North', archived: false }]);
    await settle();
    http.expectOne((r) => r.url === URL_CHECKS && r.params.get('plotId') === 'p').flush([]);
    await settle();
  });
  afterEach(() => account.set(''));

  async function send(crop: string, suggestion: boolean, answer: LeafCheck) {
    const leaf = view.componentInstance;
    leaf.photo.set(new File(['x'], 'leaf.jpg', { type: 'image/jpeg' }));
    leaf.crop.set(crop);
    leaf.suggestion.set(suggestion);
    const done = leaf.check();
    view.detectChanges();
    expect(text()).toContain('Sending the photo');
    const request = http.expectOne((r) => r.method === 'POST' && r.url === URL_CHECKS);
    request.flush(answer);
    await settle();
    http.expectOne((r) => r.method === 'GET' && r.url === URL_CHECKS).flush([answer]);
    await done;
    await settle();
    return request.request.body as FormData;
  }

  it('measures colours only, unless the farmer asks for a suggestion', async () => {
    const body = await send('TOMATO', false, colours);
    expect([body.get('plotId'), body.get('cropCode'), body.has('laboratory')]).toEqual([
      'p',
      'TOMATO',
      false,
    ]);
    expect(text()).toContain('70 %');
    expect(page.querySelector('aw-leaf-suggestion')).toBeNull();
    expect(text()).toContain('Not asked');
  });

  it('shows a candidate with its raw score, never as a probability or a diagnosis', async () => {
    const body = await send('TOMATO', true, candidate);
    expect(body.get('laboratory')).toBe('true');
    const shown = words(page.querySelector('aw-leaf-suggestion')!);
    expect(shown).toContain('Looks closest to Early blight');
    expect(shown).toContain('Model score 0.91 out of 1. This is not the chance');
    expect(shown).toContain('Late blight ( 0.04 )');
    expect(shown).toContain('Experimental');
    expect(shown).not.toMatch(/91 ?%|probab|diagnosed/i);
  });

  it('never asks the model about a crop that it does not know', async () => {
    const body = await send('LETTUCE', true, { ...colours, cropCode: 'LETTUCE' });
    expect(body.has('laboratory')).toBe(false);
    expect(page.querySelector<HTMLInputElement>('input[type=checkbox]')!.disabled).toBe(true);
    expect(text()).toContain('Not available for lettuce');
  });

  it('keeps the colours and says why there is no suggestion', async () => {
    await send('TOMATO', true, { ...colours, experimental: true, status: 'MODEL_UNAVAILABLE' });
    expect(text()).toContain('70 %');
    expect(text()).toContain('The suggestion is not available now');
    await send('TOMATO', true, { ...colours, experimental: true, reason: 'LOW_SCORE' });
    expect(text()).toContain('No suggestion The photo does not match one class clearly enough');
  });

  it('warns that a healthy class is not a proof of health', async () => {
    await send('TOMATO', true, { ...candidate, candidateLabel: 'Healthy leaf', alternatives: [] });
    expect(text()).toContain('This does not show that the plant is healthy');
  });
});
