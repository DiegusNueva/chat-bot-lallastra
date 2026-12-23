import { HttpErrorResponse } from '@angular/common/http';
import { BackendError, Language } from '../chat/chat.models';
import { textFor } from './ui-text';

export function safeErrorFromUnknown(error: unknown, language: Language): BackendError {
  const text = textFor(language);
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return { status: undefined, message: text.networkError, retryable: true };
  }

  const status = error instanceof HttpErrorResponse ? error.status : undefined;
  return { status, message: text.genericError, retryable: true };
}
