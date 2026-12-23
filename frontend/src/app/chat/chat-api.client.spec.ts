import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ChatApiClient } from './chat-api.client';

describe('ChatApiClient', () => {
  let client: ChatApiClient;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ChatApiClient, provideHttpClient(), provideHttpClientTesting()],
    });
    client = TestBed.inject(ChatApiClient);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('maps the backend request contract and selected locale', () => {
    client
      .send('00000000-0000-4000-8000-000000000000', '¿Hay disponibilidad?', {
        language: 'es',
        accommodation: 'hotel-rural',
      })
      .subscribe();

    const request = http.expectOne('/api/v1/chat');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('Accept-Language')).toBe('es');
    expect(request.request.body).toEqual({
      sessionId: '00000000-0000-4000-8000-000000000000',
      message: '¿Hay disponibilidad?',
      accommodation: 'hotel-rural',
    });
    request.flush({ answer: 'Sí', sources: [], grounded: true, fallback: false });
  });

  it('omits unspecified accommodation and filters malformed source entries', () => {
    let response: unknown;
    client
      .send('00000000-0000-4000-8000-000000000000', 'Question', { language: 'en' })
      .subscribe((value) => (response = value));

    const request = http.expectOne('/api/v1/chat');
    expect(request.request.body).toEqual({
      sessionId: '00000000-0000-4000-8000-000000000000',
      message: 'Question',
    });
    request.flush({
      answer: 'Answer',
      sources: [{ label: 'Guide', reference: 'safe' }, { internal: 'hidden' }],
      privacyNotice: { text: 'Notice', version: '1' },
    });

    expect(response).toEqual({
      answer: 'Answer',
      sources: [{ label: 'Guide', reference: 'safe' }],
      grounded: undefined,
      fallback: undefined,
      confirmationRequired: undefined,
      privacyNotice: { text: 'Notice', version: '1' },
    });
  });
});
