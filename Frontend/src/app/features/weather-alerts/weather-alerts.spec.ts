import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { account } from '../../core/login';
import { WeatherAlerts } from './weather-alerts';

/** Saving a condition while the page is still reading its lists used to announce "No active alert". */
describe('Weather alerts', () => {
  it('announces the new alert even when another reading of the lists starts later', async () => {
    account.set('');
    HTMLDialogElement.prototype.showModal ??= () => {};
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const page = TestBed.createComponent(WeatherAlerts).componentInstance;
    const rule = {
      id: 'r1',
      name: 'Cold',
      metric: 'TEMPERATURE_C',
      operator: 'LTE',
      threshold: 55,
      enabled: true,
    };
    const alert = { id: 'a1', ruleId: 'r1', status: 'ACTIVE' };
    const waiting: (() => void)[] = [];
    let evaluated = false;
    Object.assign(page, {
      api: (path: string, method = 'GET') => {
        if (method === 'POST') {
          evaluated ||= path.endsWith('/evaluate');
          return Promise.resolve(rule);
        }
        const seen = evaluated;
        const body = path.endsWith('/conditions')
          ? [rule]
          : path.endsWith('/alerts')
            ? seen
              ? [alert]
              : []
            : path.includes('unread')
              ? { count: 1 }
              : [];
        return new Promise((done) => waiting.push(() => done(body)));
      },
    });
    page.selectedFarmId.set('f1');
    page.ruleForm = {
      name: 'Cold',
      metric: 'TEMPERATURE_C',
      operator: 'LTE',
      threshold: 55,
      enabled: true,
    };

    const saving = page.saveRule();
    while (!waiting.length) await Promise.resolve();
    const opening = page.loadManagement('f1'); // The first load of the page arrives now.
    const [ofSave, ofPage] = [waiting.slice(0, 5), waiting.slice(5)];
    ofSave.forEach((answer) => answer());
    for (let n = 0; n < 20; n++) await Promise.resolve();
    expect(page.actionMessage()).toBe(''); // Not yet: the lists on the page are not the newest ones.
    ofPage.forEach((answer) => answer());
    await Promise.all([saving, opening]);
    expect(page.actionMessage()).toContain('Condition matched!');
  });
});
