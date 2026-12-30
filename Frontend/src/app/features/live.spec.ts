import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { account } from '../core/login';
import { LivePage } from './live';

describe('Irrigation journal', () => {
  it('does not accept applied water for a day that has not come', () => {
    account.set('');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const page = TestBed.createComponent(LivePage).componentInstance;
    expect(page.future()).toBe(false);
    page.date = '2999-01-01';
    expect(page.future()).toBe(true);
    page.date = '2020-01-01';
    expect(page.future()).toBe(false);
  });
});
