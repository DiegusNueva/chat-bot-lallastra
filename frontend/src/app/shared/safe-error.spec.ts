import { HttpErrorResponse } from '@angular/common/http';
import { safeErrorFromUnknown } from './safe-error';

describe('safeErrorFromUnknown', () => {
  it('redacts problem details and preserves only a safe localized message', () => {
    const error = safeErrorFromUnknown(
      new HttpErrorResponse({
        status: 500,
        error: {
          detail: 'secret stack trace and provider token',
          exception: 'InternalException',
          url: 'https://provider.invalid',
        },
      }),
      'en',
    );

    expect(error.message).toBe('We could not process your message. You can retry it.');
    expect(error.message).not.toContain('secret');
    expect(error.retryable).toBe(true);
  });

  it('uses the network-safe message for unreachable backends', () => {
    const error = safeErrorFromUnknown(new HttpErrorResponse({ status: 0 }), 'es');

    expect(error.message).toBe('No se ha podido conectar con el asistente. Puedes reintentarlo.');
  });
});
