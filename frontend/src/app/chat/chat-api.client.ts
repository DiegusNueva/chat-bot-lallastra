import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import {
  Accommodation,
  ChatRequest,
  ChatResponse,
  GuestPreferences,
  PrivacyNotice,
  SourceAttribution,
} from './chat.models';

@Injectable({ providedIn: 'root' })
export class ChatApiClient {
  private readonly http = inject(HttpClient);

  send(sessionId: string, message: string, preferences: GuestPreferences): Observable<ChatResponse> {
    const body: ChatRequest = {
      sessionId,
      message,
      ...(preferences.accommodation
        ? { accommodation: preferences.accommodation satisfies Accommodation }
        : {}),
    };
    const headers = new HttpHeaders({
      Accept: 'application/json',
      'Accept-Language': preferences.language,
      'Content-Type': 'application/json',
    });

    return this.http
      .post<unknown>('/api/v1/chat', body, { headers })
      .pipe(map((response) => normalizeResponse(response)));
  }
}

function normalizeResponse(value: unknown): ChatResponse {
  if (
    !isRecord(value) ||
    typeof value['answer'] !== 'string' ||
    value['answer'].trim().length === 0
  ) {
    throw new Error('Malformed backend response');
  }

  return {
    answer: value['answer'],
    sources: Array.isArray(value['sources'])
      ? value['sources'].filter(isSource).map((source) => ({
          type: source['type'],
          label: source['label'],
          reference: source['reference'],
        }))
      : [],
    grounded: typeof value['grounded'] === 'boolean' ? value['grounded'] : undefined,
    fallback: typeof value['fallback'] === 'boolean' ? value['fallback'] : undefined,
    confirmationRequired:
      typeof value['confirmationRequired'] === 'boolean'
        ? value['confirmationRequired']
        : undefined,
    privacyNotice: isPrivacyNotice(value['privacyNotice']) ? value['privacyNotice'] : undefined,
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isSource(value: unknown): value is SourceAttribution {
  return (
    isRecord(value) &&
    typeof value['label'] === 'string' &&
    (!('type' in value) || typeof value['type'] === 'string') &&
    (!('reference' in value) || typeof value['reference'] === 'string')
  );
}

function isPrivacyNotice(value: unknown): value is PrivacyNotice {
  return (
    isRecord(value) &&
    typeof value['text'] === 'string' &&
    typeof value['version'] === 'string' &&
    (!('url' in value) || typeof value['url'] === 'string')
  );
}
